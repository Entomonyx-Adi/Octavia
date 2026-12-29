package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.WEB
import com.adishura.octavia.ui.components.HtmlView
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.ago
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.ui.components.rememberLoad

/** One commit: its full message and the files it changed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommitScreen(owner: String, name: String, sha: String, onBack: () -> Unit) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val commit = rememberLoad("commit", owner, name, sha, reload) { gh.commit(owner, name, sha) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(sha.take(7), fontFamily = FontFamily.Monospace) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                IconButton(onClick = { openUrl(context, "$WEB/$owner/$name/commit/$sha") }) {
                    Icon(painterResource(R.drawable.ic_open_in_new), "Open on GitHub")
                }
            },
        )
    }) { pad ->
        LoadView(commit, { reload++ }) { c ->
            LazyColumn(Modifier.fillMaxSize().padding(pad).readable()) {
                item {
                    Column(Modifier.padding(16.dp)) {
                        Text(c.title.ifBlank { "(no message)" }, style = MaterialTheme.typography.titleLarge)
                        c.commit.message.substringAfter('\n', "").trim().takeIf { it.isNotEmpty() }?.let {
                            Spacer(Modifier.size(8.dp))
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.size(10.dp))
                        Text(
                            "${c.who} · ${ago(c.commit.author.date)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        c.stats?.let {
                            Spacer(Modifier.size(4.dp))
                            Text(
                                "${c.files.size} ${if (c.files.size == 1) "file" else "files"} changed · +${it.additions} −${it.deletions}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider()
                }
                items(c.files, key = { it.filename }) { f ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val (letter, colour) = when (f.status) {
                            "added" -> "A" to Color(0xFF2DA44E)
                            "removed", "deleted" -> "D" to Color(0xFFCF222E)
                            "renamed" -> "R" to Color(0xFF0969DA)
                            else -> "M" to Color(0xFFBF8700)
                        }
                        Text(letter, color = colour, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.width(12.dp))
                        Text(f.filename, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        if (f.additions + f.deletions > 0) Text(
                            "+${f.additions} −${f.deletions}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** An issue or pull request with its whole conversation. Read-only; reply on the website. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueScreen(owner: String, name: String, number: Int, onBack: () -> Unit) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val issue = rememberLoad("issue", owner, name, number, reload) { gh.issue(owner, name, number) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("#$number") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                IconButton(onClick = {
                    val i = (issue as? com.adishura.octavia.ui.components.Load.Done)?.value
                    openUrl(context, i?.htmlUrl?.takeIf { it.isNotBlank() } ?: "$WEB/$owner/$name/issues/$number")
                }) { Icon(painterResource(R.drawable.ic_open_in_new), "Reply on GitHub") }
            },
        )
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).readable()) {
            LoadView(issue, { reload++ }) { i ->
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(i.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.size(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IssueStateDot(i)
                        Spacer(Modifier.width(8.dp))
                        val state = when {
                            i.merged -> "Merged"
                            i.state == "open" -> "Open"
                            else -> "Closed"
                        }
                        Text(
                            "$state · ${if (i.isPull) "pull request" else "issue"} by ${i.who}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider()
                // Loaded once the issue is here, so the issue isn't fetched twice.
                val conversation = rememberLoad("conversation", owner, name, number, reload) {
                    gh.conversationHtml(owner, name, i)
                }
                LoadView(conversation, { reload++ }) { html ->
                    HtmlView(html, baseUrl = "$WEB/$owner/$name/", modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}
