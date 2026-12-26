package com.ege.sehirrehberi.ui.addplace

import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.util.OpeningHours

/**
 * Mekan ekleme ekranındaki "Çalışma saatleri" seçimi. Saat elle YAZILMAZ; seçenek, gün ve saat seçilir.
 * Böylece her kayıt programın okuyabildiği biçimde olur (bkz. OpeningHours).
 *
 * @param blocks Yalnızca [Mode.CUSTOM] için: hangi günler, kaçtan kaça. Hiçbir blokta olmayan gün kapalıdır.
 */
data class HoursForm(val mode: Mode = Mode.UNKNOWN, val blocks: List<OpeningHours.Block> = emptyList()) {

    enum class Mode {
        /** Saatler bilinmiyor: boş kaydedilir, tahmin edilmez. */
        UNKNOWN,
        CUSTOM,
        ALL_DAY,
        OPEN_AIR,
        /** Yalnızca düzenlemede: yaz/kış saati veya not içeren hazır bilgi, seçeneklerle gösterilemediği için aynen korunur. */
        KEEP
    }

    enum class Problem { NO_DAYS, SAME_TIME }

    val schedule: String?
        get() = when (mode) {
            Mode.CUSTOM -> OpeningHours.write(blocks)
            Mode.ALL_DAY -> OpeningHours.ALL_DAY
            Mode.OPEN_AIR -> OpeningHours.OPEN_AIR
            Mode.UNKNOWN, Mode.KEEP -> null
        }

    val problem: Problem?
        get() = when {
            mode != Mode.CUSTOM -> null
            blocks.any { it.days.isEmpty() } -> Problem.NO_DAYS
            blocks.any { it.open == it.close } -> Problem.SAME_TIME
            else -> null
        }

    /** Aynı seçim mi? (Başka seçeneğe geçip geri dönünce kalan bloklar sayılmaz) */
    fun sameAs(other: HoursForm?) = mode == other?.mode && (mode != Mode.CUSTOM || blocks == other.blocks)

    fun withMode(new: Mode) = copy(mode = new, blocks = if (new == Mode.CUSTOM && blocks.isEmpty()) listOf(DEFAULT) else blocks)

    /** Günü [index]. blokta açar / kapatır. Bir gün tek blokta olabilir: burada açılınca diğerlerinden çıkar. */
    fun toggleDay(index: Int, day: Int): HoursForm {
        val adding = day !in blocks[index].days
        return copy(blocks = blocks.mapIndexed { i, b ->
            b.copy(days = if (i == index && adding) b.days + day else b.days - day)
        })
    }

    fun withTime(index: Int, opening: Boolean, minutes: Int) = copy(blocks = blocks.mapIndexed { i, b ->
        if (i != index) b else if (opening) b.copy(open = minutes) else b.copy(close = minutes)
    })

    /** Farklı saatli günler için yeni blok: boştaki günlerle, hiç boş gün yoksa hafta sonuyla başlar. */
    fun addBlock(): HoursForm {
        val used = blocks.flatMap { it.days }.toSet()
        val free = (1..7).toSet() - used
        val days = when {
            free.isNotEmpty() -> free
            blocks.all { (it.days - WEEKEND).isNotEmpty() } -> WEEKEND
            else -> emptySet()
        }
        val last = blocks.last()
        return copy(blocks = blocks.map { it.copy(days = it.days - days) } + last.copy(days = days))
    }

    fun removeBlock(index: Int) = copy(blocks = blocks.filterIndexed { i, _ -> i != index })

    companion object {
        const val MAX_BLOCKS = 4
        private val WEEKEND = setOf(6, 7)
        private val DEFAULT = OpeningHours.Block((1..7).toSet(), 9 * 60, 18 * 60)

        /** Kayıtlı mekanın saatlerini forma çevirir. */
        fun of(place: Place): HoursForm {
            val schedule = place.schedule
            if (schedule == null) return HoursForm(if (place.openingHours.isBlank()) Mode.UNKNOWN else Mode.KEEP)
            if (schedule == OpeningHours.OPEN_AIR) return HoursForm(Mode.OPEN_AIR)
            if (schedule == OpeningHours.ALL_DAY) return HoursForm(Mode.ALL_DAY)
            return OpeningHours.blocks(schedule)?.let { HoursForm(Mode.CUSTOM, it) } ?: HoursForm(Mode.KEEP)
        }
    }
}
