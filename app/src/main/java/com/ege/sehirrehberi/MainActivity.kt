package com.ege.sehirrehberi

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.ege.sehirrehberi.databinding.ActivityMainBinding
import com.ege.sehirrehberi.util.visibleIf

/**
 * Tek Activity: Navigation Component ile Fragment'lar arasında geçiş yapılır.
 * Alt menü (BottomNavigationView) sadece ana sekmelerde (Keşfet, Liste, Profil) görünür.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private val app get() = application as SehirRehberiApp

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // Android 12+ açılış ekranı (logo animasyonu)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        navController = navHost.navController

        // Başlangıç ekranı: Daha önce giriş yapılmışsa doğrudan haritaya, değilse giriş ekranına.
        // setGraph her onCreate'te çağrılır; döndürmeden sonra NavController kayıtlı geçmişi geri yükler.
        resetNavigation()

        binding.bottomNav.setupWithNavController(navController)

        val mainTabs = setOf(R.id.exploreMapFragment, R.id.nearbyListFragment, R.id.savedPlacesFragment)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.navContainer.visibleIf(destination.id in mainTabs)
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
}
