package com.ege.sehirrehberi.util

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

/** Haritada tek pinde gösterilen bir veya daha çok öğe; konumu öğelerin ortalamasıdır. */
class MapCluster<T>(val items: List<T>, val lat: Double, val lng: Double)

/**
 * PİN KÜMELEME: Ekranda birbirine [radiusDp]'den yakın düşen pinleri tek kümede toplar.
 *
 * Mesafe metreyle değil, haritanın o yakınlıktaki EKRAN mesafesiyle ölçülür; bu yüzden yakınlaştıkça
 * kümeler kendiliğinden dağılır. (Web Mercator: dünya, zoom z'de 256 · 2^z dp genişliktedir.)
 * Öğelerin sırası aynı kaldıkça sonuç da aynıdır; harita kaydırılınca kümeler değişmez.
 */
fun <T> clusterByScreenDistance(
    items: List<T>,
    zoom: Float,
    radiusDp: Double = 46.0,
    position: (T) -> Pair<Double, Double>
): List<MapCluster<T>> {
    val world = 256.0 * 2.0.pow(zoom.toDouble())
    class Group(val x: Double, val y: Double) { val items = mutableListOf<T>() }

    val groups = mutableListOf<Group>()
    for (item in items) {
        val (lat, lng) = position(item)
        val s = sin(lat * PI / 180)
        val x = (lng + 180) / 360 * world
        val y = (0.5 - ln((1 + s) / (1 - s)) / (4 * PI)) * world
        val near = groups.filter { hypot(it.x - x, it.y - y) < radiusDp }.minByOrNull { hypot(it.x - x, it.y - y) }
        (near ?: Group(x, y).also { groups += it }).items += item
    }
    return groups.map { g ->
        val points = g.items.map(position)
        MapCluster(g.items, points.map { it.first }.average(), points.map { it.second }.average())
    }
}
