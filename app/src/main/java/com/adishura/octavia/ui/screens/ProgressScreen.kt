package com.adishura.octavia.ui.screens

import com.adishura.octavia.ui.components.transferIcon
import com.adishura.octavia.ui.components.Tag
import com.adishura.octavia.ui.components.PillSwitch
import com.adishura.octavia.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.material3.ElevatedCard
import androidx.compose.animation.core.animateFloatAsState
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

/** Uploads and downloads since Octavia was opened, laid out like Search: a switch on top, cards below. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(start: Transfers.Kind, onBack: () -> Unit) {
    val all by Transfers.items.collectAsState()
    var kind by rememberSaveable { mutableStateOf(start) }
    Scaffold(
        topBar = {
            TopBar(
                title = { Text("Progress") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).readable()) {
            PillSwitch(
                Transfers.Kind.entries.map { k ->
                    val running = all.count { it.kind == k && it.active }
                    transferTitle(k) + (if (running > 0) " · $running" else "") to painterResource(transferIcon(k))
                },
                kind.ordinal, { kind = Transfers.Kind.entries[it] }, Modifier.fillMaxWidth().padding(16.dp),
            )
            // Each side keeps its own place in the list.
            key(kind) { TransferList(kind, all.filter { it.kind == kind }) }
        }
    }
}

@Composable
private fun TransferList(kind: Transfers.Kind, items: List<Transfers.Item>) {
    val (active, finished) = items.partition { it.active }
    if (items.isEmpty()) return EmptyView(
        if (kind == Transfers.Kind.Upload) "Nothing uploaded yet.\nFiles you upload show here until Octavia closes."
        else "Nothing downloaded yet.\nFiles you save to this device show here until Octavia closes.",
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        if (active.size > 1) item(key = "total") { Total(active) }
        items(active, key = { it.id }) { TransferCard(it, Modifier.animateItem()) }
        if (finished.isNotEmpty()) item(key = "finished") {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Finished", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { Transfers.clearFinished(kind) }) { Text("Clear") }
            }
        }
        items(finished, key = { it.id }) { TransferCard(it, Modifier.animateItem()) }
    }
}

/** Everything running on this side together, in the colour of the switch's highlight. */
@Composable
private fun Total(active: List<Transfers.Item>) {
    val c = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = c.secondaryContainer, contentColor = c.onSecondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            val p = transferProgress(active)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${size(active.sumOf { it.speed })}/s", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Text("${active.size} files" + (if (p != null) " · ${(p * 100).toInt()}%" else ""), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.size(12.dp))
            Bar(p, track = c.surface)
        }
    }
}

/** Built like a repository card: where it goes, the name, then small facts at the bottom. */
@Composable
private fun TransferCard(item: Transfers.Item, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val upload = item.kind == Transfers.Kind.Upload
    ElevatedCard(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TransferBadge(item.kind, size = 22.dp, error = item.state == State.Failed)
                Spacer(Modifier.width(8.dp))
                Text(
                    item.place, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Tag(
                    when (item.state) {
                        State.Waiting -> "Waiting"
                        State.Running -> item.progress?.let { "${(it * 100).toInt()}%" } ?: "Running"
                        State.Finishing -> "Saving on GitHub"
                        State.Done -> if (upload) "Uploaded" else "Saved"
                        State.Failed -> "Failed"
                    },
                )
            }
            Spacer(Modifier.size(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Stopping an upload midway could leave it unclear whether GitHub saved it, so only downloads have this.
                if (item.active && !upload) IconButton(onClick = { Transfers.cancel(item.id) }) {
                    Icon(Icons.Filled.Close, "Cancel ${item.name}", tint = c.onSurfaceVariant)
                }
            }
            if (item.active) {
                Spacer(Modifier.size(10.dp))
                Bar(if (item.state == State.Waiting) 0f else item.progress.takeIf { item.state == State.Running })
            }
            if (item.state == State.Failed) {
                Spacer(Modifier.size(4.dp))
                Text(item.error ?: "It didn't work", style = MaterialTheme.typography.bodyMedium, color = c.error)
            } else {
                Spacer(Modifier.size(10.dp))
                Facts(item)
            }
        }
    }
}

/** Size, speed and time left in one line, like a repository's stars and forks. */
@Composable
private fun Facts(item: Transfers.Item) = Row(verticalAlignment = Alignment.CenterVertically) {
    val style = MaterialTheme.typography.labelMedium
    val running = item.state == State.Running
    val amount = when {
        running && item.total > 0 -> "${size(item.done)} of ${size(item.total)}"
        running || item.total <= 0 -> if (item.done > 0) size(item.done) else "Size unknown"
        else -> size(item.total)
    }
    Text(amount, style = style, maxLines = 1)
    val speed = when (item.state) {
        State.Running -> "${size(item.speed)}/s"
        State.Done -> "${size(item.average)}/s average"
        else -> null
    }
    if (speed != null) {
        Spacer(Modifier.width(16.dp))
        Icon(painterResource(R.drawable.ic_speed), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(speed, style = style, maxLines = 1)
    }
    item.secondsLeft?.let {
        Spacer(Modifier.width(12.dp).weight(1f))
        Text(timeLeft(it), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** null runs without an end, for when the size isn't known. */
@Composable
private fun Bar(progress: Float?, track: Color = MaterialTheme.colorScheme.secondaryContainer) {
    if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = track)
    else {
        // Glides between updates instead of jumping.
        val shown by animateFloatAsState(progress, label = "progress")
        LinearProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth(), trackColor = track)
    }
}
