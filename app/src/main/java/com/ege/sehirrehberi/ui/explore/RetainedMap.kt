package com.ege.sehirrehberi.ui.explore

import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.util.isNightMode
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.MapStyleOptions

/**
 * KEŞFET HARİTASI SEKMELER ARASINDA KAPANMAZ
 *
 * Alt menüden başka sekmeye geçince Keşfet ekranının görünümü yok edilir. Harita da onunla kapansaydı her
 * dönüşte sıfırdan kurulup karolarını yeniden yüklerdi (en yavaş adım). Bu yüzden harita MainActivity'ye
 * aittir: ekran açılınca içine takılır, kapanınca çıkarılıp bekletilir.
 *
 * Beklerken durdurulur: çizim yapmaz, konum dinlemez. Activity kapanınca (ör. ekran döndürme, tema
 * değişimi) gerçekten yok edilir; kamera konumu ExploreViewModel'de saklandığı için kaybolmaz.
 */
class RetainedMap(private val activity: AppCompatActivity) {

    private var view: MapView? = null
    private var configured = false

    /** Haritanın şu an takılı olduğu ekran (bekliyorsa null) ve durumu. */
    private var owner: LifecycleOwner? = null
    private var started = false
    private var resumed = false

    /** Takılı olduğu ekranın durumunu haritaya iletir (MapView bunu kendisi yapmaz). */
    private val follower = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) { view?.onStart(); started = true }
        override fun onResume(owner: LifecycleOwner) { view?.onResume(); resumed = true }
        override fun onPause(owner: LifecycleOwner) = pause()
        override fun onStop(owner: LifecycleOwner) = stop()
    }

    init {
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = destroy()
        })
    }

    /** Haritayı [container] içine takar; ilk kullanımda oluşturur. [onReady] harita hazır olunca çağrılır. */
    fun attach(container: ViewGroup, screen: LifecycleOwner, onReady: (GoogleMap) -> Unit) {
        release() // Önceki ekran henüz kapanmadıysa ondan al
        val map = view ?: MapView(activity).also { it.onCreate(null); view = it }
        container.addView(map, 0, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        owner = screen
        screen.lifecycle.addObserver(follower)
        map.getMapAsync { googleMap ->
            configure(googleMap)
            onReady(googleMap)
        }
    }

    /** Ekran kapandı: harita hâlâ ondaysa çıkarılıp bekletilir (bu arada yeni ekrana takıldıysa dokunulmaz). */
    fun detach(container: ViewGroup) {
        if (view?.parent === container) release()
    }

    /** Telefonun belleği azaldı: kullanılmayan harita tamamen bırakılır, sonraki açılışta yeniden kurulur. */
    fun onLowMemory() {
        if (owner == null) destroy() else view?.onLowMemory()
    }

    /** Bir kez yapılan ayarlar: uygulamanın paletine uygun stil (açık / koyu) ve düğmeler. */
    private fun configure(map: GoogleMap) {
        if (configured) return
        configured = true
        val style = if (activity.isNightMode()) R.raw.map_style_dark else R.raw.map_style_light
        map.setMapStyle(MapStyleOptions.loadRawResourceStyle(activity, style))
        map.uiSettings.apply {
            isZoomControlsEnabled = false
            isMyLocationButtonEnabled = false // Kendi butonumuzu kullanıyoruz
            isMapToolbarEnabled = false
            isCompassEnabled = true
        }
    }

    private fun pause() {
        if (resumed) view?.onPause()
        resumed = false
    }

    private fun stop() {
        pause()
        if (started) view?.onStop()
        started = false
    }

    private fun release() {
        owner?.lifecycle?.removeObserver(follower)
        owner = null
        stop()
        (view?.parent as? ViewGroup)?.removeView(view)
    }

    private fun destroy() {
        release()
        view?.onDestroy()
        view = null
        configured = false
    }
}
