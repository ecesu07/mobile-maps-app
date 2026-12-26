package com.ege.sehirrehberi.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ege.sehirrehberi.data.model.Favorite
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.data.model.Review
import com.ege.sehirrehberi.data.model.ReviewWithUser
import com.ege.sehirrehberi.data.model.User
import kotlinx.coroutines.flow.Flow

/*
 * DAO (Data Access Object): Veritabanı sorgularının tanımlandığı arayüzler.
 * - "suspend" fonksiyonlar coroutine içinde arka planda çalışır (UI donmaz).
 * - "Flow" dönen sorgular tablo değiştikçe OTOMATİK olarak yeni veri yayar;
 *   böylece yorum eklenince ortalama puan ekranda kendiliğinden güncellenir.
 */

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: User): Long

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun findByUsername(username: String): User?

    @Query("SELECT * FROM users WHERE id = :id")
    fun observeById(id: Long): Flow<User?>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun count(): Int
}

/** Ortalama puan, yorum sayısı, favori bilgisi ve mekanı ekleyenin adını hesaplayan ortak SQL parçası. */
private const val PLACE_WITH_STATS = """
    SELECT p.*,
           IFNULL((SELECT AVG(r.rating) FROM reviews r WHERE r.placeId = p.id), 0) AS avgRating,
           (SELECT COUNT(*) FROM reviews r WHERE r.placeId = p.id) AS reviewCount,
           EXISTS(SELECT 1 FROM favorites f WHERE f.placeId = p.id AND f.userId = :userId) AS isFavorite,
           (SELECT u.displayName FROM users u WHERE u.id = p.ownerId) AS ownerName
    FROM places p
"""

@Dao
interface PlaceDao {
    @Insert
    suspend fun insert(place: Place): Long

    @Insert
    suspend fun insertAll(places: List<Place>): List<Long>

    @Update
    suspend fun update(place: Place)

    @Delete
    suspend fun delete(place: Place)

    @Query("SELECT * FROM places WHERE id = :id")
    suspend fun getById(id: Long): Place?

    /** Tüm mekanlar (harita ve liste ekranı). */
    @Query("$PLACE_WITH_STATS ORDER BY p.name COLLATE NOCASE")
    fun observeAll(userId: Long): Flow<List<PlaceWithStats>>

    /** Tek mekan detayı. */
    @Query("$PLACE_WITH_STATS WHERE p.id = :placeId")
    fun observeById(placeId: Long, userId: Long): Flow<PlaceWithStats?>

    /** Kullanıcının favorileri (çevrimdışı görüntüleme). */
    @Query("$PLACE_WITH_STATS WHERE p.id IN (SELECT placeId FROM favorites WHERE userId = :userId) ORDER BY p.name COLLATE NOCASE")
    fun observeFavorites(userId: Long): Flow<List<PlaceWithStats>>

    /*
     * Dil değişince hazır mekan metinlerini çevirir (bkz. SeedData.localize).
     * Sadece metin hâlâ hazır verinin diğer dildeki hâliyse değişir; kullanıcı düzenlediyse dokunulmaz.
     */
    @Query("UPDATE places SET name = :to WHERE name = :from")
    suspend fun translateName(from: String, to: String)

    @Query("UPDATE places SET description = :to WHERE description = :from")
    suspend fun translateDescription(from: String, to: String)

    @Query("UPDATE places SET openingHours = :to WHERE openingHours = :from")
    suspend fun translateHours(from: String, to: String)

    /** Kullanıcının kendi eklediği mekanlar. */
    @Query("$PLACE_WITH_STATS WHERE p.ownerId = :userId ORDER BY p.createdAt DESC")
    fun observeOwned(userId: Long): Flow<List<PlaceWithStats>>
}

@Dao
interface ReviewDao {
    /** Aynı kullanıcı aynı mekana tekrar yorum yazarsa eski yorum değiştirilir (REPLACE). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(review: Review): Long

    @Insert
    suspend fun insertAll(reviews: List<Review>)

    @Query(
        """SELECT r.*, u.displayName AS userName FROM reviews r
           INNER JOIN users u ON u.id = r.userId
           WHERE r.placeId = :placeId ORDER BY r.createdAt DESC"""
    )
    fun observeForPlace(placeId: Long): Flow<List<ReviewWithUser>>

    @Query("SELECT * FROM reviews WHERE placeId = :placeId AND userId = :userId LIMIT 1")
    suspend fun findUserReview(placeId: Long, userId: Long): Review?

    @Query("DELETE FROM reviews WHERE placeId = :placeId AND userId = :userId")
    suspend fun deleteUserReview(placeId: Long, userId: Long)

    /** Dil değişince hazır yorum metinlerini çevirir (bkz. SeedData.localize). */
    @Query("UPDATE reviews SET comment = :to WHERE comment = :from")
    suspend fun translateComment(from: String, to: String)

    @Query("SELECT COUNT(*) FROM reviews WHERE userId = :userId")
    fun observeCountByUser(userId: Long): Flow<Int>
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(favorite: Favorite)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(favorites: List<Favorite>)

    @Query("DELETE FROM favorites WHERE userId = :userId AND placeId = :placeId")
    suspend fun delete(userId: Long, placeId: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE userId = :userId AND placeId = :placeId)")
    suspend fun isFavorite(userId: Long, placeId: Long): Boolean

    @Query("SELECT COUNT(*) FROM favorites WHERE userId = :userId")
    fun observeCount(userId: Long): Flow<Int>
}
