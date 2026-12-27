package com.ege.sehirrehberi

import android.os.Bundle
import android.os.SystemClock
import android.view.animation.AccelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.ege.sehirrehberi.databinding.ActivityMainBinding
import com.ege.sehirrehberi.ui.explore.RetainedMap
import com.ege.sehirrehberi.util.AvatarDrawable
import com.ege.sehirrehberi.util.visibleIf
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Tek Activity: Navigation Component ile Fragment'lar arasında geçiş yapılır.
 * Alt menü (BottomNavigationView) sadece ana sekmelerde (Keşfet, Mekanlar, Kaydedilenler, Profil) görünür.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private val app get() = application as SehirRehberiApp

    /** Keşfet haritası; sekme değişince kapanmasın diye burada durur. */
    val exploreMap = RetainedMap(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        setupSplashScreen()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        navController = navHost.navController

        // Başlangıç ekranı: Daha önce giriş yapılmışsa doğrudan haritaya, değilse giriş ekranına.
        // setGraph her onCreate'te çağrılır; döndürmeden sonra NavController kayıtlı geçmişi geri yükler.
        resetNavigation()

        // Hazır mekan/yorum metinlerini ekrandaki dile eşitle (Ayarlar'dan dil değişmiş olabilir)
        app.syncSeedLanguage(resources.configuration.locales[0].language == "tr")

        binding.bottomNav.setupWithNavController(navController)

        val mainTabs = setOf(
            R.id.exploreMapFragment, R.id.nearbyListFragment, R.id.savedPlacesFragment, R.id.profileFragment
        )
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.navContainer.visibleIf(destination.id in mainTabs)
            // Pil: hassas GPS yalnızca harita görünürken
            app.locationTracker.setPrecise(destination.id == R.id.exploreMapFragment || destination.id == R.id.addPlaceFragment)
        }
        binding.btnNavAdd.setOnClickListener {
            // Hızlı çift dokunuşta ekran iki kez açılmasın
            if (navController.currentDestination?.id in mainTabs) navController.navigate(R.id.action_global_add)
        }
    }

    /**
     * AÇILIŞ EKRANI (SplashScreen API)
     *  - Pin animasyonu görülebilsin diye giriş yapılmamışken en az [MIN_SPLASH_MS] ekranda
     *    kalır; giriş yapılmışsa bekletilmez, uygulama hazır olur olmaz açılır. İlk açılışta hazır veriler
     *    veritabanına yazılana kadar da bekler (giriş ekranı hazır verilerle açılsın).
     *  - Kapanırken pin büyüyerek kaybolur, açılış ekranı yumuşakça şeffaflaşır.
     */
    private fun setupSplashScreen() {
        val splash = installSplashScreen()
        val start = SystemClock.uptimeMillis()
        val minimum = if (app.session.isLoggedIn) 0L else MIN_SPLASH_MS
        splash.setKeepOnScreenCondition {
            !app.isSeedReady || SystemClock.uptimeMillis() - start < minimum
        }
        splash.setOnExitAnimationListener { provider ->
            val ease = AccelerateInterpolator()
            // Sistem açılış ekranını simgesiz gösterebilir (ör. uygulama simgesinden açılmadığında);
            // o zaman iconView NullPointerException atar, yalnızca zemin şeffaflaşır
            runCatching { provider.iconView }.getOrNull()?.animate()
                ?.scaleX(1.6f)?.scaleY(1.6f)?.alpha(0f)
                ?.setDuration(EXIT_MS)?.setInterpolator(ease)?.start()
            provider.view.animate()
                .alpha(0f)
                .setDuration(EXIT_MS).setInterpolator(ease)
                .withEndAction { provider.remove() }
                .start()
        }
    }

    /**
     * Navigasyon grafiğini oturum durumuna uygun başlangıç ekranıyla kurar.
     * Giriş yapınca ve çıkış yapınca çağrılır: Geri yığını (back stack) temizlenir,
     * böylece kullanıcı geri tuşuyla giriş ekranına veya çıkıştan sonra haritaya dönemez.
     */
    fun resetNavigation() {
        val graph = navController.navInflater.inflate(R.navigation.nav_graph)
        graph.setStartDestination(if (app.session.isLoggedIn) R.id.exploreMapFragment else R.id.authFragment)
        navController.setGraph(graph, null)
        showAvatarInNav()
    }

    private var avatarJob: Job? = null

    /** Alt menüdeki profil simgesine giriş yapan kullanıcının baş harfini koyar. */
    private fun showAvatarInNav() {
        avatarJob?.cancel()
        if (!app.session.isLoggedIn) return
        avatarJob = lifecycleScope.launch {
            app.placeRepository.observeUser(app.session.currentUserId).collect { user ->
                val letter = user?.displayName?.firstOrNull()?.uppercase() ?: return@collect
                binding.bottomNav.menu.findItem(R.id.profileFragment).icon = AvatarDrawable(this@MainActivity, letter)
            }
        }
    }

    // Uygulama görünürken GPS dinlenir, arka plana geçince pil tasarrufu için durdurulur.
    override fun onStart() {
        super.onStart()
        app.locationTracker.start()
    }

    override fun onStop() {
        super.onStop()
        app.locationTracker.stop()
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        exploreMap.onLowMemory()
    }

    private companion object {
        /** Açılış ekranının en kısa görünme süresi (pin animasyonu ~700 ms). */
        const val MIN_SPLASH_MS = 750L
        const val EXIT_MS = 320L
    }
}
