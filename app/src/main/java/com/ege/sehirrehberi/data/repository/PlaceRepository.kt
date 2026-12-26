package com.ege.sehirrehberi.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.ege.sehirrehberi.data.local.AppDatabase
import com.ege.sehirrehberi.data.model.Favorite
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.data.model.Review
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext

/**
 * Mekan, yorum ve favori işlemlerinin tek giriş noktası.
 * Tüm ViewModel'ler veriye bu sınıf üzerinden ulaşır.
 */
class PlaceRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val scope: CoroutineScope
) {
    private val placeDao = db.placeDao()
    private val reviewDao = db.reviewDao()
    private val favoriteDao = db.favoriteDao()

    // ---------- Okuma (Flow: veri değiştikçe otomatik güncellenir) ----------
    private var shared: Pair<Long, Flow<List<PlaceWithStats>>>? = null

    /**
     * Tüm mekanlar. Harita ve liste aynı sorguyu PAYLAŞIR: sekme değiştirince veritabanı yeniden okunmaz,
     * liste beklemeden gelir. Hiçbir ekran dinlemiyorsa 5 sn sonra durur.
     */
    fun observeAll(userId: Long): Flow<List<PlaceWithStats>> =
        shared?.takeIf { it.first == userId }?.second
            ?: placeDao.observeAll(userId).distinctUntilChanged()
                .shareIn(scope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), replay = 1)
                .also { shared = userId to it }

    fun observePlace(placeId: Long, userId: Long) = placeDao.observeById(placeId, userId)
    fun observeFavorites(userId: Long) = placeDao.observeFavorites(userId)
    fun observeOwned(userId: Long) = placeDao.observeOwned(userId)
    fun observeReviews(placeId: Long) = reviewDao.observeForPlace(placeId)
    fun observeFavoriteCount(userId: Long) = favoriteDao.observeCount(userId)
    fun observeReviewCount(userId: Long) = reviewDao.observeCountByUser(userId)
    fun observeUser(userId: Long) = db.userDao().observeById(userId)

    suspend fun getPlace(id: Long) = placeDao.getById(id)
    suspend fun getUserReview(placeId: Long, userId: Long) = reviewDao.findUserReview(placeId, userId)

    // ---------- Yazma ----------
    suspend fun addPlace(place: Place): Long = placeDao.insert(place)

    /*
     * SAHİPLİK KURALI (veri katmanında):
     * Bir mekanı sadece onu ekleyen kullanıcı düzenleyebilir veya silebilir. Arayüz zaten başkasının
     * mekanında Düzenle/Sil butonlarını göstermez; buradaki kontrol, butonlar bir şekilde atlansa bile
     * kuralın çiğnenmemesini sağlar. Sahiplik ekrandan gelen nesneye değil, VERİTABANINDAKİ kayda bakılarak
     * doğrulanır.
     */

    /** Kayıtlı mekanın sahibi [userId] mi? (Mekan bulunamazsa false) */
    private suspend fun isOwner(placeId: Long, userId: Long): Boolean =
        placeDao.getById(placeId)?.ownerId == userId

    /** Mekanı günceller. Sahibi değilse hiçbir şey yapmaz ve false döner. */
    suspend fun updatePlace(place: Place, userId: Long): Boolean {
        if (!isOwner(place.id, userId)) return false
        placeDao.update(place.copy(ownerId = userId)) // Sahip değiştirilemez
        return true
    }

    /**
     * Mekanı siler; kullanıcının yüklediği fotoğraf dosyalarını da temizler.
     * Sahibi değilse hiçbir şey yapmaz ve false döner.
     */
    suspend fun deletePlace(place: Place, userId: Long): Boolean {
        if (!isOwner(place.id, userId)) return false
        placeDao.delete(place)
        withContext(Dispatchers.IO) {
            place.photos.filter { it.startsWith("/") }.forEach { File(it).delete() }
        }
        return true
    }

    suspend fun saveReview(placeId: Long, userId: Long, rating: Int, comment: String) {
        reviewDao.upsert(Review(placeId = placeId, userId = userId, rating = rating, comment = comment.trim()))
    }

    suspend fun deleteReview(placeId: Long, userId: Long) = reviewDao.deleteUserReview(placeId, userId)

    /** Favori durumunu doğrudan belirler (hızlı çift dokunuşta yanlışlıkla geri eklenmez). */
    suspend fun setFavorite(userId: Long, placeId: Long, favorite: Boolean) {
        if (favorite) favoriteDao.insert(Favorite(userId, placeId)) else favoriteDao.delete(userId, placeId)
    }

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
     *
     * Telefon fotoğrafları 5–10 MB olabilir: uzun kenarı [MAX_PHOTO_PX]'e küçültülür (birkaç yüz KB).
     * Böylece hem hızlı açılır hem az yer kaplar. Küçültülemezse olduğu gibi kopyalanır.
     */
    suspend fun copyPhotoToInternal(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "photos").apply { mkdirs() }
            val target = File(dir, "${UUID.randomUUID()}.jpg")
            if (!saveResized(uri, target)) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext null
            }
            target.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    /** Glide, fotoğrafı belleğe tam boy almadan küçülterek açar ve kameranın yön bilgisini uygular. */
    private fun saveResized(uri: Uri, target: File): Boolean {
        val request = Glide.with(context).asBitmap().load(uri)
            .diskCacheStrategy(DiskCacheStrategy.NONE).skipMemoryCache(true).disallowHardwareConfig()
            .centerInside().submit(MAX_PHOTO_PX, MAX_PHOTO_PX)
        return try {
            val bitmap = request.get()
            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        } catch (e: Exception) {
            false
        } finally {
            Glide.with(context).clear(request)
        }
    }

    private companion object {
        const val MAX_PHOTO_PX = 1600
    }
}
