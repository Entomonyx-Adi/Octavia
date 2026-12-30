package com.adishura.octavia.data

import androidx.compose.runtime.mutableLongStateOf
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Zoom steps offered in Settings. 1.0 = normal; larger for classroom panels. */
val ZOOM_STEPS = listOf(1.0f, 1.25f, 1.5f, 1.75f)

/** Minutes Octavia can stay closed before it locks again. 0 = every time it's left. */
val RELOCK_MINUTES = listOf(0, 5, 10, 15, 30, 60)

/** Clamp any stored value to a supported zoom step. Pure, unit-tested. */
fun snapZoom(v: Float): Float = ZOOM_STEPS.minBy { kotlin.math.abs(it - v) }

/** PINs are 4 to 8 digits. Pure, unit-tested. */
fun pinProblem(pin: String): String? = when {
    pin.length < 4 -> "Use at least 4 digits"
    pin.length > 8 -> "Use at most 8 digits"
    !pin.all { it.isDigit() } -> "Digits only"
    else -> null
}

/** Salted SHA-256 so the PIN itself is never stored. */
fun hashPin(pin: String, salt: String): String =
    MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

/** BIOMETRIC: fingerprint or face, with the phone's own screen lock as backup (Android 11+). */
enum class LockMode { OFF, PIN, AUTHENTICATOR, BIOMETRIC }

sealed interface UnlockResult {
    data object Ok : UnlockResult
    data object Wrong : UnlockResult
    data class Wait(val seconds: Int) : UnlockResult
}

/**
 * Small app-wide settings kept in private preferences: zoom, colours and app lock.
 * Values are Compose state, so screens update as soon as they change.
 */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("octavia_settings", Context.MODE_PRIVATE)

    var zoom by mutableFloatStateOf(snapZoom(prefs.getFloat("zoom", 1f)))
        private set
    /** true = colours from the wallpaper (Android 12+); false = Octavia's fixed indigo. */
    var wallpaperColours by mutableStateOf(prefs.getBoolean("wallpaper_colours", true))
        private set
    var lockMode by mutableStateOf(readMode())
        private set
    var relockMinutes by mutableIntStateOf(prefs.getInt("relock_minutes", 15).let { m -> RELOCK_MINUTES.minBy { kotlin.math.abs(it - m) } })
        private set
    val lockEnabled: Boolean get() = lockMode != LockMode.OFF

    /** Home cover photo, saved in Octavia's private storage on this phone. */
    val coverFile = java.io.File(context.filesDir, "cover.jpg")
    /** Changes whenever the cover photo does, so the screen redraws it. */
    var coverStamp by mutableLongStateOf(if (coverFile.exists()) coverFile.lastModified() else 0L)
        private set

    fun coverChanged() {
        coverStamp = if (coverFile.exists()) coverFile.lastModified() else 0L
    }

    fun removeCover() {
        coverFile.delete(); coverChanged()
    }

    private var failures = 0
    private var waitUntil = 0L

    private fun readMode(): LockMode = when {
        prefs.getBoolean("lock_biometric", false) -> LockMode.BIOMETRIC
        prefs.getString("totp_ct", null) != null -> LockMode.AUTHENTICATOR
        prefs.getString("pin_hash", null) != null -> LockMode.PIN
        else -> LockMode.OFF
    }

    fun changeZoom(v: Float) {
        zoom = snapZoom(v); prefs.edit().putFloat("zoom", zoom).apply()
    }

    fun changeWallpaperColours(on: Boolean) {
        wallpaperColours = on; prefs.edit().putBoolean("wallpaper_colours", on).apply()
    }

    fun changeRelock(minutes: Int) {
        relockMinutes = minutes; prefs.edit().putInt("relock_minutes", minutes).apply()
    }

    fun setPin(pin: String) {
        val salt = randomHex(16)
        prefs.edit().clearLockKeys().putString("pin_salt", salt).putString("pin_hash", hashPin(pin, salt)).apply()
        lockMode = LockMode.PIN
    }

    /** Stores the authenticator secret encrypted with the Android Keystore. */
    fun setAuthenticator(secret: ByteArray): Boolean {
        val (ct, iv) = runCatching { encrypt(secret) }.getOrElse { return false }
        prefs.edit().clearLockKeys().putString("totp_ct", ct).putString("totp_iv", iv).apply()
        lockMode = LockMode.AUTHENTICATOR
        return true
    }

    /** Call only after a successful biometric check, so the person knows it works. */
    fun setBiometric() {
        prefs.edit().clearLockKeys().putBoolean("lock_biometric", true).apply()
        lockMode = LockMode.BIOMETRIC
        failures = 0
    }

    fun clearLock() {
        prefs.edit().clearLockKeys().apply()
        lockMode = LockMode.OFF
        failures = 0
    }

    /** Checks a PIN or authenticator code, with a 30-second wait after 5 wrong tries. */
    fun unlock(entry: String, nowMillis: Long = System.currentTimeMillis()): UnlockResult {
        if (nowMillis < waitUntil) return UnlockResult.Wait(((waitUntil - nowMillis) / 1000 + 1).toInt())
        val ok = when (lockMode) {
            LockMode.OFF -> true
            LockMode.PIN -> checkPin(entry)
            LockMode.AUTHENTICATOR -> readSecret()?.let { Totp.verify(it, entry, nowMillis / 1000) } ?: false
            LockMode.BIOMETRIC -> false // unlocked only by the system prompt, never by a typed code
        }
        if (ok) { failures = 0; return UnlockResult.Ok }
        failures++
        if (failures >= 5) { failures = 0; waitUntil = nowMillis + 30_000; return UnlockResult.Wait(30) }
        return UnlockResult.Wrong
    }

    private fun checkPin(pin: String): Boolean {
        val salt = prefs.getString("pin_salt", null) ?: return false
        val hash = prefs.getString("pin_hash", null) ?: return false
        return MessageDigest.isEqual(hashPin(pin, salt).toByteArray(), hash.toByteArray())
    }

    private fun readSecret(): ByteArray? {
        val ct = prefs.getString("totp_ct", null) ?: return null
        val iv = prefs.getString("totp_iv", null) ?: return null
        return runCatching { decrypt(ct, iv) }.getOrNull()
    }

    private fun android.content.SharedPreferences.Editor.clearLockKeys() =
        remove("pin_salt").remove("pin_hash").remove("totp_ct").remove("totp_iv").remove("lock_biometric")

    // ---- Keystore encryption for the authenticator secret ----
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build(),
            )
        }.generateKey()
    }

    private fun encrypt(plain: ByteArray): Pair<String, String> {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return b64(c.doFinal(plain)) to b64(c.iv)
    }

    private fun decrypt(ct: String, iv: String): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, unb64(iv))) }
        return c.doFinal(unb64(ct))
    }

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)
    private fun randomHex(n: Int) = ByteArray(n).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    private companion object { const val ALIAS = "octavia_lock_key" }
}
