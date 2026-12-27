package com.ege.sehirrehberi.data.repository

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import com.ege.sehirrehberi.ui.common.RadiusOptions

/**
 * Oturum ve küçük ayarları SharedPreferences'ta saklar.
 *  - Giriş yapan kullanıcının id'si (uygulama tekrar açıldığında otomatik giriş)
 *  - Mesafe sınırı (haritadaki daire)
 *  - Tema tercihi: Koyu veya Açık
 */
class SessionManager(context: Context) {

    private val appContext = context.applicationContext

    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    /** Giriş yapmış kullanıcının id'si; giriş yoksa -1. */
    var currentUserId: Long
        get() = prefs.getLong(KEY_USER_ID, -1L)
        private set(value) = prefs.edit { putLong(KEY_USER_ID, value) }

    val isLoggedIn: Boolean get() = currentUserId > 0

    fun login(userId: Long) {
        currentUserId = userId
    }

    fun logout() {
        prefs.edit { remove(KEY_USER_ID) }
    }

    /** "Çevredeki mekanlar" mesafe sınırı (km); varsayılan: sınır yok. Bkz. RadiusOptions. */
    var radiusKm: Float
        get() = prefs.getFloat(KEY_RADIUS_KM, RadiusOptions.NO_LIMIT_KM)
        set(value) = prefs.edit { putFloat(KEY_RADIUS_KM, value) }

    /** Hazır mekan metinleri en son hangi dile çevrildi? (Her açılışta yeniden çevrilmesin) */
    var seedLanguage: String?
        get() = prefs.getString(KEY_SEED_LANGUAGE, null)
        set(value) = prefs.edit { putString(KEY_SEED_LANGUAGE, value) }

    /** Seçili tema: true = koyu, false = açık (varsayılan: koyu, fotoğraflar öne çıkar). */
    var isDarkTheme: Boolean
        get() = prefs.getBoolean(KEY_DARK_THEME, true)
        set(value) {
            prefs.edit { putBoolean(KEY_DARK_THEME, value) }
            applyTheme()
        }

    /**
     * Kayıtlı temayı uygular. AppCompat gece modunu değiştirince açık Activity'ler
     * yeniden oluşturulur; renkler values/ (açık) veya values-night/ (koyu) klasöründen gelir.
     * Harita stili de buna göre seçilir (bkz. isNightMode).
     */
    fun applyTheme() {
        AppCompatDelegate.setDefaultNightMode(
            if (isDarkTheme) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        // Android 12+: Açılış (splash) ekranını sistem, uygulama başlamadan çizer. Seçili temayı sisteme de
        // bildiriyoruz ki açık tema seçiliyken uygulama açılırken bir an koyu ekran görünmesin.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(
                if (isDarkTheme) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
            )
        }
    }

    private companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_DARK_THEME = "dark_theme_2" // Yeni tasarıma geçişte herkes koyu temayla başlar
        const val KEY_RADIUS_KM = "radius_km"
        const val KEY_SEED_LANGUAGE = "seed_language"
    }
}
