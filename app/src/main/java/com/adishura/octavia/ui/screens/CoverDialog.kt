package com.adishura.octavia.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.friendly
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Choose or remove the cover photo shown behind your profile on Home. Kept on this phone only. */
@Composable
fun CoverDialog(onDismiss: () -> Unit) {
    val settings = com.adishura.octavia.ui.components.LocalAppSettings.current
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            working = true; error = null
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { com.adishura.octavia.data.saveCover(resolver, uri, settings.coverFile) }
                    settings.coverChanged()
                    onDismiss()
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    error = friendly(e)
                } finally { working = false }
            }
        }
    }
    val hasCover = settings.coverStamp != 0L
    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text("Cover photo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Choose a photo from your gallery for the top of Home. Any size works: Octavia crops it " +
                        "to a wide banner (8 : 3) and shrinks it to ${com.adishura.octavia.data.COVER_W} × " +
                        "${com.adishura.octavia.data.COVER_H} pixels, about 0.3 MB. Wide landscape photos look best.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "GitHub has no cover photos, so this stays on this phone only and is removed when you sign out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (hasCover && !working) TextButton(onClick = { settings.removeCover(); onDismiss() }) {
                    Text("Remove cover photo", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !working, onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text(if (hasCover) "Choose another" else "Choose photo") }
        },
        dismissButton = { TextButton(enabled = !working, onClick = onDismiss) { Text("Cancel") } },
    )
}
