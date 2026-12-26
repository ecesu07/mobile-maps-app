package com.ege.sehirrehberi.ui.saved

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.asLiveData
import androidx.lifecycle.switchMap
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.model.User
import com.ege.sehirrehberi.data.repository.AuthRepository
import com.ege.sehirrehberi.data.repository.LocationTracker
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.data.repository.SessionManager
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.app
import com.ege.sehirrehberi.util.distanceTo
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Kaydedilenler ve Profil ekranı.
 * Veriler Room veritabanından geldiği için İNTERNET OLMADAN da görüntülenir.
 */
class SavedPlacesViewModel(
    private val repo: PlaceRepository,
    private val auth: AuthRepository,
    private val session: SessionManager,
    tracker: LocationTracker,
    userId: Long
) : ViewModel() {

    enum class Tab { FAVORITES, MINE }

    private val _tab = MutableLiveData(Tab.FAVORITES)
    val tab: LiveData<Tab> = _tab

    val user: LiveData<User?> = repo.observeUser(userId).asLiveData()
    val reviewCount: LiveData<Int> = repo.observeReviewCount(userId).asLiveData()

    private val locationFlow = tracker.location.asFlow()

    val favorites: LiveData<List<PlaceItem>> =
        combine(repo.observeFavorites(userId), locationFlow) { list, loc ->
            list.map { PlaceItem(it, loc?.distanceTo(it.place)) }
        }.asLiveData()

    val mine: LiveData<List<PlaceItem>> =
        combine(repo.observeOwned(userId), locationFlow) { list, loc ->
            list.map { PlaceItem(it, loc?.distanceTo(it.place)) }
        }.asLiveData()

    /** Seçili sekmeye göre gösterilecek liste. */
    val visibleList: LiveData<List<PlaceItem>> = _tab.switchMap { if (it == Tab.FAVORITES) favorites else mine }

    fun selectTab(t: Tab) { if (_tab.value != t) _tab.value = t }

    fun removeFavorite(placeId: Long) = viewModelScope.launch {
        repo.toggleFavorite(session.currentUserId, placeId)
    }

    fun deletePlace(place: Place) = viewModelScope.launch { repo.deletePlace(place) }

    fun logout() = auth.logout()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                SavedPlacesViewModel(app.placeRepository, app.authRepository, app.session, app.locationTracker, app.session.currentUserId)
            }
        }
    }
}
