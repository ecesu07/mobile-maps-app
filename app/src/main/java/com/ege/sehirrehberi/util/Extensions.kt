package com.ege.sehirrehberi.util

import android.app.ActivityManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.location.Location
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.DrawableCrossFadeFactory
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.Place
import com.google.android.material.chip.Chip
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/*
 * Uygulama genelinde tekrar tekrar kullanılan küçük yardımcı fonksiyonlar (Kotlin extension).
 */

private val TR = Locale("tr", "TR")   // Türkçe mekan adlarında aramayı doğru yapmak için (İ/ı)

/*
 * Tarih ve sayı biçimleri CİHAZ DİLİNE göre seçilir:
 * getBestDateTimePattern, verilen alanlar için o dilin doğal sırasını ve 12/24 saat tercihini verir.
 *   Türkçe : "8 Oca 2027 Cum 20:00"     İngilizce: "Fri, Jan 8, 2027, 8:00 PM"
 */
private val datePatterns = ConcurrentHashMap<Pair<Locale, String>, String>()

private fun Long.formatWith(skeleton: String): String {
    val locale = Locale.getDefault()
    // Biçim aramak yavaştır; listede her kartta tekrarlanmasın
    val pattern = datePatterns.getOrPut(locale to skeleton) { DateFormat.getBestDateTimePattern(locale, skeleton) }
    return SimpleDateFormat(pattern, locale).format(Date(this))
}

/** İki nokta arasındaki kuş uçuşu mesafe (metre). */
fun Location.distanceTo(place: Place): Float {
    val out = FloatArray(1)
    Location.distanceBetween(latitude, longitude, place.latitude, place.longitude, out)
    return out[0]
}

/** 850 -> "850 m", 2345 -> "2,3 km" (Türkçe) / "2.3 km" (İngilizce) */
fun Float.formatDistance(): String =
    if (this < 1000) "${this.toInt()} m" else String.format(Locale.getDefault(), "%.1f km", this / 1000)

/** Etkinlik tarihi (detay ekranı) */
fun Long.formatEventDate(): String = formatWith("EEEdMMMyyyyjmm")

/** Kısa etkinlik tarihi (kartlar için) */
fun Long.formatEventShort(): String = formatWith("dMMMjmm")

/** Yorum tarihi */
fun Long.formatShortDate(): String = formatWith("dMMMyyyy")

/** Ortalama puan metni: 4.333 -> "4,3" / "4.3" */
fun Double.formatRating(): String = String.format(Locale.getDefault(), "%.1f", this)

/** Etkinlik geçmişte mi kaldı? (2 saatlik süre bitmişse) */
fun Long.isPastEvent(): Boolean = this + 2 * 60 * 60 * 1000L < System.currentTimeMillis()

/** Türkçe karakterlere duyarlı küçük harf (arama için: "İ" -> "i"). */
fun String.lowerTr(): String = lowercase(TR)

/** Wikimedia, isteklerde uygulamayı tanıtan bir User-Agent ister; yoksa indirmeyi reddedebilir. */
private val PHOTO_HEADERS = LazyHeaders.Builder()
    .setHeader("User-Agent", "SocialCityIzmir/1.0 (https://github.com/ecesu07/mobile-maps-app)")
    .build()

/** Glide'a verilecek adres: internet fotoğraflarına User-Agent eklenir, diğerleri olduğu gibi kalır. */
fun photoSource(path: String?): Any? = if (path != null && path.startsWith("https://")) GlideUrl(path, PHOTO_HEADERS) else path

/** Fotoğraf internetten gelince parlayan zeminin üstünde yumuşakça belirir (önbellekten gelirse beklemeden). */
private val PHOTO_FADE = DrawableTransitionOptions.withCrossFade(
    DrawableCrossFadeFactory.Builder(220).setCrossFadeEnabled(true).build()
)

/** Yavaş bağlantıda fotoğraf için beklenecek süre (Glide'ın varsayılanı 2,5 sn'dir; zayıf internette yetmez). */
const val PHOTO_TIMEOUT_MS = 15_000

/** Hazır fotoğrafın 500 px'lik küçük hâli (listelere yeter, yaklaşık üçte bir veri); diğerleri olduğu gibi kalır. */
fun smallPhoto(path: String?): String? = path?.replace("/960px-", "/500px-")

private var lowRam: Boolean? = null

