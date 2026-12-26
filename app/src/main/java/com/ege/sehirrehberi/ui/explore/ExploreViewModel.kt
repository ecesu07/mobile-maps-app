package com.ege.sehirrehberi.ui.explore

import android.location.Location
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.data.repository.LocationTracker
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.PlaceFilter
import com.ege.sehirrehberi.ui.common.RadiusOptions
import com.ege.sehirrehberi.ui.common.app
import com.ege.sehirrehberi.ui.common.minuteTicker
import com.ege.sehirrehberi.util.OpeningHours
import com.ege.sehirrehberi.util.distanceTo
import com.ege.sehirrehberi.util.isOpen
import com.google.android.gms.maps.model.CameraPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

/**
 * Harita ekranının durumu:
 *  - Arama metni ve seçili kategori (filtre)
 *  - Mesafe sınırı ("çevredeki mekanlar"): üstteki Mesafe butonuyla seçilir, kaydedilir (bkz. RadiusOptions)
 *  - Seçili pin (alttaki özet kart)
 *  - Kamera konumu ve izin istendi mi bilgisi
 * Bunların hepsi ekran döndürüldüğünde korunur.
 */
class ExploreViewModel(
    repo: PlaceRepository,
    tracker: LocationTracker,
    /** Uygulama genelinde ortak mesafe sınırı (km); bkz. RadiusOptions. Harita butonundan değiştirilir. */
    val radiusKm: MutableStateFlow<Float>,
    userId: Long
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val _category = MutableStateFlow<Category?>(null)
    val category: Category? get() = _category.value
    val currentQuery: String get() = query.value

    /** "Şu an açık" filtresi: saatleri bilinmeyen mekanlar da gizlenir. */
    private val _openNow = MutableStateFlow(false)
    val openNow: Boolean get() = _openNow.value

    /**
     * Kategorilerin ekrandaki adları ("Kafe" yazınca kafeler de bulunsun diye).
     * Ekran tarafından verilir; böylece dil değişince yeni dildeki adlar kullanılır.
     */
    private val categoryLabels = MutableStateFlow<Map<Category, String>>(emptyMap())

    /** Arama + kategori filtresi (mesafe hariç). */
    private val filtered = combine(repo.observeAll(userId), query, _category, categoryLabels) { list, q, c, labels ->
        list.filter { place -> PlaceFilter.matches(place, q, c) { labels[it] ?: it.name } }
    }

    /**
     * Haritada gösterilecek mekanlar: Arama, kategori, mesafe sınırı ve "Şu an açık" uygulanmış liste.
     * Konum bilinmiyorsa mesafe filtresi uygulanmaz (hiçbir şeyi gizlemeyelim).
     */
    val places: LiveData<List<PlaceWithStats>> =
        combine(filtered, tracker.location.asFlow(), radiusKm, _openNow, minuteTicker()) { list, loc, radius, openNow, _ ->
            list
                .filter { loc == null || RadiusOptions.isNoLimit(radius) || loc.distanceTo(it.place) <= radius * 1000 }
                .filter { !openNow || OpeningHours.status(it.place.schedule)?.isOpen == true }
        }.distinctUntilChanged().flowOn(Dispatchers.Default).asLiveData() // Süzme arka planda; sonuç aynıysa harita yenilenmez

    /** Haritada çizilecek "çevre" dairesi: (merkez, yarıçap metre) — sınır yoksa null. */
    val radiusCircle: LiveData<Pair<Location, Double>?> =
        combine(tracker.location.asFlow(), radiusKm) { loc, radius ->
            if (loc == null || RadiusOptions.isNoLimit(radius)) null else loc to radius * 1000.0
        }.asLiveData()

    private val _selectedId = MutableLiveData<Long?>(null)
    val selectedId: LiveData<Long?> = _selectedId

    /** Seçili pinin güncel verisi (filtre dışı kalırsa kart kapanır). */
    val selectedPlace: LiveData<PlaceWithStats?> = MediatorLiveData<PlaceWithStats?>().apply {
        fun update() { value = places.value?.firstOrNull { it.place.id == _selectedId.value } }
        addSource(places) { update() }
        addSource(_selectedId) { update() }
    }

    /** Döndürmeden sonra haritayı aynı yerde açmak için son kamera konumu. */
    var cameraPosition: CameraPosition? = null

    /**
     * Kameranın en son sığdırıldığı daire yarıçapı. Mesafe DEĞİŞİNCE harita daireyi tam gösterecek
     * şekilde ayarlanır; konum her güncellendiğinde (5 sn) veya ekran dönünce tekrar ayarlanmaz.
     */
    var fittedRadiusKm: Float? = null

    /** İlk konum geldiğinde kamerayı bir kez kullanıcıya odaklamak için. */
    var centeredOnUser = false

    /** Konum izni bir kez istendiyse döndürmede tekrar sorulmasın. */
    var permissionAsked = false

    /** "GPS'i aç" penceresi bir kez gösterildiyse döndürmede tekrar gösterilmesin. */
    var settingsAsked = false

    fun setQuery(q: String) { query.value = q }
    fun setRadius(km: Float) { radiusKm.value = km }
    fun setCategoryLabels(labels: Map<Category, String>) { categoryLabels.value = labels }
    fun setOpenNow(on: Boolean) { _openNow.value = on }
    fun setCategory(c: Category?) { _category.value = c }
    fun select(id: Long?) { _selectedId.value = id }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = app
                ExploreViewModel(
                    repo = application.placeRepository,
                    tracker = application.locationTracker,
                    radiusKm = application.nearbyRadiusKm,
                    userId = application.session.currentUserId
                )
            }
        }
    }
}
