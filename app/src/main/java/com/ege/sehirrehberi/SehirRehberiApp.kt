package com.ege.sehirrehberi

import android.app.Application
import com.ege.sehirrehberi.data.local.AppDatabase
import com.ege.sehirrehberi.data.local.SeedData
import com.ege.sehirrehberi.data.repository.AuthRepository
import com.ege.sehirrehberi.data.repository.LocationTracker
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.data.repository.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Uygulama sınıfı: Uygulama açıldığında ilk çalışan yer.
 *
 * Basit bir "Bağımlılık Enjeksiyonu" (DI) görevi görür: Veritabanı ve repository'ler
 * burada BİR KEZ oluşturulur, tüm ViewModel'ler aynı örnekleri kullanır.
 * (Hilt/Dagger gibi ek kütüphanelere gerek kalmadan.)
 */
class SehirRehberiApp : Application() {

    /** Uygulama ömrü boyunca yaşayan coroutine kapsamı (hazır veri ekleme için). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase private set
    lateinit var session: SessionManager private set
    lateinit var authRepository: AuthRepository private set
    lateinit var placeRepository: PlaceRepository private set
    lateinit var locationTracker: LocationTracker private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.create(this)
        session = SessionManager(this)
        authRepository = AuthRepository(database.userDao(), session)
        placeRepository = PlaceRepository(this, database)
        locationTracker = LocationTracker(this)

        session.applyTheme() // Marvie koyu temasını uygula

        // Veritabanı boşsa hazır kullanıcı, mekan ve yorumları ekle
        appScope.launch { SeedData.seedIfEmpty(database) }
    }
}
