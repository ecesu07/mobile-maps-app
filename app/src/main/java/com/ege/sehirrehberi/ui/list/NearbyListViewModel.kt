package com.ege.sehirrehberi.ui.list

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.asLiveData
import androidx.lifecycle.map
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.repository.LocationTracker
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.app
import com.ege.sehirrehberi.util.distanceTo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/**
 * "Yakınımdakiler" listesi: Mekanları kullanıcıya olan mesafeye göre
 * filtreler (Slider ile yarıçap) ve sıralar (mesafe / puan / ad).
 */
class NearbyListViewModel(repo: PlaceRepository, tracker: LocationTracker, userId: Long) : ViewModel() {

    enum class Sort { DISTANCE, RATING, NAME }

    val radiusKm = MutableStateFlow(MAX_RADIUS_KM)
    val sort = MutableStateFlow(Sort.DISTANCE)

    /** Konum bilinmiyor mu? (Ekranda bilgi mesajı göstermek için) */
    val hasLocation: LiveData<Boolean> = tracker.location.map { it != null }

    val items: LiveData<List<PlaceItem>> = combine(
        repo.observeAll(userId),
        tracker.location.asFlow(), // LiveData -> Flow (başlangıç değeri null olduğu için hemen yayar)
        radiusKm,
        sort
    ) { places, loc, radius, sort ->
        places
            .map { PlaceItem(it, loc?.distanceTo(it.place)) }
            // Yarıçap filtresi (en üst değer "tümü" demek; konum yoksa filtre uygulanmaz)
            .filter { radius >= MAX_RADIUS_KM || it.distanceMeters == null || it.distanceMeters <= radius * 1000 }
            .let { list ->
                when (sort) {
                    Sort.DISTANCE -> list.sortedBy { it.distanceMeters ?: Float.MAX_VALUE }
                    Sort.RATING -> list.sortedWith(
                        compareByDescending<PlaceItem> { it.data.avgRating }.thenByDescending { it.data.reviewCount }
                    )
                    Sort.NAME -> list.sortedBy { it.data.place.name.lowercase() }
                }
            }
    }.asLiveData()

    companion object {
        const val MAX_RADIUS_KM = 50f

        val Factory = viewModelFactory {
            initializer { NearbyListViewModel(app.placeRepository, app.locationTracker, app.session.currentUserId) }
        }
    }
}
