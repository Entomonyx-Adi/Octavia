package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.ListRow
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.RepoCard
import com.adishura.octavia.ui.components.ago
import com.adishura.octavia.ui.components.rememberLoad
import kotlinx.coroutines.launch

/** Large collapsing top app bar + pull-to-refresh, shared by every tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabScaffold(
    title: String,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            LargeTopAppBar(
                title = { Text(title) },
                actions = { actions() },
                scrollBehavior = scroll,
            )
        },
    ) { pad ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(pad),
        ) { content() }
    }
}

@Composable
fun HomeTab(onRepo: (Repo) -> Unit, onSignOut: () -> Unit) {
    val gh = LocalGitHub.current
    var reload by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val me = rememberLoad(reload) { gh.me() }
    val login = (me as? Load.Done)?.value?.login
    val chart = rememberLoad(login, reload) { gh.contributions(login ?: error("…")) }
    val repos = rememberLoad(reload) { gh.myRepos().take(8) }

    TabScaffold(
        title = "Octavia",
        refreshing = false,
        onRefresh = { reload++ },
        actions = {
            IconButton(onClick = { confirm = true }) {
                Icon(painterResource(R.drawable.ic_logout), "Sign out")
            }
        },
    ) {
        LoadView(me, onRetry = { reload++ }) { user ->
            LazyColumn(Modifier.fillMaxSize()) {
                profileItems(user, chart, repos, "Recently updated", onRepo)
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Sign out?") },
            text = { Text("Your token will be removed from this device.") },
            confirmButton = { TextButton(onClick = onSignOut) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun ReposTab(onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    var reload by remember { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf("All") }
    val repos = rememberLoad(reload) { gh.myRepos() }
    TabScaffold("Repositories", false, { reload++ }) {
        LoadView(repos, { reload++ }) { all ->
            val shown = when (filter) {
                "Public" -> all.filter { !it.private }
                "Private" -> all.filter { it.private }
                "Forks" -> all.filter { it.fork }
                else -> all
            }
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Public", "Private", "Forks").forEach {
                            FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
                        }
                    }
                }
                if (shown.isEmpty()) item { EmptyView("No repositories here") }
                items(shown, key = { it.id }) { RepoCard(it) { onRepo(it) } }
                item { Spacer(Modifier.size(12.dp)) }
            }
        }
    }
}

@Composable
fun StarsTab(onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    var reload by remember { mutableIntStateOf(0) }
    val repos = rememberLoad(reload) { gh.starred() }
    TabScaffold("Stars", false, { reload++ }) {
        LoadView(repos, { reload++ }) { list ->
            if (list.isEmpty()) EmptyView("You haven't starred anything yet")
            else LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.id }) { RepoCard(it) { onRepo(it) } }
                item { Spacer(Modifier.size(12.dp)) }
            }
        }
    }
}

@Composable
fun InboxTab(onRepo: (owner: String, name: String) -> Unit) {
    val gh = LocalGitHub.current
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val list = rememberLoad(reload, showAll) { gh.notifications(showAll) }
    TabScaffold(
        "Inbox", false, { reload++ },
        actions = {
            IconButton(onClick = { scope.launch { runCatching { gh.markAllRead() }; reload++ } }) {
                Icon(painterResource(R.drawable.ic_done_all), "Mark all as read")
            }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showAll, onClick = { showAll = false }, label = { Text("Unread") })
                FilterChip(selected = showAll, onClick = { showAll = true }, label = { Text("All") })
            }
            LoadView(list, { reload++ }) { items ->
                if (items.isEmpty()) EmptyView("All caught up")
                else LazyColumn(Modifier.fillMaxSize()) {
                    items(items, key = { it.id }) { n ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = if (n.unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                modifier = Modifier.padding(start = 10.dp).size(8.dp),
                            ) {}
                            Column(Modifier.weight(1f)) {
                                ListRow(
                                    title = n.subject.title,
                                    subtitle = "${n.repository.fullName} · ${n.subject.type} · ${n.reason.replace('_', ' ')} · ${ago(n.updatedAt)}",
                                    leading = { Avatar(n.repository.owner.avatarUrl, 36) },
                                    onClick = {
                                        scope.launch { runCatching { gh.markRead(n.id) } }
                                        onRepo(n.repository.owner.login, n.repository.name)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchTab(onRepo: (Repo) -> Unit, onUser: (String) -> Unit) {
    val gh = LocalGitHub.current
    var text by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val repos = rememberLoad(query, mode) { if (query.isBlank() || mode != 0) null else gh.searchRepos(query) }
    val users = rememberLoad(query, mode) { if (query.isBlank() || mode != 1) null else gh.searchUsers(query) }

    TabScaffold("Search", false, { query = text.trim() }) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(if (mode == 0) "Search repositories" else "Search people") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (text.isNotEmpty()) IconButton(onClick = { text = ""; query = "" }) { Icon(Icons.Filled.Clear, "Clear") }
                },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { query = text.trim() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(16.dp)) {
                listOf("Repositories", "People").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = mode == i,
                        onClick = { mode = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label) }
                }
            }
            when {
                query.isBlank() -> EmptyView("Type something and press search")
                mode == 0 -> LoadView(repos) { res ->
                    val items = res?.items.orEmpty()
                    if (items.isEmpty()) EmptyView("No repositories found")
                    else LazyColumn(Modifier.fillMaxSize()) {
                        item { Count(res?.totalCount ?: 0) }
                        items(items, key = { it.id }) { RepoCard(it) { onRepo(it) } }
                    }
                }
                else -> LoadView(users) { res ->
                    val items = res?.items.orEmpty()
                    if (items.isEmpty()) EmptyView("No people found")
                    else LazyColumn(Modifier.fillMaxSize()) {
                        item { Count(res?.totalCount ?: 0) }
                        items(items, key = { it.login }) { u ->
                            ListRow(u.login, u.type, leading = { Avatar(u.avatarUrl, 40) }) { onUser(u.login) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Count(n: Int) {
    Text(
        "${"%,d".format(n)} results",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
    )
}
