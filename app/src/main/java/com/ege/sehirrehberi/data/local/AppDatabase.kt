package com.ege.sehirrehberi.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 6, // 4: gerçek İzmir mekanları · 5: çalışma saatleri (MIGRATION_4_5) · 6: demo hesabı kalktı (MIGRATION_5_6)
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun placeDao(): PlaceDao
    abstract fun reviewDao(): ReviewDao
    abstract fun favoriteDao(): FavoriteDao

    companion object {
        /** Sütunu ekler ve hazır mekanların saatlerini doldurur; kullanıcının verileri korunur. */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE places ADD COLUMN schedule TEXT")
                SeedData.schedules().forEach { (names, schedule) ->
                    db.execSQL(
                        "UPDATE places SET schedule = ? WHERE name IN (?, ?)",
                        arrayOf<Any?>(schedule, names.first, names.second)
                    )
                }
            }
        }

        /**
         * "demo" hesabını kaldırır. Mekanları, yorumları ve favorileri kaybolmaz: hesap Elif Demir'e dönüşür.
         * Telefonda zaten "elif" adıyla kayıt olmuş biri varsa ona dokunulmaz; o zaman demo'nun mekanları
         * ayse'ye geçer, demo silinir.
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE OR IGNORE users SET username = ?, displayName = ?, passwordHash = ? WHERE username = 'demo'",
                    arrayOf<Any?>(SeedData.ELIF_USERNAME, SeedData.ELIF_NAME, SeedData.elifPasswordHash())
                )
                val demo = "(SELECT id FROM users WHERE username = 'demo')"
                db.execSQL("UPDATE places SET ownerId = (SELECT id FROM users WHERE username = 'ayse') WHERE ownerId = $demo")
                db.execSQL("DELETE FROM reviews WHERE userId = $demo")
                db.execSQL("DELETE FROM favorites WHERE userId = $demo")
                db.execSQL("DELETE FROM users WHERE username = 'demo'")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "sehir_rehberi.db")
                .addMigrations(MIGRATION_4_5, MIGRATION_5_6)
                .fallbackToDestructiveMigration() // Daha eski sürümler silinip yeniden kurulur
                .build()
    }
}
