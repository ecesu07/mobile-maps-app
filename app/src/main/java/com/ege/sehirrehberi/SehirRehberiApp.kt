package com.ege.sehirrehberi

import android.app.Application
import android.content.res.Resources
import androidx.appcompat.app.AppCompatDelegate
import com.ege.sehirrehberi.data.local.AppDatabase
import com.ege.sehirrehberi.data.local.SeedData
import com.ege.sehirrehberi.data.repository.AuthRepository
import com.ege.sehirrehberi.data.repository.LocationTracker
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.data.repository.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Uygulama sınıfı: Uygulama açıldığında ilk çalışan yer.
 *
 * Basit bir "Bağımlılık Enjeksiyonu" (DI) görevi görür: Veritabanı ve repository'ler
 * burada BİR KEZ oluşturulur, tüm ViewModel'ler aynı örnekleri kullanır.
 * (Hilt/Dagger gibi ek kütüphanelere gerek kalmadan.)
 */
class SehirRehberiApp : Application() {

    /** Dil eşitlemeleri sırayla yapılsın (dil hızlıca iki kez değişirse karışmasın). */
    private val languageLock = Mutex()

    /** Uygulama ömrü boyunca yaşayan coroutine kapsamı (hazır veri ekleme için). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase private set
    lateinit var session: SessionManager private set
    lateinit var authRepository: AuthRepository private set
    lateinit var placeRepository: PlaceRepository private set
    lateinit var locationTracker: LocationTracker private set

    /**
     * "Çevredeki mekanlar" için mesafe sınırı (km). Haritadaki mesafe butonu
     * bunu değiştirir; harita bu değere göre pinleri süzer ve daire çizer. Seçenekler: RadiusOptions.
     * Değer kaydedilir; uygulama yeniden açıldığında aynı mesafe ile başlar (onCreate'te yüklenir).
     */
    lateinit var nearbyRadiusKm: MutableStateFlow<Float> private set

    /** Hazır verilerin eklenme işi. Giriş/kayıt bu iş bitene kadar bekler. */
    private lateinit var seedJob: Job

    /** Hazır veriler hazır mı? (Açılış ekranı ilk açılışta bunu bekler.) */
    val isSeedReady: Boolean get() = seedJob.isCompleted

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.create(this)
        session = SessionManager(this)
        locationTracker = LocationTracker(this)
        placeRepository = PlaceRepository(this, database, appScope)

        session.applyTheme() // Kayıtlı temayı uygula (koyu / açık)

        // Mesafe sınırı: kayıtlı değerle başla, her değişiklikte kaydet
        nearbyRadiusKm = MutableStateFlow(session.radiusKm)
        appScope.launch { nearbyRadiusKm.collect { session.radiusKm = it } }

        // Veritabanı boşsa hazır kullanıcı, mekan ve yorumları uygulamanın dilinde ekle
        val turkish = currentLanguage() == "tr"
        seedJob = appScope.launch { SeedData.seedIfEmpty(database, turkish) }

        // İlk açılışta hazır bir hesapla hemen giriş yapılırsa hazır kullanıcılar henüz yazılmamış olabilir:
        // giriş işlemi önce bu işin bitmesini bekler.
        authRepository = AuthRepository(database.userDao(), session, awaitSeed = { seedJob.join() })
    }

    /**
     * Hazır mekan/yorum metinlerini ekrandaki dile eşitler. MainActivity her oluşturulduğunda
     * (ör. Ayarlar'dan dil değişince) çağrılır; zaten doğru dildeyse veritabanına hiç dokunulmaz.
     * Room Flow'ları sayesinde ekranlar çeviriyi kendiliğinden gösterir.
     */
    fun syncSeedLanguage(turkish: Boolean) {
        appScope.launch {
            seedJob.join()
            languageLock.withLock {
                val language = if (turkish) "tr" else "en"
                if (session.seedLanguage == language) return@withLock
                SeedData.localize(database, turkish)
                session.seedLanguage = language
            }
        }
    }

    /** Uygulama dili: Ayarlar'dan seçildiyse o, seçilmediyse telefonun dili. */
    private fun currentLanguage(): String {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val locale = if (!appLocales.isEmpty) appLocales[0] else null
        return (locale ?: Resources.getSystem().configuration.locales[0]).language
    }
}
