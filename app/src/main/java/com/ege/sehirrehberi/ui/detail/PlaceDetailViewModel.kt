package com.ege.sehirrehberi.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.data.model.ReviewWithUser
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.app
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Mekan detay ekranının ViewModel'i.
 * placeId, Navigation argümanından SavedStateHandle ile otomatik gelir.
 */
class PlaceDetailViewModel(
    private val repo: PlaceRepository,
    val userId: Long,
    val placeId: Long
) : ViewModel() {

    /** Tek seferlik olaylar (Snackbar mesajı, ekranı kapatma). Döndürmede tekrar gösterilmez. */
    sealed class Event {
        data class Message(val text: String) : Event()
        data object Deleted : Event()
    }

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Mekan + ortalama puan + favori durumu (yorum eklenince otomatik güncellenir). */
    val place: LiveData<PlaceWithStats?> = repo.observePlace(placeId, userId).asLiveData()

    val reviews: LiveData<List<ReviewWithUser>> = repo.observeReviews(placeId).asLiveData()

    /** Giriş yapan kullanıcının bu mekana yaptığı yorum (varsa "Yorumunu Düzenle" gösterilir). */
    val myReview: LiveData<ReviewWithUser?> = reviews.map { list -> list.firstOrNull { it.review.userId == userId } }

    /** 5'ten 1'e her yıldız için yorum sayısı (puan dağılımı çubukları için). */
    val ratingDistribution: LiveData<IntArray> = reviews.map { list ->
        IntArray(5) { i -> list.count { it.review.rating == 5 - i } }
    }

    fun toggleFavorite() = viewModelScope.launch {
        val nowFavorite = repo.toggleFavorite(userId, placeId)
        _events.send(Event.Message(if (nowFavorite) "Saved to favorites" else "Removed from favorites"))
    }

    fun saveReview(rating: Int, comment: String) = viewModelScope.launch {
        repo.saveReview(placeId, userId, rating, comment)
        _events.send(Event.Message("Review posted"))
    }

    fun deleteReview() = viewModelScope.launch {
        repo.deleteReview(placeId, userId)
        _events.send(Event.Message("Review deleted"))
    }

    fun deletePlace() = viewModelScope.launch {
        val p = place.value?.place ?: return@launch
        repo.deletePlace(p)
        _events.send(Event.Deleted)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val placeId = createSavedStateHandle().get<Long>("placeId") ?: -1L
                PlaceDetailViewModel(app.placeRepository, app.session.currentUserId, placeId)
            }
        }
    }
}
