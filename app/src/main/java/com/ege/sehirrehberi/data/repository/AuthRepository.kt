package com.ege.sehirrehberi.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.ege.sehirrehberi.data.local.UserDao
import com.ege.sehirrehberi.data.model.User
import com.ege.sehirrehberi.util.PasswordHasher

/**
 * Giriş / kayıt iş mantığı. ViewModel doğrudan DAO'ya değil, Repository'ye erişir
 * (MVVM'de veri kaynağını soyutlamak için).
 */
class AuthRepository(
    private val userDao: UserDao,
    private val session: SessionManager
) {

    /** Giriş sonucu: başarılıysa kullanıcı, değilse hata mesajı. */
    sealed class Result {
        data class Success(val user: User) : Result()
        data class Error(val message: String) : Result()
    }

    suspend fun login(username: String, password: String): Result {
        val user = userDao.findByUsername(username.trim().lowercase())
            ?: return Result.Error("No account uses this username. Check the spelling or create an account.")
        if (user.passwordHash != PasswordHasher.hash(username, password)) {
            return Result.Error("That password is incorrect.")
        }
        session.login(user.id)
        return Result.Success(user)
    }

    suspend fun register(username: String, displayName: String, password: String): Result {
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
            Result.Error("This username is taken. Try another one.")
        }
    }

    fun logout() = session.logout()
}
