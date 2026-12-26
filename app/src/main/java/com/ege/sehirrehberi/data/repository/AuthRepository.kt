package com.ege.sehirrehberi.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.annotation.StringRes
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.local.UserDao
import com.ege.sehirrehberi.data.model.User
import com.ege.sehirrehberi.util.PasswordHasher

/**
 * Giriş / kayıt iş mantığı. ViewModel doğrudan DAO'ya değil, Repository'ye erişir
 * (MVVM'de veri kaynağını soyutlamak için).
 *
 * @param awaitSeed Hazır veriler (kullanıcılar, mekanlar) veritabanına yazılana kadar bekler.
 */
class AuthRepository(
    private val userDao: UserDao,
    private val session: SessionManager,
    private val awaitSeed: suspend () -> Unit
) {

    /** Giriş sonucu: başarılıysa kullanıcı, değilse hata mesajı (strings.xml kimliği). */
    sealed class Result {
        data class Success(val user: User) : Result()
        data class Error(@StringRes val messageRes: Int) : Result()
    }

    suspend fun login(username: String, password: String): Result {
        awaitSeed()
        val user = userDao.findByUsername(username.trim().lowercase())
            ?: return Result.Error(R.string.err_no_account)
        if (user.passwordHash != PasswordHasher.hash(username, password)) {
            return Result.Error(R.string.err_wrong_password)
        }
        session.login(user.id)
        return Result.Success(user)
    }

    suspend fun register(username: String, displayName: String, password: String): Result {
        awaitSeed() // Hazır kullanıcı adlarıyla (ayse, mehmet...) çakışma doğru tespit edilsin
        val clean = username.trim().lowercase()
        val user = User(
            username = clean,
            passwordHash = PasswordHasher.hash(clean, password),
            displayName = displayName.trim()
        )
        return try {
            val id = userDao.insert(user)
            session.login(id)
            Result.Success(user.copy(id = id))
        } catch (e: SQLiteConstraintException) {
            // username sütunu UNIQUE olduğu için aynı ad tekrar eklenemez
            Result.Error(R.string.err_username_taken)
        }
    }

    fun logout() = session.logout()
}
