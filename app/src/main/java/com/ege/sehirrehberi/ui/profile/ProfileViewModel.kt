package com.ege.sehirrehberi.ui.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.model.User
import com.ege.sehirrehberi.data.repository.AuthRepository
import com.ege.sehirrehberi.data.repository.LocationTracker
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.app
import com.ege.sehirrehberi.util.distanceTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/** Profil ekranı: kullanıcı bilgileri, istatistikler ve kullanıcının eklediği mekanlar. */
class ProfileViewModel(
    private val repo: PlaceRepository,
    private val auth: AuthRepository,
    tracker: LocationTracker,
    private val userId: Long
) : ViewModel() {

    val user: LiveData<User?> = repo.observeUser(userId).asLiveData()
    val favoriteCount: LiveData<Int> = repo.observeFavoriteCount(userId).asLiveData()
    val reviewCount: LiveData<Int> = repo.observeReviewCount(userId).asLiveData()

    /** Kullanıcının eklediği mekanlar, bulunduğu yere uzaklıklarıyla. */
    val mine: LiveData<List<PlaceItem>> =
        combine(repo.observeOwned(userId), tracker.location.asFlow()) { list, loc ->
            list.map { PlaceItem(it, loc?.distanceTo(it.place)) }
        }.flowOn(Dispatchers.Default).asLiveData()

    /** Bu listede zaten sadece kendi mekanları var; veri katmanı yine de sahipliği doğrular. */
    fun deletePlace(place: Place) = viewModelScope.launch { repo.deletePlace(place, userId) }

    fun logout() = auth.logout()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ProfileViewModel(app.placeRepository, app.authRepository, app.locationTracker, app.session.currentUserId)
            }
        }
    }
}
