package com.ege.sehirrehberi.ui.addplace

import android.app.Application
import android.location.Geocoder
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.app
import com.google.android.gms.maps.model.LatLng
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    enum class Field { NAME, CATEGORY, DESCRIPTION, LOCATION, EVENT_TIME, HOURS }

    sealed class Event {
        data class Saved(val placeId: Long, val wasEdit: Boolean) : Event()
        data class Error(val field: Field, @StringRes val messageRes: Int) : Event()
        /** [address] null: bu nokta için adres bulunamadı. */
        data class AddressResult(val address: String?) : Event()
        data class Message(@StringRes val messageRes: Int, val arg: Any? = null) : Event()
    }

    val isEdit = placeId > 0

    private val _location = MutableLiveData(initialLocation)
    val location: LiveData<LatLng?> = _location

    /** Pinin adresi aranıyor mu? (Adres alanının altında gösterilir) */
    private val _findingAddress = MutableLiveData(false)
    val findingAddress: LiveData<Boolean> = _findingAddress
    private var addressJob: Job? = null

    /** Adres alanına en son otomatik yazılan metin (kullanıcının elle yazdığından ayırt etmek için). */
    var lastAutoAddress: String? = null

    private val _photos = MutableLiveData<List<String>>(emptyList())
    val photos: LiveData<List<String>> = _photos

    private val _category = MutableLiveData<Category?>(null)
    val category: LiveData<Category?> = _category

    private val _eventTime = MutableLiveData<Long?>(null)
    val eventTime: LiveData<Long?> = _eventTime

    /** Çalışma saatleri seçimi; [initialHours]: düzenlenen mekanın eldeki saatleri (değişmediyse aynen korunur). */
    private val _hours = MutableLiveData(HoursForm())
    val hours: LiveData<HoursForm> = _hours
    private var initialHours: HoursForm? = null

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

    /** Düzenlemede kaldırılan ESKİ fotoğraflar: sadece kaydedilince diskten silinir (vazgeçilirse kalır). */
    private val removedExisting = mutableListOf<String>()
    private var saved = false

    init {
        if (isEdit) viewModelScope.launch {
            repo.getPlace(placeId)?.let { p ->
                _location.value = LatLng(p.latitude, p.longitude)
                _photos.value = p.photos
                _category.value = p.category
                _eventTime.value = p.eventTime
                initialHours = HoursForm.of(p).also { _hours.value = it }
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

    fun updateHours(change: HoursForm.() -> HoursForm) {
        val old = _hours.value ?: HoursForm()
        val new = old.change()
        if (new != old) _hours.value = new
    }

    /** Galeriden seçilen fotoğrafları uygulama klasörüne kopyalar (en fazla MAX_PHOTOS). */
    fun addPhotos(uris: List<Uri>) = viewModelScope.launch {
        val current = _photos.value.orEmpty().toMutableList()
        val free = MAX_PHOTOS - current.size
        if (uris.size > free) _events.send(Event.Message(R.string.err_photo_limit, MAX_PHOTOS))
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
        else if (path.startsWith("/")) removedExisting += path // internetteki hazır görseller silinmez
    }

    /**
     * Ters coğrafi kodlama (Reverse Geocoding): Koordinattan açık adres bulur.
     * Pin HER taşındığında çağrılır; önceki arama sürüyorsa iptal edilir ki eski noktanın adresi
     * yeni noktanınkinin üzerine yazılmasın. İnternet gerektirir; bulunamazsa kullanıcı elle yazar.
     */
    @Suppress("DEPRECATION") // getFromLocation(…) tüm API seviyelerinde çalışan sürüm
    private fun lookupAddress(latLng: LatLng) {
        addressJob?.cancel()
        addressJob = viewModelScope.launch {
            _findingAddress.value = true
            val address = withContext(Dispatchers.IO) {
                try {
                    if (!Geocoder.isPresent()) return@withContext null
                    Geocoder(application, Locale.getDefault())
                        .getFromLocation(latLng.latitude, latLng.longitude, 1)
                        ?.firstOrNull()
                        ?.getAddressLine(0)
                } catch (e: Exception) {
                    null
                }
            }
            _findingAddress.value = false
            _events.send(Event.AddressResult(address))
        }
    }

    fun save(name: String, description: String, address: String, phone: String, website: String) {
        if (_saving.value == true) return
        val loc = _location.value
        val cat = _category.value
        val hours = _hours.value ?: HoursForm()

        // ---- Doğrulama ----
        val error = when {
            name.isBlank() -> Event.Error(Field.NAME, R.string.err_place_name)
            cat == null -> Event.Error(Field.CATEGORY, R.string.err_place_category)
            description.trim().length < 10 -> Event.Error(Field.DESCRIPTION, R.string.err_place_description)
            loc == null -> Event.Error(Field.LOCATION, R.string.err_place_location)
            cat.isEvent && _eventTime.value == null -> Event.Error(Field.EVENT_TIME, R.string.err_place_event_time)
            cat.hasHours && hours.problem != null -> Event.Error(
                Field.HOURS,
                if (hours.problem == HoursForm.Problem.NO_DAYS) R.string.err_hours_days else R.string.err_hours_same
            )
            else -> null
        }
        if (error != null) {
            viewModelScope.launch { _events.send(error) }
            return
        }

        _saving.value = true
        viewModelScope.launch {
            val base = _editPlace.value
            // Saat seçimi değişmediyse eldeki bilgi (hazır metin ve notlar) aynen kalır
            val keepHours = base != null && cat!!.hasHours == base.category.hasHours &&
                (hours.sameAs(initialHours) || !cat.hasHours)
            val place = Place(
                id = base?.id ?: 0,
                name = name.trim(),
                category = cat!!,
                description = description.trim(),
                latitude = loc!!.latitude,
                longitude = loc.longitude,
                address = address.trim().ifEmpty { String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude) },
                openingHours = if (keepHours) base!!.openingHours else "", // Boş: metin schedule'dan üretilir
                schedule = if (keepHours) base!!.schedule else hours.schedule.takeIf { cat.hasHours },
                phone = phone.trim().ifEmpty { null },
                website = website.trim().ifEmpty { null }?.let { if (it.startsWith("http")) it else "https://$it" },
                photos = _photos.value.orEmpty(),
                eventTime = if (cat.isEvent) _eventTime.value else null,
                ownerId = base?.ownerId ?: userId,
                createdAt = base?.createdAt ?: System.currentTimeMillis()
            )
            val id = if (isEdit) {
                if (!repo.updatePlace(place, userId)) {
                    // Sahibi olmayan biri düzenlemeye çalıştı (veri katmanı reddetti)
                    _saving.value = false
                    _events.send(Event.Message(R.string.err_not_owner))
                    return@launch
                }
                place.id
            } else {
                repo.addPlace(place)
            }
            saved = true
            withContext(Dispatchers.IO) { removedExisting.forEach { File(it).delete() } }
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
