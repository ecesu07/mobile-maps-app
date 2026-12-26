package com.ege.sehirrehberi.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ege.sehirrehberi.data.model.Favorite
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.model.Review
import com.ege.sehirrehberi.data.model.User

/**
 * Uygulamanın Room veritabanı. 4 tablodan oluşur.
 * Singleton (tek örnek) olarak SehirRehberiApp içinde oluşturulur.
 */
@Database(
    entities = [User::class, Place::class, Review::class, Favorite::class],
    version = 2, // 2: İngilizce hazır veri (eski veritabanı silinip yeniden oluşturulur)
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun placeDao(): PlaceDao
    abstract fun reviewDao(): ReviewDao
    abstract fun favoriteDao(): FavoriteDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "sehir_rehberi.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
