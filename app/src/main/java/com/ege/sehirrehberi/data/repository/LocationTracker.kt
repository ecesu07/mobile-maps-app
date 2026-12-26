package com.ege.sehirrehberi.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

/**
 * GPS KONUM SERVİSİ
 * Google Play Services'in FusedLocationProviderClient sınıfını kullanır.
 * (GPS + Wi-Fi + baz istasyonu verilerini birleştirerek en doğru konumu, en az pil harcayarak verir.)
 *
 * Akış:
 *  1. Konum izni var mı?                         -> hasPermission()
 *  2. Telefonun konum servisi (GPS) açık mı?     -> checkLocationSettings() — kapalıysa sistemin
 *                                                   "Konumu aç" penceresi gösterilir
 *  3. Hemen GÜNCEL bir GPS konumu iste           -> requestFreshLocation() (getCurrentLocation)
 *  4. Uygulama ön plandayken sürekli güncelle    -> start() / stop() (MainActivity onStart/onStop)
 *     Harita kapalıyken seyrek ve GPS'siz          -> setPrecise()
 *
 * Son konum LiveData olarak tüm ekranlara yayılır.
 */
class LocationTracker(private val context: Context) {

    private val client = LocationServices.getFusedLocationProviderClient(context)
    private val settingsClient = LocationServices.getSettingsClient(context)

    private val _location = MutableLiveData<Location?>(null) // başlangıçta "konum yok"
    /** Son bilinen kullanıcı konumu (izin yoksa null). */
    val location: LiveData<Location?> = _location

    private val _searching = MutableLiveData(false)
    /** İlk GPS konumu aranıyor mu? (Haritada "Finding your location…" göstermek için) */
    val searching: LiveData<Boolean> = _searching

    private var listening = false

    /** Harita ekranı açık mı? (bkz. [setPrecise]) */
    private var precise = true

    // Harita açıkken: 5 saniyede bir, en az 10 metre hareket edince (yüksek doğruluk = GPS)
    private val preciseRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
        .setMinUpdateDistanceMeters(10f)
        .build()

    // Diğer ekranlarda yalnızca "350 m" gibi uzaklıklar yazar: dakikada bir, en az 50 metre, GPS'siz (Wi-Fi / baz istasyonu)
    private val relaxedRequest = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 60_000L)
        .setMinUpdateDistanceMeters(50f)
        .build()

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { setLocation(it) }
        }
    }

    private fun setLocation(loc: Location) {
        _location.value = loc
        _searching.value = false
    }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Telefonun konum servisi (Ayarlar > Konum) açık mı? */
    fun isLocationServiceOn(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    /**
     * Konum ayarlarını kontrol eder. GPS kapalıysa Google Play Services bir
     * ResolvableApiException döndürür; ekran bunu kullanarak sistemin
     * "Cihaz konumunu aç" penceresini gösterir.
     *
     * @param onReady  Ayarlar uygun (GPS açık)
     * @param onNeedsResolution  GPS kapalı, pencere gösterilmeli
     */
    fun checkLocationSettings(onReady: () -> Unit, onNeedsResolution: (ResolvableApiException) -> Unit) {
        val settingsRequest = LocationSettingsRequest.Builder()
            .addLocationRequest(preciseRequest)
            .setAlwaysShow(true)
            .build()
        settingsClient.checkLocationSettings(settingsRequest)
            .addOnSuccessListener { onReady() }
            .addOnFailureListener { e ->
                if (e is ResolvableApiException) onNeedsResolution(e) else onReady()
            }
    }

    /**
     * Önbellekteki eski konumu değil, şu an GPS'ten TAZE bir konum ister.
     * Sonuç gelene kadar searching = true olur.
     */
    @SuppressLint("MissingPermission") // İzin hasPermission() ile kontrol ediliyor
    fun requestFreshLocation() {
        if (!hasPermission()) return
        if (_location.value == null) _searching.value = true

        // Önce son bilinen konum (varsa) — harita hemen doğru yerde açılsın
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null && _location.value == null) setLocation(loc)
        }

        // Ardından güncel GPS konumu (en fazla 15 sn beklenir)
        val current = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMaxUpdateAgeMillis(0)        // önbellekteki konumu kabul etme
            .setDurationMillis(15_000L)
            .build()
        client.getCurrentLocation(current, CancellationTokenSource().token)
            .addOnSuccessListener { loc -> if (loc != null) setLocation(loc) else _searching.value = false }
            .addOnFailureListener { _searching.value = false }
    }

    /** İzin varsa sürekli konum dinlemeyi başlatır. */
    @SuppressLint("MissingPermission")
    fun start() {
        if (listening || !hasPermission()) return
        listening = true
        requestFreshLocation()
        listen()
    }

    /** Aynı dinleyiciyle yeniden çağrılınca önceki istek bunun yerini alır. */
    @SuppressLint("MissingPermission")
    private fun listen() {
        client.requestLocationUpdates(if (precise) preciseRequest else relaxedRequest, callback, Looper.getMainLooper())
    }

    /** Pil tasarrufu: harita görünürken hassas GPS, diğer ekranlarda seyrek ve yaklaşık konum. */
    fun setPrecise(on: Boolean) {
        if (precise == on) return
        precise = on
        if (listening && hasPermission()) listen()
    }

    fun stop() {
        if (!listening) return
        listening = false
        client.removeLocationUpdates(callback)
        _searching.value = false
    }

    /** GPS sonradan açıldıysa dinlemeyi baştan başlatır. */
    fun restart() {
        stop()
        start()
    }
}
