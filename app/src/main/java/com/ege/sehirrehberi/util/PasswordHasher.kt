package com.ege.sehirrehberi.util

import java.security.MessageDigest

/**
 * Şifreleri veritabanına düz metin olarak yazmamak için SHA-256 özeti (hash) üretir.
 * Kullanıcı adı "tuz" (salt) olarak eklenir; böylece aynı şifreyi kullanan
 * iki kullanıcının hash'i farklı olur.
 */
object PasswordHasher {
    fun hash(username: String, password: String): String {
        val input = "${username.trim().lowercase()}:$password"
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
