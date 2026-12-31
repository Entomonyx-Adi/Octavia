package com.adishura.octavia.data

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * "Confirm major actions": an authenticator code, a fingerprint, or both, that Octavia asks for before it
 * renames, archives, changes visibility of or deletes a repository, or deletes a release or a release
 * file. Separate from the app lock. The authenticator secret stays on this phone, encrypted with the
 * Android Keystore.
 *
 * This is a lock inside Octavia only: the sign-in token itself can still do these things elsewhere.
 */
object Guard {
    /** Seconds after a correct code in which further major actions don't ask again. */
    const val GRACE_SECONDS = 30L

    /** Wrong codes allowed before a wait. */
    const val MAX_TRIES = 5

    /** Seconds to wait after [MAX_TRIES] wrong codes. */
    const val WAIT_SECONDS = 30

    const val BACKUP_COUNT = 8

    // No 0/o, 1/l/i: easy to read back from paper.
    private const val BACKUP_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"

    /** [BACKUP_COUNT] one-time backup codes like "k7wq-3mzd". */
    fun newBackupCodes(random: SecureRandom = SecureRandom()): List<String> = List(BACKUP_COUNT) {
        val s = (1..8).map { BACKUP_ALPHABET[random.nextInt(BACKUP_ALPHABET.length)] }.joinToString("")
        s.take(4) + "-" + s.drop(4)
    }

    /** Lower-case, no spaces or dashes, so "K7WQ 3MZD" and "k7wq-3mzd" match. Pure, unit-tested. */
    fun normaliseBackup(input: String): String = input.lowercase().filter { it.isLetterOrDigit() }

    /** True for something shaped like a backup code rather than a 6-digit authenticator code. */
    fun looksLikeBackup(input: String): Boolean = normaliseBackup(input).length == 8

    /** Salted SHA-256 so backup codes are never stored as written. */
    fun hashBackup(code: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:${normaliseBackup(code)}".toByteArray())
            .joinToString("") { "%02x".format(it) }

    /** Index in [hashes] that [code] matches, or -1. Compares every entry so timing gives nothing away. */
    fun matchBackup(code: String, salt: String, hashes: List<String>): Int {
        val h = hashBackup(code, salt).toByteArray()
        var found = -1
        hashes.forEachIndexed { i, s -> if (MessageDigest.isEqual(h, s.toByteArray()) && found < 0) found = i }
        return found
    }
}

/** How major actions are confirmed. BOTH asks for a fingerprint and then a code. */
enum class GuardMethod(val key: String, val usesCode: Boolean, val usesBiometric: Boolean) {
    OFF("off", false, false),
    CODE("code", true, false),
    FINGERPRINT("fingerprint", false, true),
    BOTH("both", true, true);

    companion object {
        /** Saved with a fixed [key], so renaming in code or by R8 never loses the setting. Unknown → OFF. */
        fun fromKey(key: String?): GuardMethod = entries.firstOrNull { it.key == key } ?: OFF
    }
}

sealed interface GuardResult {
    data object Ok : GuardResult
    data object Wrong : GuardResult
    /** The right code, but it was already used once. */
    data object Used : GuardResult
    /** A backup code worked and is now used up. [left] are still unused. */
    data class UsedBackup(val left: Int) : GuardResult
    data class Wait(val seconds: Int) : GuardResult
}
