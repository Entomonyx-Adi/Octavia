package com.adishura.octavia.data

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * Time-based one-time passwords (RFC 6238), the format every authenticator app uses:
 * Stratum, Aegis, Ente Auth, Google Authenticator and others. Pure Kotlin, unit-tested.
 */
object Totp {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun base32Encode(bytes: ByteArray): String {
        val out = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                out.append(ALPHABET[(buffer shr (bits - 5)) and 31])
                bits -= 5
            }
        }
        if (bits > 0) out.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return out.toString()
    }

    /** The code for [timeSeconds] (Unix time). */
    fun code(secret: ByteArray, timeSeconds: Long, digits: Int = 6, step: Long = 30): String {
        val counter = ByteBuffer.allocate(8).putLong(timeSeconds / step).array()
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(secret, "HmacSHA1")) }
        val h = mac.doFinal(counter)
        val o = h[h.size - 1].toInt() and 0x0F
        val bin = ((h[o].toInt() and 0x7F) shl 24) or ((h[o + 1].toInt() and 0xFF) shl 16) or
            ((h[o + 2].toInt() and 0xFF) shl 8) or (h[o + 3].toInt() and 0xFF)
        return (bin % 10.0.pow(digits).toInt()).toString().padStart(digits, '0')
    }

    /** Accepts the current code and its neighbours (±30 s) to allow for a slightly wrong clock. */
    fun verify(secret: ByteArray, entered: String, nowSeconds: Long, window: Int = 1): Boolean =
        matchStep(secret, entered, nowSeconds, window) != null

    /**
     * The 30-second step [entered] belongs to, or null if it matches none near [nowSeconds].
     * Callers remember the last step used so a code can't be used twice.
     */
    fun matchStep(secret: ByteArray, entered: String, nowSeconds: Long, window: Int = 1): Long? {
        if (entered.length != 6 || !entered.all { it.isDigit() }) return null
        val now = nowSeconds / 30
        return (-window..window).map { now + it }.firstOrNull { step ->
            java.security.MessageDigest.isEqual(code(secret, step * 30).toByteArray(), entered.toByteArray())
        }
    }

    /** True if [step] is newer than the last one used ([lastUsed] is -1 when none). Pure, unit-tested. */
    fun isFresh(step: Long, lastUsed: Long): Boolean = step > lastUsed

    /** otpauth:// link that authenticator apps read from the QR code. */
    fun uri(secretBase32: String, account: String, issuer: String = "Octavia"): String {
        fun e(s: String) = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        return "otpauth://totp/${e(issuer)}:${e(account)}?secret=$secretBase32&issuer=${e(issuer)}&algorithm=SHA1&digits=6&period=30"
    }
}