/** Belleği az telefonlarda fotoğraflar yarı bellekle (RGB_565) açılır. */
private fun RequestBuilder<Drawable>.photoOptions(context: Context): RequestBuilder<Drawable> {
    val low = lowRam ?: (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice.also { lowRam = it }
    return centerCrop().timeout(PHOTO_TIMEOUT_MS)
        .format(if (low) DecodeFormat.PREFER_RGB_565 else DecodeFormat.PREFER_ARGB_8888)
        .error(R.drawable.bg_photo_placeholder)
        .fallback(R.drawable.bg_photo_placeholder)
}

/**
 * Fotoğraf yükleme (Glide): internet adresi, dosya yolu veya URI olabilir. Önbellekleme otomatik.
 *
 * Hazır fotoğrafların iki boyu vardır. Büyük boy istenince, küçüğü önbellekteyse hemen gösterilir ve büyüğü
 * gelince yerini alır. İstenen boy yüklenemezse (ör. internet yok) diğeri denenir.
 * @param small   Listelerdeki küçük kareler için true
 * @param onReady Bir fotoğraf ekrana gelince (veya hiçbiri yüklenemeyince) çağrılır.
 */
fun ImageView.loadPhoto(path: String?, small: Boolean = false, onReady: (() -> Unit)? = null) {
    val glide = Glide.with(this)
    val wanted = if (small) smallPhoto(path) else path
    val other = if (small) path else smallPhoto(path)
    var request = glide.load(photoSource(wanted)).photoOptions(context)
        .placeholder(ShimmerDrawable(context))
        .transition(PHOTO_FADE)
        .listener(ReadyListener(onReady, alsoOnFail = true))
    if (wanted != other) {
        request = request.error(glide.load(photoSource(other)).photoOptions(context))
        if (!small) request = request.thumbnail(
            glide.load(photoSource(other)).photoOptions(context)
                .onlyRetrieveFromCache(true).listener(ReadyListener(onReady, alsoOnFail = false))
        )
    }
    request.into(this)
}

private class ReadyListener(private val onReady: (() -> Unit)?, private val alsoOnFail: Boolean) : RequestListener<Drawable> {
    override fun onLoadFailed(e: GlideException?, model: Any?, target: Target<Drawable>, isFirstResource: Boolean): Boolean {
        if (alsoOnFail) onReady?.invoke()
        return false
    }

    override fun onResourceReady(
        resource: Drawable, model: Any, target: Target<Drawable>, dataSource: DataSource, isFirstResource: Boolean
    ): Boolean {
        onReady?.invoke()
        return false
    }
}

/** Dokunma geri bildirimi: öğe kısa bir an zıplar, telefon hafifçe titrer. */
fun View.pop(delayMs: Long = 0, haptic: Boolean = true) {
    if (haptic) performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    animate().cancel()
    scaleX = 0.7f
    scaleY = 0.7f
    animate().scaleX(1f).scaleY(1f).setStartDelay(delayMs).setDuration(320).setInterpolator(OvershootInterpolator(3f)).start()
}

/** Kısa durum: "Açık", "Kapalı", "Birazdan kapanıyor", "Açık alan" (listeler). */
fun OpenStatus.shortLabel(context: Context): String = context.getString(
    when (this) {
        OpenStatus.OpenAir -> R.string.status_open_air
        is OpenStatus.Open -> if (soon) R.string.status_closing_soon else R.string.status_open
        is OpenStatus.Closed -> R.string.status_closed
    }
)

/** Uzun durum: "Açık · Kapanış 19:00", "Kapalı · Yarın 09:00" (detay ekranı). */
fun OpenStatus.longLabel(context: Context): String {
    val label = shortLabel(context)
    val detail = when (this) {
        OpenStatus.OpenAir -> null
        is OpenStatus.Open -> closesAt?.let { context.getString(R.string.status_closes_at, it.formatClock()) }
        is OpenStatus.Closed -> when (inDays) {
            0 -> context.getString(R.string.status_opens_at, opensAt.formatClock())
            1 -> context.getString(R.string.status_opens_tomorrow, opensAt.formatClock())
            else -> dayName(day) + " " + opensAt.formatClock()
        }
    }
    return if (detail == null) label else "$label · $detail"
}

/** Mekanın çalışma saatleri metni; bilinmiyorsa null. Hazır metin yoksa seçilen saatlerden, ekrandaki dilde üretilir. */
fun Place.hoursText(context: Context): String? {
    if (openingHours.isNotBlank()) return openingHours
    return when (val s = schedule) {
        null -> null
        OpeningHours.OPEN_AIR -> context.getString(R.string.hours_text_open_air)
        OpeningHours.ALL_DAY -> context.getString(R.string.hours_text_all_day)
        else -> OpeningHours.blocks(s)?.let { blocks ->
            val closed = (1..7).toSet() - blocks.flatMap { it.days }.toSet()
            val lines = blocks.sortedBy { it.days.minOrNull() }
                .map { "${it.days.daysText(context)} ${it.open.formatClock()} – ${it.close.formatClock()}" }
            (lines + listOfNotNull(closed.takeIf { it.isNotEmpty() }?.let { context.getString(R.string.hours_text_closed, it.daysText(context)) }))
                .joinToString("\n")
        }
    }
}

/** {1..7} -> "Her gün", {1,2,3,4,5,7} -> "Pzt–Cum, Paz" */
private fun Set<Int>.daysText(context: Context): String =
    if (size == 7) context.getString(R.string.hours_every_day)
    else OpeningHours.runs(this).joinToString(", ") { (from, to) ->
        if (from == to) dayName(from) else dayName(from) + "–" + dayName(to)
    }

/** Haftanın [day]. gününün adı (1 = Pazartesi): "Pzt" veya [long] ise "Pazartesi" */
fun dayName(day: Int, long: Boolean = false): String =
    DateFormatSymbols.getInstance().run { if (long) weekdays else shortWeekdays }[day % 7 + 1]

/** 540 -> "09:00" / "9:00 AM" (uygulamanın diline göre) */
fun Int.formatClock(): String {
    val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, this@formatClock / 60 % 24); set(Calendar.MINUTE, this@formatClock % 60) }
    return c.timeInMillis.formatWith("jmm")
}

