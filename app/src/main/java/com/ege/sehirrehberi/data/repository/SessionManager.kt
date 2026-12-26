package com.ege.sehirrehberi.data.repository

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

/**
 * Oturum ve küçük ayarları SharedPreferences'ta saklar.
 *  - Giriş yapan kullanıcının id'si (uygulama tekrar açıldığında otomatik giriş)
 *  - Karanlık tema tercihi
 */
class SessionManager(context: Context) {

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

    /**
     * Marvie UI kit yalnızca koyu temadır: uygulama her zaman koyu modda çalışır
     * (harita stili de buna göre koyu seçilir, bkz. isNightMode).
     */
    fun applyTheme() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
    }

    private companion object {
        const val KEY_USER_ID = "user_id"
    }
}
