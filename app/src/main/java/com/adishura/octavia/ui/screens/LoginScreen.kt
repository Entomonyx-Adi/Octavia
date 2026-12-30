package com.adishura.octavia.ui.screens

import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.DeviceCode
import com.adishura.octavia.data.DeviceLogin
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.data.GitHub
import com.adishura.octavia.data.friendly
import com.adishura.octavia.ui.components.openUrl
import kotlinx.coroutines.launch

private const val TOKEN_URL =
    "https://github.com/settings/tokens/new?description=Octavia&scopes=repo,notifications,read:user"

@Composable
fun LoginScreen(expired: Boolean = false, onSignedIn: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(if (expired) "Your session expired. Sign in again." else null) }
    // Device sign-in: the code being shown, and the job waiting for approval.
    var device by remember { mutableStateOf<DeviceCode?>(null) }
    var deviceJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var useToken by rememberSaveable { mutableStateOf(!DeviceLogin.available) }
    val clipboard = LocalClipboardManager.current

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .readable()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.size(48.dp))
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(120.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_octavia_logo),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(8.dp),
                )
            }
            Spacer(Modifier.size(24.dp))
            Text("Octavia", style = MaterialTheme.typography.displaySmall)
            Text(
                "A Material You client for GitHub",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            /** Checks a token works, then signs in with it. Used by both ways of signing in. */
            suspend fun finish(t: String) {
                GitHub(t).me()
                onSignedIn(t)
            }
            fun signIn() {
                if (token.isBlank() || busy) return
                busy = true
                scope.launch {
                    try {
                        finish(token)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        error = friendly(e)
                    } finally {
                        busy = false
                    }
                }
            }
            fun startDevice() {
                if (busy) return
                error = null; busy = true
                deviceJob = scope.launch {
                    try {
                        val code = DeviceLogin.start()
                        device = code
                        // Like GitHub's own tools: copy the code so it only has to be pasted.
                        clipboard.setText(AnnotatedString(code.userCode))
                        finish(DeviceLogin.waitForToken(code))
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        error = friendly(e)
                    } finally {
                        busy = false; device = null
                    }
                }
            }
            Spacer(Modifier.size(36.dp))
            val code = device
            if (code != null) {
                // Waiting for approval on github.com.
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Enter this code on GitHub", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.size(12.dp))
                        Text(
                            code.userCode,
                            style = MaterialTheme.typography.displaySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { contentDescription = "Code " + code.userCode.toCharArray().joinToString(" ") },
                        )
                        Text("Copied, so you can paste it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.size(16.dp))
                        Button(onClick = { openUrl(context, DeviceLogin.safePage(code.verificationUri)) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Open GitHub")
                        }
                        TextButton(onClick = { clipboard.setText(AnnotatedString(code.userCode)) }) { Text("Copy code again") }
                        Spacer(Modifier.size(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.size(10.dp))
                            Text("Waiting for you to approve on GitHub", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { deviceJob?.cancel(); deviceJob = null; device = null; busy = false }) { Text("Cancel") }
                    }
                }
            } else {
                if (DeviceLogin.available) {
                    Button(
                        onClick = ::startDevice,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) {
                        if (busy && !useToken) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text("Sign in with GitHub")
                    }
                    if (error != null && !useToken) {
                        Spacer(Modifier.size(8.dp))
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.size(8.dp))
                    TextButton(onClick = { useToken = !useToken; error = null }) {
                        Text(if (useToken) "Hide token sign-in" else "Use a personal access token instead")
                    }
                }
                if (useToken || !DeviceLogin.available) {
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it.trim(); error = null },
                        label = { Text("Personal access token") },
                        singleLine = true,
                        isError = error != null,
                        supportingText = { Text(error ?: "Needs scopes: repo, notifications, read:user") },
                        visualTransformation = PasswordVisualTransformation(),
                        // The keyboard's Done key signs in too.
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { signIn() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.size(12.dp))
                    val tokenFirst = !DeviceLogin.available
                    if (tokenFirst) Button(
                        onClick = ::signIn,
                        enabled = token.isNotBlank() && !busy,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text("Sign in")
                    } else FilledTonalButton(
                        onClick = ::signIn,
                        enabled = token.isNotBlank() && !busy,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text("Sign in with token")
                    }
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(
                        onClick = { openUrl(context, TOKEN_URL) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Create a token on GitHub") }
                }
            }
            Spacer(Modifier.size(16.dp))
            Text(
                if (DeviceLogin.available) "You sign in on github.com, so Octavia never sees your password. Its token stays on this device and is only sent to GitHub."
                else "Your token stays on this device and is only sent to api.github.com.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
