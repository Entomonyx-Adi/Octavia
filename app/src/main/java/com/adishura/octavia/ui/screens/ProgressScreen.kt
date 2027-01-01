package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.Transfers
import com.adishura.octavia.data.Transfers.State
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.TopBar
import com.adishura.octavia.ui.components.TransferBadge
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.ui.components.transferProgress
import com.adishura.octavia.ui.components.transferTitle

/** "45 s left", "3 min left". Pure, so it is unit-tested. */
fun timeLeft(seconds: Long): String = when {
    seconds < 60 -> "$seconds s left"
    seconds < 3600 -> "${(seconds + 59) / 60} min left"
    else -> "${seconds / 3600} h ${seconds % 3600 / 60} min left"
}

/** All uploads or all downloads since Octavia was opened: speed and progress of each. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(kind: Transfers.Kind, onBack: () -> Unit) {
    val all by Transfers.items.collectAsState()
    val items = all.filter { it.kind == kind }
    val active = items.filter { it.active }
    Scaffold(
        topBar = {
            TopBar(
                title = { Text(transferTitle(kind)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (items.size > active.size) TextButton(onClick = { Transfers.clearFinished(kind) }) { Text("Clear finished") }
                },
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).readable()) {
            if (items.isEmpty()) EmptyView(
                if (kind == Transfers.Kind.Upload) "Nothing uploaded yet.\nFiles you upload show here until Octavia closes."
                else "Nothing downloaded yet.\nFiles you save to this device show here until Octavia closes.",
            ) else LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (active.size > 1) item(key = "total") { Total(active) }
                items(items, key = { it.id }) { TransferCard(it) }
            }
        }
    }
}

@Composable
private fun Total(active: List<Transfers.Item>) {
    val c = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
        shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("${size(active.sumOf { it.speed })}/s", style = MaterialTheme.typography.headlineMedium)
            val p = transferProgress(active)
            Text("${active.size} files" + (if (p != null) " · ${(p * 100).toInt()}%" else ""), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.size(12.dp))
            Bar(p)
        }
    }
}

@Composable
private fun TransferCard(item: Transfers.Item) {
    val c = MaterialTheme.colorScheme
    val failed = item.state == State.Failed
    Card(
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainer),
        shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TransferBadge(item.kind, error = failed)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.place, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // Stopping an upload midway could leave it unclear whether GitHub saved it, so only downloads have this.
                if (item.active && item.kind == Transfers.Kind.Download) IconButton(onClick = { Transfers.cancel(item.id) }) {
                    Icon(Icons.Filled.Close, "Cancel ${item.name}")
                }
            }
            Spacer(Modifier.size(12.dp))
            if (item.active) {
                when (item.state) {
                    State.Waiting -> Bar(0f)
                    State.Finishing -> Bar(null)
                    else -> Bar(item.progress)
                }
                Spacer(Modifier.size(8.dp))
            }
            val p = item.progress
            val (left, right) = when (item.state) {
                State.Waiting -> "Waiting…" to (if (item.total > 0) size(item.total) else "")
                State.Running -> (size(item.done) + (if (p != null) " of ${size(item.total)} · ${(p * 100).toInt()}%" else "")) to
                    ("${size(item.speed)}/s" + (item.secondsLeft?.let { " · ${timeLeft(it)}" } ?: ""))
                State.Finishing -> "Saving on GitHub…" to size(item.total)
                State.Done -> ((if (item.kind == Transfers.Kind.Upload) "Uploaded" else "Saved") + " · ${size(item.done)}") to "${size(item.average)}/s average"
                State.Failed -> (item.error ?: "Failed") to ""
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(left, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (failed) c.error else c.onSurfaceVariant)
                if (right.isNotEmpty()) Text(right, style = MaterialTheme.typography.labelLarge, color = if (item.state == State.Running) c.primary else c.onSurfaceVariant)
            }
        }
    }
}

/** null runs without an end, for when the size isn't known. */
@Composable
private fun Bar(progress: Float?) {
    if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
    else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
}
