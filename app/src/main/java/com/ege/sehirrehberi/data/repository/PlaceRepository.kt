package com.ege.sehirrehberi.data.repository

import android.content.Context
import android.net.Uri
import com.ege.sehirrehberi.data.local.AppDatabase
import com.ege.sehirrehberi.data.model.Favorite
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.model.Review
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Mekan, yorum ve favori işlemlerinin tek giriş noktası.
 * Tüm ViewModel'ler veriye bu sınıf üzerinden ulaşır.
 */
class PlaceRepository(
    private val context: Context,
    private val db: AppDatabase
) {
    private val placeDao = db.placeDao()
    private val reviewDao = db.reviewDao()
    private val favoriteDao = db.favoriteDao()

    // ---------- Okuma (Flow: veri değiştikçe otomatik güncellenir) ----------
    fun observeAll(userId: Long) = placeDao.observeAll(userId)
    fun observePlace(placeId: Long, userId: Long) = placeDao.observeById(placeId, userId)
    fun observeFavorites(userId: Long) = placeDao.observeFavorites(userId)
    fun observeOwned(userId: Long) = placeDao.observeOwned(userId)
    fun observeReviews(placeId: Long) = reviewDao.observeForPlace(placeId)
    fun observeReviewCount(userId: Long) = reviewDao.observeCountByUser(userId)
    fun observeUser(userId: Long) = db.userDao().observeById(userId)

    suspend fun getPlace(id: Long) = placeDao.getById(id)
    suspend fun getUserReview(placeId: Long, userId: Long) = reviewDao.findUserReview(placeId, userId)

    // ---------- Yazma ----------
    suspend fun addPlace(place: Place): Long = placeDao.insert(place)
    suspend fun updatePlace(place: Place) = placeDao.update(place)

    /** Mekanı siler; kullanıcının yüklediği fotoğraf dosyalarını da temizler. */
    suspend fun deletePlace(place: Place) {
        placeDao.delete(place)
        withContext(Dispatchers.IO) {
            place.photos.filter { it.startsWith("/") }.forEach { File(it).delete() }
        }
    }

    suspend fun saveReview(placeId: Long, userId: Long, rating: Int, comment: String) {
        reviewDao.upsert(Review(placeId = placeId, userId = userId, rating = rating, comment = comment.trim()))
    }

    suspend fun deleteReview(placeId: Long, userId: Long) = reviewDao.deleteUserReview(placeId, userId)

    /** Favoriye ekle / çıkar. Yeni durumu döndürür. */
    suspend fun toggleFavorite(userId: Long, placeId: Long): Boolean {
        return if (favoriteDao.isFavorite(userId, placeId)) {
            favoriteDao.delete(userId, placeId)
            false
        } else {
            favoriteDao.insert(Favorite(userId, placeId))
            true
        }
    }

    /**
     * Galeriden seçilen fotoğrafı uygulamanın kendi klasörüne kopyalar.
     * Neden? Galeri URI'leri geçici izinle gelir; uygulama yeniden açıldığında
     * erişim kaybolabilir. Kopyalayınca fotoğraf ÇEVRİMDIŞI da her zaman görünür.
     */
    suspend fun copyPhotoToInternal(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "photos").apply { mkdirs() }
            val target = File(dir, "${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            target.absolutePath
        } catch (e: Exception) {
            null
        }
    }
}
