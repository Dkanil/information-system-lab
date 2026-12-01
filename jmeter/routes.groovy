import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

// Shared only within this JMeter engine. Each run gets its own route names.
def key = 'routeLab.scenario'
def phase = Parameters.trim()
if (phase == 'setup') {
    props.put(key, new ConcurrentHashMap([prefix: "jm-${UUID.randomUUID()}".toString(),
        base: props.getProperty('baseUrl', 'http://localhost:8080').replaceAll('/+$', ''),
        tokens: [:], fixtures: [:], results: new ConcurrentHashMap()]))
}
def run = props.get(key)
def json = new JsonSlurper()
HttpClient client
def post = { path, token, type, body ->
    if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    def builder = HttpRequest.newBuilder(URI.create(run.base + path)).timeout(Duration.ofSeconds(30))
        .header('Content-Type', type).header('X-Requested-With', 'RouteManager')
    if (token) builder.header('Authorization', "Bearer ${token}")
    def response = client.send(builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
        HttpResponse.BodyHandlers.ofString())
    [status: response.statusCode(), body: json.parseText(response.body())]
}
def graphql = { query, variables, actor = 'admin' ->
    def r = post('/graphql', run.tokens[actor], 'application/json', JsonOutput.toJson([query: query, variables: variables]))
    assert r.status == 200 && !r.body.errors : "GraphQL: HTTP ${r.status}, ${r.body.errors}"
    r.body.data
}
def selectRoutes = {
    def page = graphql('query($name:String!){routes(filter:{name:$name},limit:100){items{id name rating coordinates{id} from{id} to{id}} hasNext}}',
        [name: run.prefix]).routes
    assert !page.hasNext
    page.items
}
// The independent lab database is idle during setup. Compare IDs to detect orphaned children.
def childIds = { field ->
    def query = 'query($offset:Int!){' + field + '(offset:$offset,limit:100){items{id} hasNext}}'
    def ids = [] as Set
    int offset = 0
    while (true) {
        def page = graphql(query, [offset: offset], 'owner')[field]
        ids.addAll(page.items*.id)
        if (!page.hasNext) return ids
        offset += 100
    }
}
def header = 'name,coordinates.x,coordinates.y,from.x,from.y,from.z,from.name,to.x,to.y,to.z,to.name,distance,rating,coordinates.id,from.id,to.id'
def row = { name, rating -> "${run.prefix}-${name},1,2,1,2,3,Start,4,5,6,Finish,10,${rating},,," }
def input = { fixture, name, rating ->
    [coordinatesId: fixture.coordinates.id, fromId: fixture.from.id, toId: fixture.to.id,
        name: name, distance: 10, rating: rating]
}
def create = 'mutation($input:RouteInput!){createRoute(input:$input){id name}}'
def update = 'mutation($id:ID!,$input:RouteInput!){updateRoute(id:$id,input:$input){id rating}}'
def delete = 'mutation($id:ID!){deleteRoute(id:$id)}'

