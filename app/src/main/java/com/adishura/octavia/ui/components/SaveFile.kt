package com.adishura.octavia.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.Downloads

/** Saves a file to this device: save(url, name). Downloads on Android 10 and newer, otherwise it asks where. */
@Composable
fun rememberSave(): (url: String, name: String) -> Unit {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    // Kept while the "save as" screen is open, in case Android restarts Octavia behind it.
    var url by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    val place = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { to ->
        if (to != null && url.isNotEmpty()) Downloads.start(context, gh, url, name, to)
    }
    return { u, n ->
        if (Downloads.direct) Downloads.start(context, gh, u, n)
        else {
            url = u; name = n
            runCatching { place.launch(n) }.onFailure {
                Toast.makeText(context, "This device has no file picker to save with", Toast.LENGTH_LONG).show()
            }
        }
    }
}

/** "Saving Octavia.apk · 45%" with a cancel button, shown over every screen while files are being saved. */
@Composable
fun DownloadPill(modifier: Modifier = Modifier) {
    val active by Downloads.active.collectAsState()
    // The last one stays on show while the pill slides away.
    val last = remember { mutableStateOf<Downloads.Item?>(null) }
    active.firstOrNull()?.let { last.value = it }
    AnimatedVisibility(
        visible = active.isNotEmpty(),
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        val item = active.firstOrNull() ?: last.value ?: return@AnimatedVisibility
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 3.dp,
        ) {
            Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                val p = item.progress
                val colour = MaterialTheme.colorScheme.inversePrimary
                if (p == null) CircularProgressIndicator(Modifier.size(20.dp), color = colour, strokeWidth = 2.5.dp)
                else CircularProgressIndicator(progress = { p }, modifier = Modifier.size(20.dp), color = colour, strokeWidth = 2.5.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Saving ${item.name}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 180.dp),
                )
                val more = active.size - 1
                Text(
                    (if (p != null) " · ${(p * 100).toInt()}%" else "") + (if (more > 0) " · +$more more" else ""),
                    style = MaterialTheme.typography.labelLarge, maxLines = 1,
                )
                IconButton(onClick = { Downloads.cancel(item.id) }) {
                    Icon(Icons.Filled.Close, "Cancel saving ${item.name}", Modifier.size(20.dp))
                }
            }
        }
    }
}
