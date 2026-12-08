package com.adishura.octavia.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.MessageDigest
import java.security.SecureRandom

/** Zoom steps offered in Settings. 1.0 = normal; larger for classroom panels. */
val ZOOM_STEPS = listOf(1.0f, 1.25f, 1.5f, 1.75f)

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

/**
 * Small app-wide settings kept in private preferences: zoom, colour source and app lock.
 * Values are Compose state, so screens update as soon as they change.
 */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("octavia_settings", Context.MODE_PRIVATE)

    var zoom by mutableFloatStateOf(snapZoom(prefs.getFloat("zoom", 1f)))
        private set
    /** true = colours from the wallpaper (Android 12+); false = Octavia's fixed indigo. */
    var wallpaperColours by mutableStateOf(prefs.getBoolean("wallpaper_colours", true))
        private set
    var lockEnabled by mutableStateOf(prefs.getString("pin_hash", null) != null)
        private set

    fun changeZoom(v: Float) {
        zoom = snapZoom(v); prefs.edit().putFloat("zoom", zoom).apply()
    }

    fun changeWallpaperColours(on: Boolean) {
        wallpaperColours = on; prefs.edit().putBoolean("wallpaper_colours", on).apply()
    }

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        prefs.edit().putString("pin_salt", salt).putString("pin_hash", hashPin(pin, salt)).apply()
        lockEnabled = true
    }

    fun clearPin() {
        prefs.edit().remove("pin_salt").remove("pin_hash").apply()
        lockEnabled = false
    }

    fun checkPin(pin: String): Boolean {
        val salt = prefs.getString("pin_salt", null) ?: return false
        val hash = prefs.getString("pin_hash", null) ?: return false
        return MessageDigest.isEqual(hashPin(pin, salt).toByteArray(), hash.toByteArray())
    }
}
