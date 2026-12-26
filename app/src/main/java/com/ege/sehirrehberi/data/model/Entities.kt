package com.ege.sehirrehberi.data.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * ROOM VERİTABANI TABLOLARI (Entity)
 * -----------------------------------
 * Gereksinim 4 "basit bir back-end veya ArrayList" diyor. ArrayList uygulama kapanınca silinir;
 * Room ise SQLite üzerinde kalıcı saklar. Böylece:
 *   - Eklenen mekanlar/yorumlar uygulama kapansa da kaybolmaz
 *   - Favoriler internet olmadan (ÇEVRİMDIŞI) görüntülenebilir
 */

/** Kullanıcı tablosu. Şifre düz metin değil, SHA-256 özeti (hash) olarak saklanır. */
@Entity(tableName = "users", indices = [Index(value = ["username"], unique = true)])
data class User(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val passwordHash: String,
    val displayName: String,
    val createdAt: Long = System.currentTimeMillis()
)

/** Mekan veya etkinlik tablosu. */
@Entity(
    tableName = "places",
    foreignKeys = [ForeignKey(
        entity = User::class,
        parentColumns = ["id"],
        childColumns = ["ownerId"],
        onDelete = ForeignKey.SET_NULL
    )],
    indices = [Index("ownerId")]
)
data class Place(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: Category,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val openingHours: String,
    /** Programın okuduğu çalışma saatleri ("1-12|1-5|09:00-16:00"); bilinmiyorsa null. Bkz. OpeningHours. */
    val schedule: String? = null,
    val phone: String? = null,
    val website: String? = null,
    /** Fotoğraf adresleri: "https://..." (hazır veri, bkz. SeedPhotos) veya cihaz içi dosya yolu. */
    val photos: List<String> = emptyList(),
    /** Etkinlikler için başlangıç zamanı (milisaniye). Mekanlarda null. */
    val eventTime: Long? = null,
    /** Mekanı ekleyen kullanıcı (hazır verilerde de bir kullanıcıya atanır). */
    val ownerId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Yorum + puan tablosu.
 * (placeId, userId) benzersiz: Bir kullanıcı bir mekana tek yorum yapar, tekrar yazarsa güncellenir.
 */
@Entity(
    tableName = "reviews",
    foreignKeys = [
        ForeignKey(entity = Place::class, parentColumns = ["id"], childColumns = ["placeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = User::class, parentColumns = ["id"], childColumns = ["userId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index(value = ["placeId", "userId"], unique = true), Index("userId")]
)
data class Review(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val placeId: Long,
    val userId: Long,
    val rating: Int,          // 1-5 yıldız
    val comment: String,
    val createdAt: Long = System.currentTimeMillis()
)

/** Favoriler: kullanıcı ile mekan arasındaki çoka-çok ilişki tablosu. */
@Entity(
    tableName = "favorites",
    primaryKeys = ["userId", "placeId"],
    foreignKeys = [
        ForeignKey(entity = Place::class, parentColumns = ["id"], childColumns = ["placeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = User::class, parentColumns = ["id"], childColumns = ["userId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("placeId")]
)
data class Favorite(
    val userId: Long,
    val placeId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

/*
 * SORGU SONUÇ SINIFLARI (tablo değil)
 * SQL ile hesaplanan ek alanları (ortalama puan vb.) taşır.
 */

/** Mekan + ortalama puan + yorum sayısı + (giriş yapan kullanıcı için) favori mi? + ekleyenin adı */
data class PlaceWithStats(
    @Embedded val place: Place,
    @ColumnInfo(name = "avgRating") val avgRating: Double,
    @ColumnInfo(name = "reviewCount") val reviewCount: Int,
    @ColumnInfo(name = "isFavorite") val isFavorite: Boolean,
    /** Mekanı ekleyen kullanıcının görünen adı (kullanıcı silindiyse null). */
    @ColumnInfo(name = "ownerName") val ownerName: String?
)

/** Yorum + yorumu yazan kullanıcının görünen adı (JOIN sonucu). */
data class ReviewWithUser(
    @Embedded val review: Review,
    @ColumnInfo(name = "userName") val userName: String
)
