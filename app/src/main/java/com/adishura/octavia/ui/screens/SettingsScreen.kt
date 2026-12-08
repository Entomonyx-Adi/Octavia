package com.adishura.octavia.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.ZOOM_STEPS
import com.adishura.octavia.data.RELOCK_MINUTES
import com.adishura.octavia.data.LockMode
import com.adishura.octavia.data.Totp
import com.adishura.octavia.data.UnlockResult
import androidx.compose.ui.graphics.asImageBitmap
import com.adishura.octavia.data.pinProblem
import com.adishura.octavia.ui.components.LocalAppSettings
import com.adishura.octavia.ui.components.readable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onSignOut: () -> Unit) {
    val settings = LocalAppSettings.current
    var setPin by remember { mutableStateOf(false) }
    var linkAuth by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).readable().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card("Zoom", "Makes text and buttons bigger together. Use 150% or more on classroom panels.") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ZOOM_STEPS.forEachIndexed { i, z ->
                        SegmentedButton(
                            selected = settings.zoom == z,
                            onClick = { settings.changeZoom(z) },
                            shape = SegmentedButtonDefaults.itemShape(i, ZOOM_STEPS.size),
                        ) { Text("${(z * 100).toInt()}%") }
                    }
                }
            }

            Card(
                "Colours",
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                    "Use your wallpaper's colours, or Octavia's indigo. Some panels have no wallpaper colours and show plain purple: pick indigo there."
                else "This Android version has no wallpaper colours, so Octavia's indigo is used.",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Wallpaper colours", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = settings.wallpaperColours,
                        onCheckedChange = settings::changeWallpaperColours,
                        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    )
                }
            }

            Card(
                "App lock",
                "Locks Octavia when it opens, and again after it has been closed for a while. Useful on a shared classroom panel.",
            ) {
                val modes = listOf(LockMode.OFF to "Off", LockMode.PIN to "PIN", LockMode.AUTHENTICATOR to "Authenticator")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { i, (m, label) ->
                        SegmentedButton(
                            selected = settings.lockMode == m,
                            onClick = {
                                when (m) {
                                    LockMode.OFF -> settings.clearLock()
                                    LockMode.PIN -> setPin = true
                                    LockMode.AUTHENTICATOR -> linkAuth = true
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        ) { Text(label) }
                    }
                }
                when (settings.lockMode) {
                    LockMode.PIN -> TextButton(onClick = { setPin = true }) { Text("Change PIN") }
                    LockMode.AUTHENTICATOR -> TextButton(onClick = { linkAuth = true }) { Text("Link a different authenticator") }
                    LockMode.OFF -> {}
                }
                if (settings.lockEnabled) {
                    Text("Lock again after it's closed for", style = MaterialTheme.typography.bodyMedium)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        RELOCK_MINUTES.forEachIndexed { i, m ->
                            SegmentedButton(
                                selected = settings.relockMinutes == m,
                                onClick = { settings.changeRelock(m) },
                                shape = SegmentedButtonDefaults.itemShape(i, RELOCK_MINUTES.size),
                            ) { Text(if (m < 60) "$m min" else "1 hour") }
                        }
                    }
                }
            }

            Card("Account", "Signing out removes your token from this device.") {
                OutlinedButton(
                    onClick = { confirmSignOut = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(painterResource(R.drawable.ic_logout), null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign out")
                }
            }
        }
    }

    if (setPin) SetPinDialog(onDone = { pin -> settings.setPin(pin); setPin = false }, onCancel = { setPin = false })
    if (linkAuth) LinkAuthenticatorDialog(onDone = { linkAuth = false }, onCancel = { linkAuth = false })
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out?") },
        text = { Text("Your token will be removed from this device.") },
        confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Card(title: String, note: String, content: @Composable () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

/** Two-step PIN entry: type, then repeat. */
@Composable
private fun SetPinDialog(onDone: (String) -> Unit, onCancel: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (first == null) "Choose a PIN" else "Repeat the PIN") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                PinDots(entry.length)
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                Spacer(Modifier.size(8.dp))
                PinPad(
                    onDigit = { if (entry.length < 8) { entry += it; message = null } },
                    onDelete = { entry = entry.dropLast(1) },
                    onEnter = {
                        val problem = pinProblem(entry)
                        when {
                            problem != null -> message = problem
                            first == null -> { first = entry; entry = "" }
                            entry == first -> onDone(entry)
                            else -> { message = "PINs didn't match. Start again."; first = null; entry = "" }
                        }
                    },
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
fun PinDots(count: Int, slots: Int = 4) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        repeat(maxOf(slots, count)) { i ->
            Surface(
                shape = CircleShape,
                color = if (i < count) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(14.dp),
            ) {}
        }
    }
}

