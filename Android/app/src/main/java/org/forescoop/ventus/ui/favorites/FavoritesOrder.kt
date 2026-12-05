package org.forescoop.ventus.ui.favorites

object FavoritesOrder {
    fun ordered(ids: Set<String>, order: List<String>): List<String> {
        val known = order.filter { it in ids }.distinct()
        return known + ids.filterNot { it in known }.sorted()
    }

    fun move(ids: List<String>, from: Int, to: Int): List<String> {
        if (from !in ids.indices || to !in ids.indices || from == to) return ids
        return ids.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun rename(names: Map<String, String>, id: String, name: String?): Map<String, String> {
        val trimmed = name?.trim().orEmpty()
        return if (trimmed.isEmpty()) names - id else names + (id to trimmed)
    }
}
