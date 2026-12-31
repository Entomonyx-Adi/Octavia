package com.adishura.octavia.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/**
 * Fingerprint or face unlock through Android's own prompt, with the phone's PIN, pattern or
 * password as backup. Uses the built-in API (no extra library), so it needs Android 11+.
 * Octavia never sees or stores any biometric data: Android only answers "yes" or "no".
 */
object BiometricLock {
    private const val ALLOWED = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    /** null when it can be used, else why not, in plain words. */
    fun problem(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "Needs Android 11 or newer"
        val bm = context.getSystemService(BiometricManager::class.java) ?: return "Not available on this device"
        return when (bm.canAuthenticate(ALLOWED)) {
            BiometricManager.BIOMETRIC_SUCCESS -> null
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Set up a screen lock on this device first"
            else -> "Not available on this device"
        }
    }

    /**
     * Shows the system prompt. [onResult] gets true on success; false with a message on an
     * error, or false with null when the person just closed the prompt.
     */
    fun prompt(context: Context, subtitle: String, title: String = "Unlock Octavia", onResult: (Boolean, String?) -> Unit): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) { onResult(false, "Needs Android 11 or newer"); return null }
        val activity = context.findActivity() ?: run { onResult(false, null); return null }
        val cancel = CancellationSignal()
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED)
            .setConfirmationRequired(false)
            .build()
        prompt.authenticate(cancel, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true, null)
            override fun onAuthenticationError(code: Int, message: CharSequence) {
                val closed = code == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED || code == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                onResult(false, if (closed) null else message.toString())
            }
            // A finger that doesn't match: the prompt stays open and says so itself.
        })
        return cancel
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
