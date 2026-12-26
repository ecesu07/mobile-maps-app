package com.ege.sehirrehberi.ui.saved

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.repository.LocationTracker
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.app
import com.ege.sehirrehberi.util.distanceTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * Kaydedilenler ekranı.
 * Veriler Room veritabanından geldiği için İNTERNET OLMADAN da görüntülenir.
 */
class SavedPlacesViewModel(
    private val repo: PlaceRepository,
    tracker: LocationTracker,
    private val userId: Long
) : ViewModel() {

    val favorites: LiveData<List<PlaceItem>> =
        combine(repo.observeFavorites(userId), tracker.location.asFlow()) { list, loc ->
            list.map { PlaceItem(it, loc?.distanceTo(it.place)) }
        }.flowOn(Dispatchers.Default).asLiveData()

    fun setFavorite(placeId: Long, favorite: Boolean) = viewModelScope.launch { repo.setFavorite(userId, placeId, favorite) }

    companion object {
        val Factory = viewModelFactory {
            initializer { SavedPlacesViewModel(app.placeRepository, app.locationTracker, app.session.currentUserId) }
        }
    }
}
