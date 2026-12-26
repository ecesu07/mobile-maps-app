package com.ege.sehirrehberi.util

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

/** Mekanın şu anki durumu. Saatler gece yarısından itibaren dakikadır (540 = 09:00). */
sealed interface OpenStatus {
    /** Park, meydan gibi kapısı olmayan yer. */
    data object OpenAir : OpenStatus

    /** @param closesAt null: hiç kapanmaz · @param soon bir saatten az kaldı */
    data class Open(val closesAt: Int?, val soon: Boolean) : OpenStatus

    /** Bir sonraki açılış: [inDays] gün sonra (0 = bugün), haftanın [day]. günü (1 = Pazartesi), saat [opensAt]. */
    data class Closed(val opensAt: Int, val inDays: Int, val day: Int) : OpenStatus
}

val OpenStatus.isOpen: Boolean get() = this !is OpenStatus.Closed

/**
 * ÇALIŞMA SAATLERİ: "Şu an açık mı?"
 *
 * Saatler veritabanında iki hâlde durur:
 *  - openingHours : hazır mekanların ekranda görünen metni; kullanıcının eklediklerinde boştur,
 *                   metin schedule'dan üretilir (bkz. Place.hoursText)
 *  - schedule     : programın okuduğu hâli; bilinmiyorsa null (o zaman durum gösterilmez, tahmin edilmez)
 *
 * schedule biçimi: "aylar|günler|saatler" kuralları, aralarında ";"
 *   "1-12|1-5|09:00-16:00"                                 hafta içi 9–16
 *   "4-10|1-7|08:00-19:00;11-3|1-7|08:00-17:00"            yaz ve kış saatleri
 *   "1-12|1-6|09:00-19:00;1-12|7-7|?"                      pazar günü belirsiz
 *   "open"                                                 açık alan
 * Resmî tatiller hesaba katılmaz.
 */
object OpeningHours {

    const val OPEN_AIR = "open"
    const val ALL_DAY = "1-12|1-7|00:00-24:00"
    private const val DAY = 24 * 60
    private const val SOON_MINUTES = 60

    /** Mekanlar İzmir'de olduğundan telefonun değil Türkiye'nin saatine bakılır. */
    fun nowInTurkey(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("Europe/Istanbul"))

    /** Başı sonundan büyük olabilen aralık: 11-3 = Kasım'dan Mart'a. */
    private class Cycle(val from: Int, val to: Int) {
        operator fun contains(v: Int) = if (from <= to) v in from..to else v >= from || v <= to
    }

    /** [open] null ise o günün saati bilinmiyor. [close] gece yarısını aşıyorsa 1440'tan büyüktür. */
    private class Rule(val months: Cycle, val days: Cycle, val open: Int?, val close: Int)

    /** [now] anındaki durum; saatler bilinmiyorsa null. */
    fun status(schedule: String?, now: Calendar = nowInTurkey()): OpenStatus? {
        if (schedule.isNullOrBlank()) return null
        if (schedule == OPEN_AIR) return OpenStatus.OpenAir
        if (schedule == ALL_DAY) return OpenStatus.Open(null, false)
        val rules = readRules(schedule) ?: return null

        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val today = rulesOn(rules, now, 0)
        if (today.any { it.open == null }) return null

        // Dün başlayıp gece yarısını aşan çalışma (18:00 – 02:00)
        rulesOn(rules, now, -1).firstOrNull { it.open != null && minute < it.close - DAY }
            ?.let { return open(it.close - DAY - minute, it.close - DAY) }
        today.firstOrNull { minute >= it.open!! && minute < it.close }
            ?.let { return open(it.close - minute, it.close % DAY) }

        for (d in 0..7) {
            val next = rulesOn(rules, now, d).mapNotNull { it.open }.filter { d > 0 || it > minute }.minOrNull()
            if (next != null) return OpenStatus.Closed(next, d, isoDay(shift(now, d)))
        }
        return null
    }

    private fun open(minutesLeft: Int, closesAt: Int) = OpenStatus.Open(closesAt, minutesLeft <= SOON_MINUTES)

    private fun shift(now: Calendar, days: Int) = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, days) }

    /** Pazartesi = 1 … Pazar = 7 */
    private fun isoDay(c: Calendar) = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1

    private fun rulesOn(rules: List<Rule>, now: Calendar, offset: Int): List<Rule> {
        val c = shift(now, offset)
        return rules.filter { c.get(Calendar.MONTH) + 1 in it.months && isoDay(c) in it.days }
    }

    /** Çözülmüş saatler: aynı metin her dakika, her kart için yeniden okunmasın. */
    private val parsed = ConcurrentHashMap<String, List<Rule>>()

    private fun readRules(schedule: String): List<Rule>? = parsed[schedule] ?: try {
        schedule.split(";").map { part ->
            val (months, days, hours) = part.split("|")
            fun cycle(s: String) = s.split("-").map { it.toInt() }.let { Cycle(it[0], it[1]) }
            if (hours == "?") Rule(cycle(months), cycle(days), null, 0)
            else {
                val (from, to) = hours.split("-").map { t -> t.split(":").let { it[0].toInt() * 60 + it[1].toInt() } }
                Rule(cycle(months), cycle(days), from, if (to <= from) to + DAY else to)
            }
        }.also { parsed[schedule] = it }
    } catch (e: RuntimeException) {
        null // Bozuk kayıt: durum gösterilmez
    }

    // ------------------------------------------------------------------ Seçilen saatler (mekan ekleme ekranı)

    /** Aynı saatlerde açık günler (1 = Pazartesi). [close] <= [open] ise ertesi gün kapanır; 0 = gece yarısı. */
    data class Block(val days: Set<Int>, val open: Int, val close: Int)

    /** Blokları schedule biçimine çevirir: "1-12|1-5|09:00-18:00;1-12|6-6|10:00-14:00" */
    fun write(blocks: List<Block>): String = blocks.flatMap { b ->
        runs(b.days).map { (from, to) -> "1-12|$from-$to|${clock(b.open)}-${clock(b.close)}" }
    }.joinToString(";")

    /** schedule -> bloklar. Mevsime göre değişen veya bir günü belirsiz olan saatler bloklarla anlatılamaz: null. */
    fun blocks(schedule: String): List<Block>? {
        val rules = readRules(schedule) ?: return null
        if (rules.any { it.open == null || it.months.from != 1 || it.months.to != 12 }) return null
        val blocks = rules.groupBy { it.open!! to it.close % DAY }.map { (time, same) ->
            Block((1..7).filter { d -> same.any { d in it.days } }.toSet(), time.first, time.second)
        }
        val days = blocks.flatMap { it.days }
        return blocks.takeIf { days.size == days.toSet().size } // Öğle arası gibi bölünmüş gün yok
    }

    /** Ardışık günleri birleştirir: {1,2,3,4,5,7} -> (1,5), (7,7) */
    fun runs(days: Set<Int>): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        for (d in days.sorted()) {
            val last = out.lastOrNull()
            if (last != null && last.second == d - 1) out[out.lastIndex] = last.first to d else out += d to d
        }
        return out
    }

    private fun clock(minutes: Int) = String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)
}
