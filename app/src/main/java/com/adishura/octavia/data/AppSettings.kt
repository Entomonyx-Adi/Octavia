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
    /** The right code, but it was already used once. */
    data object Used : UnlockResult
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

    /**
     * Counts wrong codes; [Guard.MAX_TRIES] in a row start a wait. Kept on the phone, so closing
     * Octavia doesn't give new tries.
     */
    private inner class Tries(private val name: String) {
        /** Seconds still to wait, or 0. */
        fun waitLeft(now: Long): Int {
            val left = prefs.getLong("${name}_wait_until", 0) - now
            if (left > Guard.WAIT_SECONDS * 1000L) return startWait(now) // the clock was set back
            return if (left > 0) ((left + 999) / 1000).toInt() else 0
        }

        /** Records a wrong code. Returns the seconds to wait if that was one too many, else 0. */
        fun wrong(now: Long): Int {
            val n = prefs.getInt("${name}_wrong", 0) + 1
            if (n >= Guard.MAX_TRIES) return startWait(now)
            prefs.edit().putInt("${name}_wrong", n).apply()
            return 0
        }

        private fun startWait(now: Long): Int {
            prefs.edit().remove("${name}_wrong").putLong("${name}_wait_until", now + Guard.WAIT_SECONDS * 1000L).apply()
            return Guard.WAIT_SECONDS
        }

        fun reset() = prefs.edit().remove("${name}_wrong").remove("${name}_wait_until").apply()
    }

    private val lockTries = Tries("lock")
    private val guardTries = Tries("guard")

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
    fun setAuthenticator(secret: ByteArray, usedStep: Long = -1): Boolean {
        val (ct, iv) = runCatching { encrypt(secret) }.getOrElse { return false }
        // Linking the same key again must not make an already used code valid.
        val last = if (readSecret()?.contentEquals(secret) == true) maxOf(usedStep, lastStep("totp_last_step")) else usedStep
        prefs.edit().clearLockKeys().putString("totp_ct", ct).putString("totp_iv", iv).putLong("totp_last_step", last).apply()
        clearPending(PENDING_LOCK)
        lockMode = LockMode.AUTHENTICATOR
        return true
    }

    /** Call only after a successful biometric check, so the person knows it works. */
    fun setBiometric() {
        prefs.edit().clearLockKeys().putBoolean("lock_biometric", true).apply()
        lockMode = LockMode.BIOMETRIC
    }

    fun clearLock() {
        prefs.edit().clearLockKeys().apply()
        clearPending(PENDING_LOCK)
        lockTries.reset()
        lockMode = LockMode.OFF
    }

    /** Checks a PIN or authenticator code, with a 30-second wait after 5 wrong tries. */
    fun unlock(entry: String, nowMillis: Long = System.currentTimeMillis()): UnlockResult {
        lockTries.waitLeft(nowMillis).let { if (it > 0) return UnlockResult.Wait(it) }
        val ok = when (lockMode) {
            LockMode.OFF -> true
            LockMode.PIN -> checkPin(entry)
            LockMode.AUTHENTICATOR -> {
                val step = readSecret()?.let { Totp.matchStep(it, entry, nowMillis / 1000) }
                when {
                    step == null -> false
                    !Totp.isFresh(step, lastStep("totp_last_step")) -> return UnlockResult.Used
                    else -> { prefs.edit().putLong("totp_last_step", step).apply(); true }
                }
            }
            LockMode.BIOMETRIC -> false // unlocked only by the system prompt, never by a typed code
        }
        if (ok) { lockTries.reset(); return UnlockResult.Ok }
        val wait = lockTries.wrong(nowMillis)
        return if (wait > 0) UnlockResult.Wait(wait) else UnlockResult.Wrong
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
        remove("pin_salt").remove("pin_hash").remove("totp_ct").remove("totp_iv").remove("totp_last_step").remove("lock_biometric")

    // ---- Confirm major actions (separate from the app lock) ----
    var guardMethod by mutableStateOf(GuardMethod.fromKey(prefs.getString("guard_method", null)))
        private set
    val guardOn: Boolean get() = guardMethod != GuardMethod.OFF
    var backupLeft by mutableIntStateOf(backupHashes().size)
        private set
    /** In memory only: closing Octavia always asks again. */
    private var guardGraceUntil = 0L

    /** True when a major action can go ahead without asking (off, or confirmed in the last 30 s). */
    fun guardPasses(nowMillis: Long = System.currentTimeMillis()): Boolean = !guardOn || nowMillis < guardGraceUntil

    /** Called when Octavia goes to the background. */
    fun endGuardGrace() { guardGraceUntil = 0L }

    /** After a successful fingerprint-only confirmation. */
    fun markGuardPassed(nowMillis: Long = System.currentTimeMillis()) {
        guardGraceUntil = nowMillis + Guard.GRACE_SECONDS * 1000
    }

    /**
     * Turns on [method]. CODE and BOTH need the authenticator [secret]; returns the backup codes to show
     * once, an empty list for FINGERPRINT, or null if the Keystore failed.
     */
    fun setGuard(method: GuardMethod, secret: ByteArray?, usedStep: Long = -1): List<String>? {
        // The key itself is kept when switching to fingerprint only, so a later switch back to a code
        // reuses the entry already in the authenticator. Turning it off ([clearGuard]) deletes it.
        // Linking the same key again must not make an already used code valid.
        val sameKey = secret == null || readGuardSecret()?.contentEquals(secret) == true
        val last = if (sameKey) maxOf(usedStep, lastStep("guard_last_step")) else usedStep
        val e = prefs.edit().remove("guard_salt").remove("guard_backup").putLong("guard_last_step", last)
        var codes = emptyList<String>()
        if (method.usesCode) {
            val (ct, iv) = runCatching { encrypt(secret ?: return null) }.getOrElse { return null }
            codes = Guard.newBackupCodes()
            val salt = randomHex(16)
            e.putString("guard_ct", ct).putString("guard_iv", iv).putString("guard_salt", salt)
                .putString("guard_backup", codes.joinToString(",") { Guard.hashBackup(it, salt) })
        }
        e.putString("guard_method", method.key).apply()
        if (method.usesCode) clearPending(PENDING_GUARD)
        guardMethod = method
        backupLeft = codes.size
        guardGraceUntil = 0L
        return codes
    }

    /** New backup codes; the old ones stop working. Call only after confirming. */
    fun renewBackupCodes(): List<String> {
        val codes = Guard.newBackupCodes()
        val salt = randomHex(16)
        prefs.edit().putString("guard_salt", salt)
            .putString("guard_backup", codes.joinToString(",") { Guard.hashBackup(it, salt) }).apply()
        backupLeft = codes.size
        return codes
    }

    /** Call only after confirming (or at sign-out). */
    fun clearGuard() {
        prefs.edit().remove("guard_method").remove("guard_ct").remove("guard_iv").remove("guard_salt").remove("guard_backup").remove("guard_last_step").apply()
        guardMethod = GuardMethod.OFF
        backupLeft = 0
        guardGraceUntil = 0L
        guardTries.reset()
        clearPending(PENDING_GUARD)
    }

    /** Checks a 6-digit code or a backup code, with a 30-second wait after 5 wrong tries. */
    fun checkGuard(entry: String, nowMillis: Long = System.currentTimeMillis()): GuardResult {
        guardTries.waitLeft(nowMillis).let { if (it > 0) return GuardResult.Wait(it) }
        val result: GuardResult = if (Guard.looksLikeBackup(entry)) {
            val salt = prefs.getString("guard_salt", null)
            val hashes = backupHashes()
            val i = if (salt == null) -1 else Guard.matchBackup(entry, salt, hashes)
            if (i < 0) GuardResult.Wrong else {
                val rest = hashes.filterIndexed { j, _ -> j != i }
                prefs.edit().putString("guard_backup", rest.joinToString(",")).apply()
                backupLeft = rest.size
                GuardResult.UsedBackup(rest.size)
            }
        } else {
            val step = readGuardSecret()?.let { Totp.matchStep(it, entry, nowMillis / 1000) }
            when {
                step == null -> GuardResult.Wrong
                !Totp.isFresh(step, lastStep("guard_last_step")) -> return GuardResult.Used
                else -> { prefs.edit().putLong("guard_last_step", step).apply(); GuardResult.Ok }
            }
        }
        if (result != GuardResult.Wrong) {
            guardTries.reset()
            markGuardPassed(nowMillis)
            return result
        }
        val wait = guardTries.wrong(nowMillis)
        return if (wait > 0) GuardResult.Wait(wait) else GuardResult.Wrong
    }

    /**
     * A key Octavia already shares with an authenticator (Confirm major actions first, then the app lock),
     * so linking again can reuse that entry instead of adding a new one. Null if there is none.
     */
    fun existingAuthenticatorSecret(): ByteArray? = readGuardSecret() ?: readSecret()

    /**
     * The key being linked to an authenticator for [purpose], kept (encrypted) until linking finishes.
     * Opening the link screen again reuses it, so the entry already saved in the authenticator still works
     * instead of a new, different key being made each time.
     */
    fun pendingSecret(purpose: String): ByteArray {
        val ct = prefs.getString("pending_${purpose}_ct", null)
        val iv = prefs.getString("pending_${purpose}_iv", null)
        if (ct != null && iv != null) runCatching { return decrypt(ct, iv) }
        val fresh = ByteArray(20).also { SecureRandom().nextBytes(it) }
        runCatching { encrypt(fresh) }.onSuccess { (c, i) ->
            prefs.edit().putString("pending_${purpose}_ct", c).putString("pending_${purpose}_iv", i).apply()
        }
        return fresh
    }

    /** Throws away the half-linked key so the next link starts fresh. */
    fun clearPending(purpose: String) {
        prefs.edit().remove("pending_${purpose}_ct").remove("pending_${purpose}_iv").apply()
    }

    /**
     * The last code step used with [name]'s key. When the app lock and major actions share one
     * authenticator entry, a code used in either place counts as used in both.
     */
    private fun lastStep(name: String): Long {
        val lock = readSecret()
        val shared = lock != null && readGuardSecret()?.contentEquals(lock) == true
        return if (shared) maxOf(prefs.getLong("totp_last_step", -1), prefs.getLong("guard_last_step", -1))
        else prefs.getLong(name, -1)
    }

    private fun backupHashes(): List<String> =
        prefs.getString("guard_backup", null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()

    private fun readGuardSecret(): ByteArray? {
        val ct = prefs.getString("guard_ct", null) ?: return null
        val iv = prefs.getString("guard_iv", null) ?: return null
        return runCatching { decrypt(ct, iv) }.getOrNull()
    }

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

    companion object {
        private const val ALIAS = "octavia_lock_key"
        const val PENDING_LOCK = "lock"
        const val PENDING_GUARD = "guard"
    }
}
