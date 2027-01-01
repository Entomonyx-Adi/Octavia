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
import androidx.compose.foundation.layout.heightIn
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
import com.adishura.octavia.data.Transfers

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

/** "Saving Octavia.apk · 45%", shown over every screen while files are on their way. Tap it for the speed. */
@Composable
fun TransferPill(visible: Boolean, onOpen: (Transfers.Kind) -> Unit, modifier: Modifier = Modifier) {
    val items by Transfers.items.collectAsState()
    val active = items.filter { it.active }
    // What is moving now comes before what waits.
    val first = active.firstOrNull { it.state != Transfers.State.Waiting } ?: active.firstOrNull()
    // The last one stays on show while the pill slides away.
    val last = remember { mutableStateOf<Transfers.Item?>(null) }
    first?.let { last.value = it }
    AnimatedVisibility(
        visible = visible && first != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        val item = first ?: last.value ?: return@AnimatedVisibility
        val download = item.kind == Transfers.Kind.Download
        Surface(
            onClick = { onOpen(item.kind) },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 3.dp,
        ) {
            Row(Modifier.heightIn(min = 48.dp).padding(start = 16.dp, end = if (download) 0.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
                val p = item.progress.takeIf { item.state != Transfers.State.Finishing }
                val colour = MaterialTheme.colorScheme.inversePrimary
                if (p == null) CircularProgressIndicator(Modifier.size(20.dp), color = colour, strokeWidth = 2.5.dp)
                else CircularProgressIndicator(progress = { p }, modifier = Modifier.size(20.dp), color = colour, strokeWidth = 2.5.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    (if (download) "Saving " else "Uploading ") + item.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 180.dp),
                )
                val more = active.size - 1
                Text(
                    (if (p != null) " · ${(p * 100).toInt()}%" else "") + (if (more > 0) " · +$more more" else ""),
                    style = MaterialTheme.typography.labelLarge, maxLines = 1,
                )
                if (download) IconButton(onClick = { Transfers.cancel(item.id) }) {
                    Icon(Icons.Filled.Close, "Cancel saving ${item.name}", Modifier.size(20.dp))
                }
            }
        }
    }
}
