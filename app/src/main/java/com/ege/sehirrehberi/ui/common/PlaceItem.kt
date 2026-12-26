package com.ege.sehirrehberi.ui.common

import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.util.OpenStatus
import com.ege.sehirrehberi.util.OpeningHours
import com.ege.sehirrehberi.util.lowerTr
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Listelerde gösterilen öğe: mekan bilgisi + kullanıcıya olan mesafe (konum biliniyorsa)
 * + şu an açık mı (saatleri biliniyorsa).
 */
data class PlaceItem(
    val data: PlaceWithStats,
    val distanceMeters: Float? = null,
    val status: OpenStatus? = OpeningHours.status(data.place.schedule)
) {
    val id: Long get() = data.place.id
}

/** Dakikada bir yayar: ekran açıkken "Açık / Kapalı" bilgisi eskimesin. */
fun minuteTicker(): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(60_000)
    }
}

/**
 * Arama metni ve kategoriye göre filtreleme.
 * @param categoryLabel Kategorinin ekrandaki adı ("Kafe" yazınca kafeler de bulunsun diye)
 */
object PlaceFilter {
    fun matches(p: PlaceWithStats, query: String, category: Category?, categoryLabel: (Category) -> String): Boolean {
        if (category != null && p.place.category != category) return false
        val q = query.trim().lowerTr()
        if (q.isEmpty()) return true
        return listOf(p.place.name, p.place.description, p.place.address, categoryLabel(p.place.category))
            .any { it.lowerTr().contains(q) }
    }
}
