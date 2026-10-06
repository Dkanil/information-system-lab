package repository

data class RouteFilter(val name: String, val fromName: String, val toName: String)

enum class RouteTableSort(val path: String) {
  ID("r.id"), NAME("r.name"), FROM_NAME("r.from.name"), TO_NAME("r.to.name")
}
