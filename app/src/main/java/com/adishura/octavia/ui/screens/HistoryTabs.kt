package com.adishura.octavia.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.Commit
import com.adishura.octavia.data.Issue
import com.adishura.octavia.data.PER_PAGE
import com.adishura.octavia.data.Repo
import com.adishura.octavia.data.labelColour
import com.adishura.octavia.ui.components.AutoLoad
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.OctaviaIcons
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.ago
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.rememberPager

/** The branch in use, with a menu of all branches. Files, README and Commits follow it. */
@Composable
fun BranchChip(repo: Repo, branch: String, onBranch: (String) -> Unit) {
    val gh = LocalGitHub.current
    var open by remember { mutableStateOf(false) }
    // Loaded only once the menu is opened; four pages covers 200 branches.
    val branches = if (open) rememberLoad("branches", repo.fullName) {
        val all = ArrayList<String>()
        for (p in 1..4) {
            val got = gh.branches(repo.owner.login, repo.name, p)
            all += got.map { it.name }
            if (got.size < PER_PAGE) break
        }
        all
    } else null
    Box {
        Row(
            Modifier
                .clip(MaterialTheme.shapes.small)
                .clickable(onClickLabel = "Change branch") { open = true }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(OctaviaIcons.Fork, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(branch, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(" ▾", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            when (branches) {
                is Load.Done -> branches.value.forEach { b ->
                    DropdownMenuItem(
                        text = { Text(if (b == repo.defaultBranch) "$b  (default)" else b) },
                        onClick = { open = false; onBranch(b) },
                    )
                }
                is Load.Failed -> DropdownMenuItem(text = { Text(branches.message) }, onClick = { open = false })
                else -> DropdownMenuItem(text = { Text("Loading branches…") }, onClick = {}, enabled = false)
            }
        }
    }
}

/** Recent commits on [branch], newest first. */
@Composable
fun CommitsTab(repo: Repo, branch: String, reload: Int, onBranch: (String) -> Unit, onCommit: (Commit) -> Unit) {
    val gh = LocalGitHub.current
    val pager = rememberPager<Commit>("commits", repo.fullName, branch, reload, key = { it.sha }) {
        gh.commits(repo.owner.login, repo.name, branch, it)
    }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BranchChip(repo, branch, onBranch)
        }
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            pagedItems(state, pager, { it.sha }, "No commits yet") { c -> CommitRow(c) { onCommit(c) } }
        }
    }
}

@Composable
private fun CommitRow(c: Commit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        c.author?.avatarUrl?.takeIf { it.isNotBlank() }?.let { Avatar(it, 32) } ?: Spacer(Modifier.size(32.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(c.title.ifBlank { "(no message)" }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${c.who} · ${ago(c.commit.author.date)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(c.short, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Issues or pull requests, open or closed. Read-only: tap one to read the conversation. */
@Composable
fun IssuesTab(repo: Repo, reload: Int, onIssue: (Issue) -> Unit) {
    val gh = LocalGitHub.current
    var pulls by rememberSaveable { mutableStateOf(false) }
    var open by rememberSaveable { mutableStateOf(true) }
    val pager = rememberPager<Issue>("issues", repo.fullName, pulls, open, reload, key = { it.number }) {
        gh.issues(repo.owner.login, repo.name, pulls, open, it)
    }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = !pulls, onClick = { pulls = false }, label = { Text("Issues") })
            FilterChip(selected = pulls, onClick = { pulls = true }, label = { Text("Pull requests") })
            Spacer(Modifier.weight(1f))
            FilterChip(selected = open, onClick = { open = !open }, label = { Text(if (open) "Open" else "Closed") })
        }
        HorizontalDivider()
        val empty = when {
            pulls && open -> "No open pull requests"
            pulls -> "No closed pull requests"
            open -> "No open issues"
            else -> "No closed issues"
        }
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            pagedItems(state, pager, { it.number }, empty) { i -> IssueRow(i) { onIssue(i) } }
        }
    }
}

@Composable
fun IssueStateDot(issue: Issue) {
    val c = MaterialTheme.colorScheme
    val colour = when {
        issue.merged -> Color(0xFF8957E5)
        issue.state == "open" -> Color(0xFF2DA44E)
        else -> c.outline
    }
    Box(Modifier.size(10.dp).clip(CircleShape).background(colour))
}

@Composable
private fun IssueRow(i: Issue, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IssueStateDot(i)
            Spacer(Modifier.width(10.dp))
            Text(i.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.size(2.dp))
        val meta = buildString {
            append("#").append(i.number).append(" · ").append(i.who).append(" · ").append(ago(i.updatedAt.ifBlank { i.createdAt }))
            if (i.comments > 0) append(" · ").append(i.comments).append(if (i.comments == 1) " comment" else " comments")
        }
        Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp))
        if (i.labels.isNotEmpty()) Row(
            Modifier.padding(start = 20.dp, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            i.labels.take(4).forEach { l ->
                val (bg, fg) = labelColour(l.color)
                Text(
                    l.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(fg),
                    maxLines = 1,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(Color(bg))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}
