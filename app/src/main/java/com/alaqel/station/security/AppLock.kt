package com.alaqel.station.security

import android.content.Context
import com.alaqel.station.BuildConfig
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** PBKDF2-HMAC-SHA256 implemented on top of Mac so it works on every supported API level. */
object Pbkdf2 {
    fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray {
        require(password.isNotEmpty()) { "empty password" }
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        mac.update(salt)
        mac.update(byteArrayOf(0, 0, 0, 1))
        var u = mac.doFinal()
        val result = u.copyOf()
        for (i in 1 until iterations) {
            u = mac.doFinal(u)
            for (j in result.indices) {
                result[j] = (result[j].toInt() xor u[j].toInt()).toByte()
            }
        }
        return result
    }
}

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

fun String.hexToBytes(): ByteArray =
    ByteArray(length / 2) { i -> substring(i * 2, i * 2 + 2).toInt(16).toByte() }

/**
 * App-level password gate.
 *
 * Only a salted PBKDF2 verifier is ever stored: either the one generated at build time
 * (BuildConfig) or one the user created/changed on the device. The clear-text password
 * never exists in the source code or in the APK.
 */
class AppLock(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("al_lock", Context.MODE_PRIVATE)
    private val random = SecureRandom()

    private class Verifier(val salt: ByteArray, val hash: ByteArray, val iterations: Int)

    private fun currentVerifier(): Verifier? {
        val s = prefs.getString(KEY_SALT, null)
        val h = prefs.getString(KEY_HASH, null)
        if (s != null && h != null) {
            return Verifier(s.hexToBytes(), h.hexToBytes(), prefs.getInt(KEY_ITER, ITERATIONS))
        }
        if (BuildConfig.LOCK_HASH.isNotEmpty()) {
            return Verifier(
                BuildConfig.LOCK_SALT.hexToBytes(),
                BuildConfig.LOCK_HASH.hexToBytes(),
                BuildConfig.LOCK_ITER
            )
        }
        return null
    }

    val isConfigured: Boolean get() = currentVerifier() != null

    fun verify(password: String): Boolean {
        if (password.isEmpty()) return false
        val v = currentVerifier() ?: return false
        val derived = Pbkdf2.derive(password, v.salt, v.iterations)
        return MessageDigest.isEqual(derived, v.hash)
    }

    fun setPassword(newPassword: String) {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val hash = Pbkdf2.derive(newPassword, salt, ITERATIONS)
        prefs.edit()
            .putString(KEY_SALT, salt.toHex())
            .putString(KEY_HASH, hash.toHex())
            .putInt(KEY_ITER, ITERATIONS)
            .apply()
    }

    fun changePassword(oldPassword: String, newPassword: String): Boolean {
        if (newPassword.length < MIN_LENGTH || !verify(oldPassword)) return false
        setPassword(newPassword)
        return true
    }

    // ---- brute-force throttling -------------------------------------------------------

    fun lockRemainingMs(): Long {
        val until = prefs.getLong(KEY_LOCKED_UNTIL, 0L)
        return (until - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    fun recordFailure() {
        val fails = prefs.getInt(KEY_FAILS, 0) + 1
        val editor = prefs.edit().putInt(KEY_FAILS, fails)
        if (fails >= FREE_ATTEMPTS) {
            val steps = (fails - FREE_ATTEMPTS).coerceAtMost(5)
            val delayMs = (30_000L shl steps).coerceAtMost(15 * 60_000L)
            editor.putLong(KEY_LOCKED_UNTIL, System.currentTimeMillis() + delayMs)
        }
        editor.apply()
    }

    fun recordSuccess() {
        prefs.edit().putInt(KEY_FAILS, 0).putLong(KEY_LOCKED_UNTIL, 0L).apply()
    }

    companion object {
        const val MIN_LENGTH = 8
        const val ITERATIONS = 100_000
        private const val FREE_ATTEMPTS = 5
        private const val KEY_SALT = "salt"
        private const val KEY_HASH = "hash"
        private const val KEY_ITER = "iter"
        private const val KEY_FAILS = "fails"
        private const val KEY_LOCKED_UNTIL = "locked_until"
    }
}

/** Salted hashing for staff PIN codes. Legacy clear-text PINs are still accepted and upgraded. */
object PinHasher {
    private const val PREFIX = "p1"
    private const val ITER = 20_000
    private val random = SecureRandom()

    fun hash(pin: String): String {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val h = Pbkdf2.derive(pin, salt, ITER)
        return "$PREFIX:$ITER:${salt.toHex()}:${h.toHex()}"
    }

    fun isHashed(stored: String): Boolean = stored.startsWith("$PREFIX:")

    fun needsUpgrade(stored: String): Boolean = !isHashed(stored)

    fun verify(pin: String, stored: String): Boolean {
        if (pin.isEmpty()) return false
        if (!isHashed(stored)) {
            return MessageDigest.isEqual(pin.toByteArray(Charsets.UTF_8), stored.toByteArray(Charsets.UTF_8))
        }
        val parts = stored.split(":")
        if (parts.size != 4) return false
        val iter = parts[1].toIntOrNull() ?: return false
        val derived = Pbkdf2.derive(pin, parts[2].hexToBytes(), iter)
        return MessageDigest.isEqual(derived, parts[3].hexToBytes())
    }
}
