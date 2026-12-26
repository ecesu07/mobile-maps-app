package com.ege.sehirrehberi.ui.common

import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.util.lowerTr

/**
 * Listelerde gösterilen öğe: mekan bilgisi + kullanıcıya olan mesafe (konum biliniyorsa).
 */
data class PlaceItem(
    val data: PlaceWithStats,
    val distanceMeters: Float? = null
) {
    val id: Long get() = data.place.id
}

/** Arama metni ve kategoriye göre filtreleme (harita ve liste ekranı ortak kullanır). */
object PlaceFilter {
    fun matches(p: PlaceWithStats, query: String, category: Category?): Boolean {
        if (category != null && p.place.category != category) return false
        val q = query.trim().lowerTr()
        if (q.isEmpty()) return true
        return listOf(p.place.name, p.place.description, p.place.address, p.place.category.label)
            .any { it.lowerTr().contains(q) }
    }
}
