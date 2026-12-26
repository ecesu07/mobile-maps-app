package com.ege.sehirrehberi.ui.common

import android.content.Context
import com.ege.sehirrehberi.R

/**
 * "ÇEVREDEKİ MEKANLAR" İÇİN MESAFE SEÇENEKLERİ
 *
 * Harita ekranındaki mesafe butonu bu listeyi kullanır.
 * Seçilen değer uygulama genelinde ortaktır (SehirRehberiApp.nearbyRadiusKm) ve kaydedilir.
 * Haritada kullanıcının etrafına bu yarıçapta bir daire çizilir, dışındaki mekanlar gizlenir.
 */
object RadiusOptions {

    /** "Mesafe sınırı yok" anlamına gelen değer (km). */
    const val NO_LIMIT_KM = 50f

    /** Seçilebilen mesafeler (km). Son eleman = sınır yok. */
    val VALUES_KM = floatArrayOf(0.5f, 1f, 2f, 3f, 5f, 10f, 20f, NO_LIMIT_KM)

    fun isNoLimit(km: Float) = km >= NO_LIMIT_KM

    /** Verilen mesafeye en yakın seçeneğin sırası (kaydırıcı için). */
    fun indexOf(km: Float): Int =
        VALUES_KM.indexOfFirst { it >= km - 0.001f }.let { if (it < 0) VALUES_KM.lastIndex else it }

    /** Kısa etiket: "500 m", "2 km" veya "Mesafe sınırı yok". */
    fun label(context: Context, km: Float): String = when {
        isNoLimit(km) -> context.getString(R.string.radius_all)
        km < 1f -> "${(km * 1000).toInt()} m"
        else -> "${km.toInt()} km"
    }
}
