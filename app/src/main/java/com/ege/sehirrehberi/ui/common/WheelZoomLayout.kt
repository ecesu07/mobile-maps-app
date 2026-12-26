package com.ege.sehirrehberi.ui.common

import android.content.Context
import android.graphics.Point
import android.util.AttributeSet
import android.view.InputDevice
import android.view.MotionEvent
import android.widget.FrameLayout
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap

/**
 * FARE TEKERLEĞİ İLE YAKINLAŞTIRMA
 *
 * Google Maps Android SDK fare tekerleğini (emülatörde veya fare bağlı tablette) işlemez.
 * Bu kapsayıcı haritanın etrafına konur: tekerlek hareketini (ACTION_SCROLL) haritaya ulaşmadan
 * yakalar ve imlecin bulunduğu noktaya doğru yakınlaştırır / uzaklaştırır (web haritalarındaki gibi).
 * Dokunmatik hareketler (kaydırma, iki parmakla yakınlaştırma) olduğu gibi haritaya geçer.
 */
class WheelZoomLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    /** Tekerlekle yakınlaştırılacak harita (harita hazır olunca verilir, ekran kapanınca null). */
    var map: GoogleMap? = null

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val googleMap = map
        if (googleMap != null &&
            event.action == MotionEvent.ACTION_SCROLL &&
            event.isFromSource(InputDevice.SOURCE_CLASS_POINTER)
        ) {
            // Tekerlek ileri = pozitif = yakınlaş; geri = uzaklaş. Hassas tekerlek/touchpad küsuratlı değer verir.
            val wheel = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
            if (wheel != 0f) {
                val focus = Point(event.x.toInt(), event.y.toInt()) // İmlecin altındaki nokta yerinde kalır
                googleMap.moveCamera(CameraUpdateFactory.zoomBy(wheel * ZOOM_PER_NOTCH, focus))
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private companion object {
        /** Tekerleğin bir "tık"ı kaç zoom seviyesi (1 = iki kat yakınlık). */
        const val ZOOM_PER_NOTCH = 0.8f
    }
}
