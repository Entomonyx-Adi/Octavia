package com.adishura.octavia.ui.screens

import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import kotlin.math.roundToInt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.adishura.octavia.ui.components.OctaviaIcons
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.ui.components.openUrl
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.alpha
import com.adishura.octavia.ui.components.BiometricLock
import com.adishura.octavia.data.DELETED_REPOS_URL
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onSignOut: () -> Unit) {
    val settings = LocalAppSettings.current
    val context = LocalContext.current
    var bioError by remember { mutableStateOf<String?>(null) }
    var setPin by remember { mutableStateOf(false) }
    var linkAuth by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    // Zoom is applied when the finger lifts: rescaling the whole app mid-drag would jump under the finger.
    var zoomIndex by remember(settings.zoom) { mutableFloatStateOf(ZOOM_STEPS.indexOf(settings.zoom).coerceAtLeast(0).toFloat()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).readable().padding(bottom = 24.dp)) {
            Section(OctaviaIcons.ZoomIn, "Zoom", "Bigger text and buttons, for panels.") {
                StepSlider(
                    label = "Size",
                    value = "${(ZOOM_STEPS[zoomIndex.roundToInt()] * 100).toInt()}%",
                    index = zoomIndex,
                    count = ZOOM_STEPS.size,
                    ticks = ZOOM_STEPS.map { "${(it * 100).toInt()}" },
                    onChange = { zoomIndex = it },
                    onDone = { settings.changeZoom(ZOOM_STEPS[zoomIndex.roundToInt()]) },
                )
            }
            SectionDivider()

            val canUseWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            Section(OctaviaIcons.Palette, "Colours", null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Wallpaper colours", Modifier.weight(1f).padding(end = 16.dp), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = settings.wallpaperColours && canUseWallpaper,
                        onCheckedChange = settings::changeWallpaperColours,
                        enabled = canUseWallpaper,
                    )
                }
                Note(if (canUseWallpaper) "Off uses Octavia indigo." else "Not available on this Android version.", BelowSwitch)
            }
            SectionDivider()

            Section(Icons.Outlined.Lock, "App lock", null) {
                LockRow(OctaviaIcons.LockOpen, "Off", null, settings.lockMode == LockMode.OFF) { settings.clearLock() }
                LockRow(OctaviaIcons.Dialpad, "PIN", null, settings.lockMode == LockMode.PIN) { setPin = true }
                LockRow(
                    OctaviaIcons.Shield, "Authenticator", "Stratum, Aegis or any 2FA app",
                    settings.lockMode == LockMode.AUTHENTICATOR,
                ) { linkAuth = true }
                val bioProblem = remember { BiometricLock.problem(context) }
                LockRow(
                    OctaviaIcons.Fingerprint, "Fingerprint or face",
                    bioError ?: bioProblem ?: "Your phone's screen lock works too",
                    settings.lockMode == LockMode.BIOMETRIC,
                    enabled = bioProblem == null,
                ) {
                    bioError = null
                    // Turn it on only after one successful check, so nobody locks themselves out.
                    BiometricLock.prompt(context, "Confirm to turn on biometric unlock") { ok, msg ->
                        if (ok) settings.setBiometric() else bioError = msg
                    }
                }

                if (settings.lockEnabled) {
                    Spacer(Modifier.size(12.dp))
                    var relockIndex by remember(settings.relockMinutes) {
                        mutableFloatStateOf(RELOCK_MINUTES.indexOf(settings.relockMinutes).coerceAtLeast(0).toFloat())
                    }
                    StepSlider(
                        label = "Lock again after",
                        value = relockText(RELOCK_MINUTES[relockIndex.roundToInt()]),
                        index = relockIndex,
                        count = RELOCK_MINUTES.size,
                        ticks = RELOCK_MINUTES.map { if (it == 0) "Now" else if (it == 60) "1h" else "$it" },
                        onChange = { relockIndex = it; settings.changeRelock(RELOCK_MINUTES[it.roundToInt()]) },
                        onDone = {},
                    )
                    if (settings.relockMinutes == 0) {
                        Spacer(Modifier.size(6.dp))
                        Note("Locks whenever you leave Octavia, even briefly for the file picker.")
                    }
                    when (settings.lockMode) {
                        LockMode.PIN -> LinkRow("Change PIN") { setPin = true }
                        LockMode.AUTHENTICATOR -> LinkRow("Link a different authenticator") { linkAuth = true }
                        LockMode.BIOMETRIC, LockMode.OFF -> {}
                    }
                }
            }
            SectionDivider()

            Section(Icons.Outlined.Person, "Account", null) {
                LinkRow("Deleted repositories") { openUrl(context, DELETED_REPOS_URL) }
                Text(
                    "GitHub keeps deleted repositories for 90 days. Restore them there.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { confirmSignOut = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_logout), null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(14.dp))
                    Text("Sign out", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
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

private fun relockText(min: Int) = when (min) {
    0 -> "Every time"
    60 -> "1 hour"
    else -> "$min min"
}

private val INDENT = 36.dp

/** Section: small icon + title, content indented under the title. No card outline. */
@Composable
private fun Section(icon: ImageVector, title: String, note: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.padding(start = INDENT, top = 10.dp)) {
            note?.let { Note(it); Spacer(Modifier.size(8.dp)) }
            content()
        }
    }
}

@Composable
private fun SectionDivider() = HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Room between a switch row and the note under it, so a label that wraps to two lines doesn't touch the note. */
private val BelowSwitch = Modifier.padding(top = 6.dp)

/** Slider with fixed stops, its value on the right and stop labels underneath. */
@Composable
private fun StepSlider(
    label: String,
    value: String,
    index: Float,
    count: Int,
    ticks: List<String>,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
    Slider(
        value = index,
        onValueChange = { onChange(it.roundToInt().toFloat()) },
        onValueChangeFinished = onDone,
        valueRange = 0f..(count - 1).toFloat(),
        steps = (count - 2).coerceAtLeast(0),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        ticks.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** One choice in a plain list, with a radio dot. */
@Composable
private fun LockRow(icon: ImageVector, title: String, subtitle: String?, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .selectable(selected = selected, enabled = enabled, onClick = onClick, role = Role.RadioButton)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

@Composable
private fun LinkRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.primary)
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
fun LockScreen(onUnlock: (String) -> UnlockResult, onBiometricOk: () -> Unit, onSignOut: () -> Unit) {
    val settings = LocalAppSettings.current
    if (settings.lockMode == LockMode.BIOMETRIC) return BiometricLockScreen(onBiometricOk, onSignOut)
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

/** Lock screen for fingerprint or face: opens Android's prompt straight away, with a button to try again. */
@Composable
private fun BiometricLockScreen(onOk: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    fun ask() {
        message = BiometricLock.problem(context)?.let { "$it. Sign out to get back in." }
        if (message == null) BiometricLock.prompt(context, "Use your fingerprint, face or screen lock") { ok, msg ->
            if (ok) onOk() else message = msg
        }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(250) // let the window come to the front first
        ask()
    }
    Surface(Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(24.dp)) {
                Icon(painterResource(R.drawable.ic_octavia_logo), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
                Text("Octavia is locked", style = MaterialTheme.typography.headlineSmall)
                Text(
                    message ?: "Use your fingerprint, face or screen lock",
                    color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.size(8.dp))
                FilledTonalButton(onClick = ::ask) {
                    Icon(OctaviaIcons.Fingerprint, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock")
                }
                TextButton(onClick = { confirmSignOut = true }) { Text("Can't unlock? Sign out instead") }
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
    var step by remember { mutableIntStateOf(0) }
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
