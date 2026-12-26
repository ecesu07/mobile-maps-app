package com.ege.sehirrehberi.ui.explore

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.PlaceFilter
import com.ege.sehirrehberi.ui.common.app
import com.google.android.gms.maps.model.CameraPosition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/**
 * Harita ekranının durumu:
 *  - Arama metni ve seçili kategori (filtre)
 *  - Seçili pin (alttaki özet kart)
 *  - Kamera konumu ve izin istendi mi bilgisi
 * Bunların hepsi ekran döndürüldüğünde korunur.
 */
class ExploreViewModel(repo: PlaceRepository, userId: Long) : ViewModel() {

    private val query = MutableStateFlow("")
    private val _category = MutableStateFlow<Category?>(null)
    val category: Category? get() = _category.value
    val currentQuery: String get() = query.value

    /** Filtrelenmiş mekan listesi: veritabanı, arama veya kategori değişince otomatik yeniden hesaplanır. */
    val places: LiveData<List<PlaceWithStats>> =
        combine(repo.observeAll(userId), query, _category) { list, q, c ->
            list.filter { PlaceFilter.matches(it, q, c) }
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

    /** İlk konum geldiğinde kamerayı bir kez kullanıcıya odaklamak için. */
    var centeredOnUser = false

    /** Konum izni bir kez istendiyse döndürmede tekrar sorulmasın. */
    var permissionAsked = false

    /** "GPS'i aç" penceresi bir kez gösterildiyse döndürmede tekrar gösterilmesin. */
    var settingsAsked = false

    fun setQuery(q: String) { query.value = q }
    fun setCategory(c: Category?) { _category.value = c }
    fun select(id: Long?) { _selectedId.value = id }

    companion object {
        val Factory = viewModelFactory {
            initializer { ExploreViewModel(app.placeRepository, app.session.currentUserId) }
        }
    }
}