/** Large number pad, easy to hit on a phone or a wall-mounted panel. */
@Composable
fun PinPad(onDigit: (String) -> Unit, onDelete: () -> Unit, onEnter: () -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "OK"))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { k ->
                    val action = when (k) { "⌫" -> onDelete; "OK" -> onEnter; else -> ({ onDigit(k) }) }
                    if (k == "OK") Button(onClick = action, modifier = Modifier.size(72.dp, 56.dp)) { Text(k) }
                    else FilledTonalButton(onClick = action, modifier = Modifier.size(72.dp, 56.dp)) {
                        Text(k, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun LockScreen(onUnlock: (String) -> UnlockResult, onSignOut: () -> Unit) {
    val settings = LocalAppSettings.current
    val auth = settings.lockMode == LockMode.AUTHENTICATOR
    val max = if (auth) 6 else 8
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    fun submit() {
        message = when (val r = onUnlock(entry)) {
            UnlockResult.Ok -> null
            UnlockResult.Wrong -> if (auth) "That code didn't match. Use the newest one." else "Wrong PIN. Try again."
            is UnlockResult.Wait -> "Too many tries. Wait ${r.seconds} seconds."
        }
        entry = ""
    }
    Surface(Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(24.dp)) {
                Icon(painterResource(R.drawable.ic_octavia_logo), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
                Text("Octavia is locked", style = MaterialTheme.typography.headlineSmall)
                Text(
                    message ?: if (auth) "Enter the 6-digit code from your authenticator app" else "Enter your PIN",
                    color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                PinDots(entry.length, if (auth) 6 else 4)
                PinPad(
                    onDigit = {
                        if (entry.length < max) { entry += it; message = null }
                        if (auth && entry.length == 6) submit()
                    },
                    onDelete = { entry = entry.dropLast(1) },
                    onEnter = ::submit,
                )
                TextButton(onClick = { confirmSignOut = true }) { Text(if (auth) "Lost your phone? Sign out instead" else "Forgot it? Sign out instead") }
            }
        }
    }
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out instead?") },
        text = { Text("Your token and the lock are removed from this device. Sign in again with a token to keep using Octavia.") },
        confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
    )
}

/** Shows a QR code for an authenticator app, then asks for one code to prove it's linked. */
@Composable
private fun LinkAuthenticatorDialog(onDone: () -> Unit, onCancel: () -> Unit) {
    val settings = LocalAppSettings.current
    val secret = remember { ByteArray(20).also { java.security.SecureRandom().nextBytes(it) } }
    val key = remember { Totp.base32Encode(secret) }
    val qr = remember { qrBitmap(Totp.uri(key, "GitHub on Android"), 640) }
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var step by remember { mutableStateOf(0) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (step == 0) "Link your authenticator" else "Enter a code to finish") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                if (step == 0) {
                    Text("In Stratum, Aegis or any authenticator app, add a new entry and scan this code.", textAlign = TextAlign.Center)
                    Surface(color = androidx.compose.ui.graphics.Color.White, shape = MaterialTheme.shapes.medium) {
                        androidx.compose.foundation.Image(qr, "QR code for your authenticator app", Modifier.padding(8.dp).size(220.dp))
                    }
                    Text("Can't scan? Enter this key:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            key.chunked(4).joinToString(" "),
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    Text("Type the 6-digit code your app shows for Octavia.", textAlign = TextAlign.Center)
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                    PinDots(entry.length, 6)
                    PinPad(
                        onDigit = {
                            if (entry.length < 6) { entry += it; message = null }
                            if (entry.length == 6) {
                                if (Totp.verify(secret, entry, System.currentTimeMillis() / 1000)) {
                                    if (settings.setAuthenticator(secret)) onDone() else message = "Couldn't store the key securely on this device."
                                } else {
                                    message = "That code didn't match. Check the panel's clock is correct, then try the newest code."
                                }
                                entry = ""
                            }
                        },
                        onDelete = { entry = entry.dropLast(1) },
                        onEnter = {},
                    )
                }
            }
        },
        confirmButton = { if (step == 0) TextButton(onClick = { step = 1 }) { Text("Next") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/** Renders text as a black-on-white QR code. */
private fun qrBitmap(text: String, size: Int): androidx.compose.ui.graphics.ImageBitmap {
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(
        text, com.google.zxing.BarcodeFormat.QR_CODE, size, size,
        mapOf(com.google.zxing.EncodeHintType.MARGIN to 1),
    )
    val pixels = IntArray(size * size) { i -> if (matrix.get(i % size, i / size)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}
