package com.ege.sehirrehberi.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import com.ege.sehirrehberi.data.model.Place

/**
 * ÖRTÜLÜ (IMPLICIT) INTENT'LER
 * ----------------------------
 * Hocanın istediği "örtülü intent ile harici uygulamalarla veri paylaşımı" bu dosyada.
 *
 * Açık (explicit) intent hangi sınıfın açılacağını belirtir. Örtülü intent ise sadece
 * EYLEMİ (ACTION_VIEW, ACTION_SEND...) ve VERİYİ belirtir; Android bu işi yapabilen
 * uygulamayı (Google Maps, WhatsApp, Telefon, Takvim...) bulur ve açar.
 */
object IntentUtils {

    /** "Yol Tarifi Al": Google Maps uygulamasını navigasyon modunda açar. */
    fun openDirections(context: Context, place: Place) {
        val navUri = Uri.parse("google.navigation:q=${place.latitude},${place.longitude}")
        val mapsIntent = Intent(Intent.ACTION_VIEW, navUri).setPackage("com.google.android.apps.maps")
        try {
            context.startActivity(mapsIntent)
        } catch (e: ActivityNotFoundException) {
            // Google Maps yüklü değilse tarayıcıda Google Maps yol tarifi sayfası açılır
            val web = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${place.latitude},${place.longitude}")
            safeStart(context, Intent(Intent.ACTION_VIEW, web))
        }
    }

    /** "Paylaş": WhatsApp, Gmail, SMS vb. ile mekan bilgisini metin olarak gönderir. */
    fun sharePlace(context: Context, place: Place) {
        val text = buildString {
            appendLine("${place.name} (${place.category.label})")
            appendLine(place.address)
            place.eventTime?.let { appendLine(it.formatEventDate()) }
            appendLine()
            append("Found on Roam: https://www.google.com/maps/search/?api=1&query=${place.latitude},${place.longitude}")
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, place.name)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        // createChooser: kullanıcıya hangi uygulamayla paylaşacağını seçtirir
        safeStart(context, Intent.createChooser(send, "Share place"))
    }

    /** "Ara": Telefon uygulamasını numara yazılı şekilde açar (izin gerektirmez). */
    fun dial(context: Context, phone: String) {
        safeStart(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
    }

    /** "Web sitesi": Tarayıcıda açar. */
    fun openWebsite(context: Context, url: String) {
        safeStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    /** "Takvime Ekle": Etkinliği cihazın takvim uygulamasına ekleme ekranını açar. */
    fun addToCalendar(context: Context, place: Place) {
        val start = place.eventTime ?: return
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, place.name)
            putExtra(CalendarContract.Events.EVENT_LOCATION, place.address)
            putExtra(CalendarContract.Events.DESCRIPTION, place.description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 2 * 60 * 60 * 1000L) // 2 saat
        }
        safeStart(context, intent)
    }

    private fun safeStart(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No app on this phone can open this.", Toast.LENGTH_SHORT).show()
        }
    }
}