/** Duruma göre yazı rengi: yeşil / turuncu / kırmızı. */
fun OpenStatus.statusColor(context: Context): Int = ContextCompat.getColor(
    context,
    when (this) {
        is OpenStatus.Closed -> R.color.error
        is OpenStatus.Open -> if (soon) R.color.status_soon else R.color.status_open
        OpenStatus.OpenAir -> R.color.status_open
    }
)

fun Fragment.toast(msg: String) = Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

fun View.visibleIf(condition: Boolean) {
    visibility = if (condition) View.VISIBLE else View.GONE
}

/**
 * Kategori "tabela etiketi": kategori renginde küçük bir zemin, beyaz simge ve beyaz yazı.
 * Harita kartında, liste kartlarında ve detay ekranında aynı görünüm için ortak kullanılır.
 */
fun android.widget.TextView.bindCategoryTag(category: com.ege.sehirrehberi.data.model.Category) {
    setText(category.labelRes)
    setTextColor(android.graphics.Color.WHITE)
    backgroundTintList = android.content.res.ColorStateList.valueOf(category.color)
    val icon = androidx.core.content.ContextCompat.getDrawable(context, category.iconRes)?.mutate()
    val size = (14 * resources.displayMetrics.density).toInt()
    icon?.setBounds(0, 0, size, size)
    icon?.setTint(android.graphics.Color.WHITE)
    setCompoundDrawablesRelative(icon, null, null, null)
}

/** Liste kartının solundaki yuvarlak kategori simgesi: kategori renginde daire, içinde beyaz simge. */
fun ImageView.bindCategoryIcon(category: com.ege.sehirrehberi.data.model.Category) {
    setImageResource(category.iconRes)
    imageTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.WHITE)
    backgroundTintList = android.content.res.ColorStateList.valueOf(category.color)
}

/**
 * Kategori filtre çipi (harita ve Mekanlar listesi). [category] null ise "Tümü" çipidir.
 * Seçiliyken kategori rengine ("Tümü" turkuaza) boyanır, seçili değilken beyaz kalır.
 */
fun Chip.bindFilter(category: Category?) {
    fun color(id: Int) = ContextCompat.getColor(context, id)
    setText(category?.labelRes ?: R.string.filter_all)
    setChipIconResource(category?.iconRes ?: R.drawable.ic_all)
    val fill = category?.color ?: color(R.color.action)
    val onFill = if (category == null) color(R.color.on_action) else Color.WHITE
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    chipBackgroundColor = ColorStateList(states, intArrayOf(fill, color(R.color.ui_card)))
    setTextColor(ColorStateList(states, intArrayOf(onFill, color(R.color.ui_text))))
    chipIconTint = ColorStateList(states, intArrayOf(onFill, fill))
}

/** Koyu tema açık mı? (Harita stilini seçmek için) */
fun android.content.Context.isNightMode(): Boolean =
    (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
