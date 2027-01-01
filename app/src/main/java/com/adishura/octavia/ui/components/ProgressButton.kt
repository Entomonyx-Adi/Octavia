package com.adishura.octavia.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.Transfers
import com.adishura.octavia.ui.screens.size

fun transferIcon(kind: Transfers.Kind) = if (kind == Transfers.Kind.Upload) R.drawable.ic_upload_arrow else R.drawable.ic_download
fun transferTitle(kind: Transfers.Kind) = if (kind == Transfers.Kind.Upload) "Uploads" else "Downloads"

/** "2 running · 3.1 MB/s", or what happened last. */
fun transferSummary(items: List<Transfers.Item>): String {
    val active = items.filter { it.active }
    val failed = items.count { it.state == Transfers.State.Failed }
    return when {
        active.isNotEmpty() -> "${active.size} running · ${size(active.sumOf { it.speed })}/s"
        failed > 0 -> "$failed failed"
        items.isNotEmpty() -> "${items.size} finished"
        else -> "Nothing yet"
    }
}

/** Progress of all [items] together, or null while a size isn't known. */
fun transferProgress(items: List<Transfers.Item>): Float? =
    if (items.isEmpty() || items.any { it.total <= 0 }) null
    else (items.sumOf { it.done }.toDouble() / items.sumOf { it.total }).toFloat().coerceIn(0f, 1f)

@Composable
fun TransferBadge(kind: Transfers.Kind, modifier: Modifier = Modifier, size: Dp = 40.dp, error: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape, modifier = modifier.size(size),
        color = if (error) c.errorContainer else c.secondaryContainer,
        contentColor = if (error) c.onErrorContainer else c.onSecondaryContainer,
    ) { Box(contentAlignment = Alignment.Center) { Icon(painterResource(transferIcon(kind)), null, Modifier.size(size * 0.6f)) } }
}

/** Up and down arrows with a ring while anything runs. Opens a menu leading to Uploads and Downloads. */
@Composable
fun ProgressButton(onOpen: (Transfers.Kind) -> Unit) {
    val items by Transfers.items.collectAsState()
    var menu by remember { mutableStateOf(false) }
    val active = items.filter { it.active }
    Box {
        IconButton(onClick = { menu = true }) {
            Icon(painterResource(R.drawable.ic_progress), "Progress", Modifier.size(if (active.isEmpty()) 24.dp else 20.dp))
            if (active.isNotEmpty()) {
                val p = transferProgress(active)
                if (p == null) CircularProgressIndicator(Modifier.size(34.dp), strokeWidth = 2.5.dp)
                else CircularProgressIndicator(progress = { p }, modifier = Modifier.size(34.dp), strokeWidth = 2.5.dp)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
            Transfers.Kind.entries.forEach { kind ->
                DropdownMenuItem(
                    leadingIcon = { TransferBadge(kind) },
                    text = {
                        Column(Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 12.dp)) {
                            Text(transferTitle(kind), style = MaterialTheme.typography.titleMedium)
                            Text(
                                transferSummary(items.filter { it.kind == kind }),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = { menu = false; onOpen(kind) },
                )
            }
        }
    }
}
