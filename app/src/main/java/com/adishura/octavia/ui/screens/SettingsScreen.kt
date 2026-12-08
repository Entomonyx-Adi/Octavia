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
import com.adishura.octavia.data.pinProblem
import com.adishura.octavia.ui.components.LocalAppSettings
import com.adishura.octavia.ui.components.readable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onSignOut: () -> Unit) {
    val settings = LocalAppSettings.current
    var setPin by remember { mutableStateOf(false) }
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
                "Asks for a PIN when Octavia opens, or returns after 2 minutes away. Useful on a shared classroom panel.",
            ) {
                if (settings.lockEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { setPin = true }) { Text("Change PIN") }
                        TextButton(onClick = settings::clearPin) { Text("Turn off") }
                    }
                } else {
                    FilledTonalButton(onClick = { setPin = true }) { Text("Set a PIN") }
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
fun PinDots(count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        repeat(maxOf(4, count)) { i ->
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
fun LockScreen(onUnlock: (String) -> Boolean) {
    var entry by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    painterResource(R.drawable.ic_octavia_logo), null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp),
                )
                Text("Octavia is locked", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (wrong) "Wrong PIN. Try again." else "Enter your PIN",
                    color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PinDots(entry.length)
                PinPad(
                    onDigit = { if (entry.length < 8) { entry += it; wrong = false } },
                    onDelete = { entry = entry.dropLast(1) },
                    onEnter = { if (!onUnlock(entry)) { wrong = true; entry = "" } },
                )
            }
        }
    }
}
