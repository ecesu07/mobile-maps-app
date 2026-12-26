package com.ege.sehirrehberi.ui.addplace

import android.app.Application
import android.location.Geocoder
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.app
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Yeni mekan ekleme / düzenleme ekranının ViewModel'i.
 * Seçilen konum, fotoğraflar, kategori ve etkinlik tarihi burada tutulur;
 * böylece ekran döndürülünce kullanıcının girdiği hiçbir şey kaybolmaz.
 */
class AddPlaceViewModel(
    private val application: Application,
    private val repo: PlaceRepository,
    private val userId: Long,
    private val placeId: Long,
    initialLocation: LatLng?
) : ViewModel() {

    enum class Field { NAME, CATEGORY, DESCRIPTION, LOCATION, EVENT_TIME }

    sealed class Event {
        data class Saved(val placeId: Long, val wasEdit: Boolean) : Event()
        data class Error(val field: Field, val message: String) : Event()
        data class AddressFound(val address: String) : Event()
        data class Message(val text: String) : Event()
    }

    val isEdit = placeId > 0

    private val _location = MutableLiveData(initialLocation)
    val location: LiveData<LatLng?> = _location

    private val _photos = MutableLiveData<List<String>>(emptyList())
    val photos: LiveData<List<String>> = _photos

    private val _category = MutableLiveData<Category?>(null)
    val category: LiveData<Category?> = _category

    private val _eventTime = MutableLiveData<Long?>(null)
    val eventTime: LiveData<Long?> = _eventTime

    private val _saving = MutableLiveData(false)
    val saving: LiveData<Boolean> = _saving

    /** Düzenleme modunda veritabanından okunan mekan (form bir kez doldurulur). */
    private val _editPlace = MutableLiveData<Place?>(null)
    val editPlace: LiveData<Place?> = _editPlace
    var formPopulated = false

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Bu ekranda yeni kopyalanan fotoğraflar (kaydedilmeden çıkılırsa silinir). */
    private val newlyCopied = mutableListOf<String>()
    private var saved = false

    init {
        if (isEdit) viewModelScope.launch {
            repo.getPlace(placeId)?.let { p ->
                _location.value = LatLng(p.latitude, p.longitude)
                _photos.value = p.photos
                _category.value = p.category
                _eventTime.value = p.eventTime
                _editPlace.value = p
            }
        } else if (initialLocation != null) {
            lookupAddress(initialLocation)
        }
    }

    fun setLocation(latLng: LatLng) {
        _location.value = latLng
        lookupAddress(latLng)
    }

    fun setCategory(c: Category) {
        _category.value = c
        if (!c.isEvent) _eventTime.value = null // Mekanlarda tarih olmaz
    }

    fun setEventTime(millis: Long) { _eventTime.value = millis }

    /** Galeriden seçilen fotoğrafları uygulama klasörüne kopyalar (en fazla MAX_PHOTOS). */
    fun addPhotos(uris: List<Uri>) = viewModelScope.launch {
        val current = _photos.value.orEmpty().toMutableList()
        val free = MAX_PHOTOS - current.size
        if (uris.size > free) _events.send(Event.Message("You can add up to $MAX_PHOTOS photos"))
        uris.take(free).forEach { uri ->
            repo.copyPhotoToInternal(uri)?.let { path ->
                current += path
                newlyCopied += path
            }
        }
        _photos.value = current
    }

    fun removePhoto(path: String) {
        _photos.value = _photos.value.orEmpty() - path
        if (newlyCopied.remove(path)) File(path).delete()
    }

    /**
     * Ters coğrafi kodlama (Reverse Geocoding): Koordinattan açık adres bulur.
     * İnternet gerektirir; bulunamazsa sessizce geçilir, kullanıcı adresi elle yazar.
     */
    @Suppress("DEPRECATION") // getFromLocation(…) tüm API seviyelerinde çalışan sürüm
    private fun lookupAddress(latLng: LatLng) = viewModelScope.launch {
        val address = withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext null
                Geocoder(application, Locale.US)
                    .getFromLocation(latLng.latitude, latLng.longitude, 1)
                    ?.firstOrNull()
                    ?.getAddressLine(0)
            } catch (e: Exception) {
                null
            }
        }
        if (address != null) _events.send(Event.AddressFound(address))
    }

    fun save(name: String, description: String, address: String, hours: String, phone: String, website: String) {
        if (_saving.value == true) return
        val loc = _location.value
        val cat = _category.value

        // ---- Doğrulama ----
        val error = when {
            name.isBlank() -> Event.Error(Field.NAME, "Enter a name")
            cat == null -> Event.Error(Field.CATEGORY, "Choose a category")
            description.trim().length < 10 -> Event.Error(Field.DESCRIPTION, "Write at least 10 characters")
            loc == null -> Event.Error(Field.LOCATION, "Tap the map or use your location to pick a spot")
            cat.isEvent && _eventTime.value == null -> Event.Error(Field.EVENT_TIME, "Choose when the event starts")
            else -> null
        }
        if (error != null) {
            viewModelScope.launch { _events.send(error) }
            return
        }

        _saving.value = true
        viewModelScope.launch {
            val base = _editPlace.value
            val place = Place(
                id = base?.id ?: 0,
                name = name.trim(),
                category = cat!!,
                description = description.trim(),
                latitude = loc!!.latitude,
                longitude = loc.longitude,
                address = address.trim().ifEmpty { String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude) },
                openingHours = hours.trim(),
                phone = phone.trim().ifEmpty { null },
                website = website.trim().ifEmpty { null }?.let { if (it.startsWith("http")) it else "https://$it" },
                photos = _photos.value.orEmpty(),
                eventTime = if (cat.isEvent) _eventTime.value else null,
                ownerId = base?.ownerId ?: userId,
                createdAt = base?.createdAt ?: System.currentTimeMillis()
            )
            val id = if (isEdit) {
                repo.updatePlace(place); place.id
            } else {
                repo.addPlace(place)
            }
            saved = true
            _saving.value = false
            _events.send(Event.Saved(id, isEdit))
        }
    }

    /** Kullanıcı kaydetmeden çıktıysa kopyalanan fotoğrafları temizle (çöp dosya kalmasın). */
    override fun onCleared() {
        if (!saved) newlyCopied.forEach { File(it).delete() }
    }

    companion object {
        const val MAX_PHOTOS = 5

        val Factory = viewModelFactory {
            initializer {
                val args = createSavedStateHandle()
                val lat = args.get<Float>("lat") ?: 0f
                val lng = args.get<Float>("lng") ?: 0f
                AddPlaceViewModel(
                    application = app,
                    repo = app.placeRepository,
                    userId = app.session.currentUserId,
                    placeId = args.get<Long>("placeId") ?: -1L,
                    initialLocation = if (lat != 0f || lng != 0f) LatLng(lat.toDouble(), lng.toDouble()) else null
                )
            }
        }
    }
}