def performPhase = {
    switch (phase) {
        case 'setup':
            def userIds = []
            ['owner', 'admin'].each { actor ->
                def username = System.getenv("JMETER_${actor.toUpperCase()}_USERNAME")
                def password = System.getenv("JMETER_${actor.toUpperCase()}_PASSWORD")
                if (!username || !password) throw new IllegalArgumentException("Missing credentials for ${actor}")
                def login = post('/api/auth/login', null, 'application/json', JsonOutput.toJson([username: username, password: password]))
                // Never include login responses or credentials in assertion messages.
                if (login.status != 200 || !login.body.accessToken) throw new IllegalStateException("Login failed for ${actor}: HTTP ${login.status}")
                if (actor == 'admin' && login.body.user.role != 'ADMIN') throw new IllegalStateException('Second account must be ADMIN')
                run.tokens[actor] = login.body.accessToken
                userIds << login.body.user.id
            }
            assert userIds.toSet().size() == 2 : 'Two distinct accounts are required'
            ['owner', 'admin'].each { actor ->
                def records = [row(actor, 1)]
                if (actor == 'owner') records << row('shared', 1)
                def imported = post('/api/imports', run.tokens[actor], 'text/csv', ([header] + records).join('\n'))
                assert imported.status == 200 && imported.body.addedCount == records.size() : "Valid CSV failed for ${actor}"
            }
            def coordinatesBefore = childIds('coordinates')
            def locationsBefore = childIds('locations')
            def invalid = post('/api/imports', run.tokens.owner, 'text/csv',
                [header, row('rollback', 1), row('invalid', 0)].join('\n'))
            assert invalid.status == 400 && invalid.body.message.contains('CSV record 2')
            assert childIds('coordinates') == coordinatesBefore : 'Rolled-back CSV changed coordinates'
            assert childIds('locations') == locationsBefore : 'Rolled-back CSV changed locations'
            def items = selectRoutes()
            assert items*.name.sort() == ['admin', 'owner', 'shared'].collect { "${run.prefix}-${it}".toString() }.sort() : 'Unexpected routes after the two imports and rollback'
            items.each { run.fixtures[it.name.substring(run.prefix.size() + 1)] = it }
            def shared = run.fixtures.shared
            def edited = graphql(update, [id: shared.id, input: input(shared, shared.name, 2)], 'owner').updateRoute
            assert edited.id == shared.id && edited.rating == 2
            assert selectRoutes().find { it.id == shared.id }.rating == 2
            run.ready = true
            break

        case 'prepare':
            assert run.ready : 'Setup failed'
            def actor = ctx.threadNum == 0 ? 'owner' : 'admin'
            def shared = run.fixtures.shared
            vars.put('actor', actor)
            vars.put('token', run.tokens[actor])
            vars.put('endpoint', run.base + '/graphql')
            vars.put('createBody', JsonOutput.toJson([query: create,
                variables: [input: input(run.fixtures[actor], run.prefix + '-duplicate', 1)]]))
            def mutation = actor == 'owner' ?
                [query: update, variables: [id: shared.id, input: input(shared, shared.name, 3)]] :
                [query: delete, variables: [id: shared.id]]
            vars.put('changeBody', JsonOutput.toJson(mutation))
            break

        case 'create':
        case 'change':
            // A 409 (or a 404 after a committed delete) is a valid outcome only with the matching GraphQL error.
            def actor = vars.get('actor')
            def code = prev.responseCode
            def body = json.parseText(prev.responseDataAsString)
            def errors = body.errors
            if (code == '200') {
                assert !errors
                if (phase == 'create') {
                    assert body.data.createRoute.id && body.data.createRoute.name == run.prefix + '-duplicate' : 'Wrong created route'
                    run.results["created-${actor}".toString()] = body.data.createRoute.id
                } else if (actor == 'owner') {
                    assert body.data.updateRoute.id == run.fixtures.shared.id && body.data.updateRoute.rating == 3 : 'Wrong updated route'
                } else {
                    assert body.data.deleteRoute == run.fixtures.shared.id : 'Wrong deleted route'
                }
            } else {
                def missing = phase == 'change' && actor == 'owner' && code == '404'
                assert code == '409' || missing : "Unexpected HTTP ${code}"
                assert errors && errors.every { it.extensions.code == (missing ? 'NOT_FOUND' : 'CONFLICT') }
                prev.successful = true
            }
            run.results["${phase}-${actor}".toString()] = code
            break

        case 'verify':
            assert run.ready : 'Setup failed'
            def results = run.results
            assert [results['create-owner'], results['create-admin']].sort() == ['200', '409'] : "Duplicate race: ${results}"
            def items = selectRoutes()
            def duplicate = items.findAll { it.name == run.prefix + '-duplicate' }
            def winner = results['create-owner'] == '200' ? 'owner' : 'admin'
            assert duplicate.size() == 1 && duplicate[0].id == results["created-${winner}".toString()]
            def edited = results['change-owner']
            def removed = results['change-admin']
            def shared = items.find { it.id == run.fixtures.shared.id }
            if (removed == '200') {
                assert edited in ['200', '404', '409']
                assert shared == null : 'Deleted route is still visible'
            } else {
                assert removed == '409' && edited == '200'
                assert shared?.rating == 3 : 'Committed update is missing'
                assert graphql(delete, [id: shared.id]).deleteRoute == shared.id
            }
            SampleResult.responseMessage = "create(owner/admin)=${results['create-owner']}/${results['create-admin']}; update/delete=${edited}/${removed}"
            break

        case 'cleanup':
            try {
                if (run.tokens.admin) {
                    // Only remove objects found under this run's UUID, plus their freshly imported children.
                    def items = selectRoutes()
                    def fixtures = (run.fixtures.values().toList() + items)
                    items.each { graphql(delete, [id: it.id]) }
                    fixtures.collect { it.coordinates.id }.unique().each {
                        graphql('mutation($id:ID!){deleteCoordinates(id:$id)}', [id: it])
                    }
                    fixtures.collectMany { [it.from.id, it.to.id] }.unique().each {
                        graphql('mutation($id:ID!){deleteLocation(id:$id)}', [id: it])
                    }
                }
            } finally {
                props.remove(key)
            }
            break

        default:
            throw new IllegalArgumentException("Unknown phase: ${phase}")
    }
}
try {
    performPhase()
} catch (AssertionError failure) {
    throw new IllegalStateException(failure.message, failure)
}
return null
