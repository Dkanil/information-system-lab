package dto

data class Page<T>(val items: List<T>, val offset: Int, val limit: Int, val hasNext: Boolean)
