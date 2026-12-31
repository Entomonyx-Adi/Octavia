package com.adishura.octavia.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.AppSettings
import com.adishura.octavia.data.GuardResult
import com.adishura.octavia.ui.screens.PinDots
import com.adishura.octavia.ui.screens.PinPad

/**
 * Asks for an authenticator code before a major action, when "Confirm major actions" is on.
 *
 *     val guard = rememberGuard()
 *     guard.confirm("Delete Octavia") { act(...) }
 *     GuardPrompt(guard)
 */
class GuardState(private val settings: AppSettings, private val context: android.content.Context) {
    /** Waiting for a typed code (CODE, or BOTH after the fingerprint). */
    var pending by mutableStateOf<Pending?>(null)
        private set
    /** Shown when the fingerprint check fails or isn't available. */
    var problem by mutableStateOf<String?>(null)

    class Pending(val what: String, val action: () -> Unit)

    /** Runs [action] now if nothing is needed, otherwise after the chosen confirmation. */
    fun confirm(what: String, action: () -> Unit) {
        if (settings.guardPasses()) { action(); return }
        val method = settings.guardMethod
        if (!method.usesBiometric) { pending = Pending(what, action); return }
        BiometricLock.problem(context)?.let { problem = "Fingerprint isn't available: $it"; return }
        BiometricLock.prompt(context, what, title = "Confirm it's you") { ok, msg ->
            when {
                !ok -> if (msg != null) problem = msg
                method.usesCode -> pending = Pending(what, action)
                else -> { settings.markGuardPassed(); action() }
            }
        }
    }

    internal fun done() { pending = null }
}

@Composable
fun rememberGuard(): GuardState {
    val settings = LocalAppSettings.current
    val context = LocalContext.current
    return remember(settings, context) { GuardState(settings, context) }
}

@Composable
fun GuardPrompt(state: GuardState) {
    state.problem?.let { msg ->
        AlertDialog(
            onDismissRequest = { state.problem = null },
            title = { Text("Not confirmed") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { state.problem = null }) { Text("OK") } },
        )
    }
    val p = state.pending ?: return
    CodePrompt(
        title = "Confirm with your authenticator",
        what = p.what,
        onCancel = { state.done() },
        onOk = { state.done(); p.action() },
    )
}

/** Code entry shared by major actions and by Settings (turning the feature off, new backup codes). */
@Composable
fun CodePrompt(title: String, what: String, onCancel: () -> Unit, onOk: () -> Unit) {
    val settings = LocalAppSettings.current
    val context = LocalContext.current
    var entry by remember { mutableStateOf("") }
    var backup by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun check(code: String) {
        when (val r = settings.checkGuard(code)) {
            GuardResult.Ok -> onOk()
            is GuardResult.UsedBackup -> {
                val note = if (r.left == 0) "That was your last backup code. Make new ones in Settings."
                else "Backup code used. ${r.left} left."
                android.widget.Toast.makeText(context, note, android.widget.Toast.LENGTH_LONG).show()
                onOk()
            }
            GuardResult.Wrong -> message = if (backup) "That backup code isn't valid or was already used."
                else "That code didn't match. Try the newest code, and check the phone's clock is set automatically."
            GuardResult.Used -> message = "That code was just used. Wait for the next one, then type it."
            is GuardResult.Wait -> message = "Too many wrong codes. Try again in ${r.seconds} seconds."
        }
        entry = ""
    }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                Text(what, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                Text(
                    if (backup) "Type one of the backup codes you saved. Each works once."
                    else "Type the 6-digit code your authenticator shows for Octavia.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                if (backup) {
                    OutlinedTextField(
                        entry, { entry = it; message = null }, singleLine = true,
                        placeholder = { Text("xxxx-xxxx") },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    PinDots(entry.length, 6)
                    PinPad(
                        onDigit = {
                            if (entry.length < 6) { entry += it; message = null }
                            if (entry.length == 6) check(entry)
                        },
                        onDelete = { entry = entry.dropLast(1) },
                        onEnter = {},
                    )
                }
                TextButton(onClick = { backup = !backup; entry = ""; message = null }) {
                    Text(if (backup) "Use authenticator code" else "Use a backup code")
                }
            }
        },
        confirmButton = { if (backup) TextButton(onClick = { check(entry) }, enabled = entry.isNotBlank()) { Text("Confirm") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
