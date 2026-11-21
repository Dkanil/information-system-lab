import { authenticatedFetch } from "./auth.js";

const coordinatesFields = "id x y";
const locationFields = "id x y z name";
export const routeFields = `id name creationDate distance rating
  coordinates { ${coordinatesFields} }
  from { ${locationFields} } to { ${locationFields} }`;
const objects = {
  routes: { field: "route", type: "Route", fields: routeFields },
  coordinates: { field: "coordinate", type: "Coordinates", fields: coordinatesFields },
  locations: { field: "location", type: "Location", fields: locationFields },
};
const pageFields = (fields) => `items { ${fields} } offset limit hasNext`;

export async function graphql(document, variables = {}, { signal } = {}) {
  const response = await authenticatedFetch("/graphql", {
    method: "POST",
    headers: { "Content-Type": "application/json", Accept: "application/graphql-response+json, application/json" },
    body: JSON.stringify({ query: document, variables }),
    signal,
  });
  let result;
  try { result = await response.json(); }
  catch (error) {
    if (error.name === "AbortError" || signal?.aborted) throw error;
    throw new Error(`Server returned HTTP ${response.status}`);
  }
  const errors = Array.isArray(result?.errors) ? result.errors : [];
  if (!response.ok || errors.length || result == null || !Object.hasOwn(result, "data")) {
    const messages = [...new Set(errors.map((e) => e.message))];
    const error = new Error(messages.join("; ") || result?.message || `Request failed (${response.status})`);
    error.errors = Object.assign({}, ...errors.map((e) => e.extensions?.fields || {}));
    error.code = errors[0]?.extensions?.code;
    error.data = result?.data;
    throw error;
  }
  return result.data;
}

function routeFilter(filter) {
  return {
    name: filter.name || "", fromName: filter.fromName || "", toName: filter.toName || "",
  };
}

export async function listObjects(kind, { offset = 0, limit = 20, filter = {} } = {}, options) {
  if (kind === "routes") {
    const result = await graphql(`query Routes($filter: RouteFilterInput, $sort: RouteTableSort!, $descending: Boolean!, $offset: Int!, $limit: Int!) {
      routes(filter: $filter, sort: $sort, descending: $descending, offset: $offset, limit: $limit) { ${pageFields(routeFields)} }
    }`, { filter: routeFilter(filter), sort: filter.sort || "ID", descending: String(filter.descending) === "true", offset, limit }, options);
    return result.routes;
  }
  if (kind === "locations") {
    const result = await graphql(`query Locations($name: String!, $descending: Boolean!, $offset: Int!, $limit: Int!) {
      locations(name: $name, descending: $descending, offset: $offset, limit: $limit) { ${pageFields(locationFields)} }
    }`, { name: filter.name || "", descending: String(filter.descending) === "true", offset, limit }, options);
    return result.locations;
  }
  const result = await graphql(`query Coordinates($offset: Int!, $limit: Int!) {
    coordinates(offset: $offset, limit: $limit) { ${pageFields(coordinatesFields)} }
  }`, { offset, limit }, options);
  return result.coordinates;
}

export async function loadEditor(kind, id, withOptions, options) {
  const object = objects[kind];
  const hasObject = id != null;
  const result = await graphql(`query Editor${hasObject ? "($id: ID!)" : ""} {
    ${hasObject ? `object: ${object.field}(id: $id) { ${object.fields} }` : ""}
    ${withOptions ? `coordinates { ${pageFields(coordinatesFields)} } locations { ${pageFields(locationFields)} }` : ""}
  }`, hasObject ? { id: String(id) } : {}, options);
  return result;
}

export async function saveObject(kind, id, input) {
  const { type, fields } = objects[kind];
  const operation = `${id == null ? "create" : "update"}${type}`;
  const result = await graphql(`mutation Save($input: ${type}Input!${id == null ? "" : ", $id: ID!"}) {
    object: ${operation}(input: $input${id == null ? "" : ", id: $id"}) { ${fields} }
  }`, { input, ...(id == null ? {} : { id: String(id) }) });
  return result.object;
}

export async function deleteObject(kind, id) {
  const result = await graphql(`mutation Delete($id: ID!) { id: delete${objects[kind].type}(id: $id) }`, { id: String(id) });
  return result.id;
}

export async function runOperation(operation, params, options) {
  const { offset, limit } = params;
  if (operation === "extreme") {
    const result = await graphql(`query Extreme($fromId: ID!, $toId: ID!, $shortest: Boolean!) {
      extremeRoute(fromId: $fromId, toId: $toId, shortest: $shortest) { ${routeFields} }
    }`, { fromId: String(params.fromId), toId: String(params.toId), shortest: String(params.shortest) === "true" }, options);
    return { items: result.extremeRoute ? [result.extremeRoute] : [], hasNext: false };
  }
  const definitions = {
    "by-name": { declaration: "$substring: String!", field: "routesByName", args: "substring: $substring", variables: { substring: params.substring } },
    "by-rating": { declaration: "$rating: Float!", field: "routesByRating", args: "rating: $rating", variables: { rating: Number(params.rating) } },
    between: { declaration: "$fromId: ID!, $toId: ID!, $sort: RouteSortField!", field: "routesBetween", args: "fromId: $fromId, toId: $toId, sort: $sort", variables: { fromId: String(params.fromId), toId: String(params.toId), sort: params.sort } },
  };
  const op = definitions[operation];
  const result = await graphql(`query Operation(${op.declaration}, $offset: Int!, $limit: Int!) {
    page: ${op.field}(${op.args}, offset: $offset, limit: $limit) { ${pageFields(routeFields)} }
  }`, { ...op.variables, offset, limit }, options);
  return result.page;
}

export async function deleteOneByRating(rating) {
  const result = await graphql("mutation DeleteByRating($rating: Float!) { deleteOneByRating(rating: $rating) }", { rating: Number(rating) });
  return result.deleteOneByRating;
}
