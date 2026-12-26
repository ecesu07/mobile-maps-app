package com.ege.sehirrehberi.util

import android.location.Location
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Place
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Uygulama genelinde tekrar tekrar kullanılan küçük yardımcı fonksiyonlar (Kotlin extension).
 */

private val TR = Locale("tr", "TR")   // Türkçe mekan adlarında aramayı doğru yapmak için (İ/ı)
private val EN = Locale.US             // Arayüz İngilizce: tarih ve sayı biçimleri

/** İki nokta arasındaki kuş uçuşu mesafe (metre). */
fun Location.distanceTo(place: Place): Float {
    val out = FloatArray(1)
    Location.distanceBetween(latitude, longitude, place.latitude, place.longitude, out)
    return out[0]
}

/** 850 -> "850 m", 2345 -> "2.3 km" */
fun Float.formatDistance(): String =
    if (this < 1000) "${this.toInt()} m" else String.format(EN, "%.1f km", this / 1000)

/** Etkinlik tarihi: "Fri, Jan 8, 2027 at 8:00 PM" */
fun Long.formatEventDate(): String =
    SimpleDateFormat("EEE, MMM d, yyyy 'at' h:mm a", EN).format(Date(this))

/** Kısa etkinlik tarihi (kartlar için): "Jan 8, 8:00 PM" */
fun Long.formatEventShort(): String =
    SimpleDateFormat("MMM d, h:mm a", EN).format(Date(this))

/** Yorum tarihi: "Dec 20, 2026" */
fun Long.formatShortDate(): String =
    SimpleDateFormat("MMM d, yyyy", EN).format(Date(this))

/** Ortalama puan metni: 4.333 -> "4.3" */
fun Double.formatRating(): String = String.format(EN, "%.1f", this)

/** Türkçe karakterlere duyarlı küçük harf (arama için: "İ" -> "i"). */
fun String.lowerTr(): String = lowercase(TR)

/** Fotoğraf yükleme (Glide): assets, dosya yolu veya URI olabilir. Önbellekleme otomatik. */
fun ImageView.loadPhoto(path: String?) {
    Glide.with(this)
        .load(path)
        .placeholder(R.drawable.bg_photo_placeholder)
        .error(R.drawable.bg_photo_placeholder)
        .centerCrop()
        .into(this)
}

fun Fragment.toast(msg: String) = Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

fun View.visibleIf(condition: Boolean) {
    visibility = if (condition) View.VISIBLE else View.GONE
}

/**
 * Kategori "tabela etiketi": kategori renginde küçük bir zemin, beyaz simge ve beyaz yazı.
 * Harita kartında, liste kartlarında ve detay ekranında aynı görünüm için ortak kullanılır.
 */
fun android.widget.TextView.bindCategoryTag(category: com.ege.sehirrehberi.data.model.Category) {
    text = category.label
    setTextColor(android.graphics.Color.WHITE)
    backgroundTintList = android.content.res.ColorStateList.valueOf(category.color)
    val icon = androidx.core.content.ContextCompat.getDrawable(context, category.iconRes)?.mutate()
    val size = (14 * resources.displayMetrics.density).toInt()
    icon?.setBounds(0, 0, size, size)
    icon?.setTint(android.graphics.Color.WHITE)
    setCompoundDrawablesRelative(icon, null, null, null)
}

/** Koyu tema açık mı? (Harita stilini seçmek için) */
fun android.content.Context.isNightMode(): Boolean =
    (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
