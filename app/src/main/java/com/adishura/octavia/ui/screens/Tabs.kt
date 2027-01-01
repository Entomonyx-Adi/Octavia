package com.adishura.octavia.ui.screens

import com.adishura.octavia.data.inboxTarget
import com.adishura.octavia.data.InboxTarget
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import com.adishura.octavia.data.MAX_QUERY
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.Box
import com.adishura.octavia.ui.components.readable
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.adishura.octavia.ui.components.TopBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.adishura.octavia.ui.components.AutoLoad
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.ListRow
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.ProgressButton
import com.adishura.octavia.ui.components.RepoCard
import com.adishura.octavia.ui.components.ago
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.rememberPager
import kotlinx.coroutines.launch

/** Compact top bar that tucks away while scrolling down, plus pull-to-refresh. Shared by every tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabScaffold(
    title: String,
    onRefresh: () -> Unit,
    actions: @Composable () -> Unit = {},
    fab: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = fab,
        topBar = {
            // The title starts where the cards' text does (20 dp).
            TopBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp)) },
                actions = { actions() },
                scroll = scroll,
            )
        },
    ) { pad ->
        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(pad),
        ) { Box(Modifier.fillMaxSize().readable()) { content() } }
    }
}

@Composable
fun HomeTab(
    onRepo: (Repo) -> Unit,
    onSettings: () -> Unit,
    onPeople: (String, Boolean) -> Unit = { _, _ -> },
    onProgress: (com.adishura.octavia.data.Transfers.Kind) -> Unit = {},
) {
    val gh = LocalGitHub.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val me = rememberLoad("me", reload) { gh.me() }
    val login = (me as? Load.Done)?.value?.login
    val chart = rememberLoad("chart", login, reload) {
        gh.contributions(login ?: throw IllegalStateException("Loading…"))
    }
    val repoVersion by RepoEvents.version.collectAsState()
    val repos = rememberLoad("recent", reload, repoVersion) { gh.myRepos(1).distinctBy { it.id }.take(8) }
    var editCover by rememberSaveable { mutableStateOf(false) }

    TabScaffold(
        title = "Octavia",
        onRefresh = { reload++ },
        actions = {
            ProgressButton(onProgress)
            IconButton(onClick = onSettings) {
                Icon(androidx.compose.material.icons.Icons.Filled.Settings, "Settings")
            }
        },
    ) {
        LoadView(me, onRetry = { reload++ }) { user ->
            if (editCover) CoverDialog(onDismiss = { editCover = false })
            LazyColumn(Modifier.fillMaxSize()) {
                profileItems(user, chart, "Recently updated", onCover = { editCover = true }, onPeople = { onPeople(user.login, it) })
                when (repos) {
                    Load.Loading -> item { Text("Loading repositories…", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    is Load.Failed -> item { Text(repos.message, Modifier.padding(20.dp)) }
                    is Load.Done -> items(repos.value, key = { it.id }) { RepoCard(it) { onRepo(it) } }
                }
                item { Spacer(Modifier.size(16.dp)) }
            }
        }
    }
}

@Composable
fun ReposTab(onRepo: (Repo) -> Unit, onNewRepo: () -> Unit) {
    val gh = LocalGitHub.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val repoVersion by RepoEvents.version.collectAsState()
    var filter by rememberSaveable { mutableStateOf("All") }
    val visibility = when (filter) { "Public" -> "public"; "Private" -> "private"; else -> "all" }
    val pager = rememberPager<Repo>("repos", visibility, reload, repoVersion, key = { it.id }) { gh.myRepos(it, visibility) }
    val state by pager.state.collectAsState()
    val shown = if (filter == "Forks") state.copy(items = state.items.filter { it.fork }) else state
    val list = rememberLazyListState()
    AutoLoad(list, pager)

    TabScaffold(
        "Repositories", { reload++ },
        fab = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = onNewRepo,
                icon = { Icon(androidx.compose.material.icons.Icons.Filled.Add, "New") },
                text = { Text("New") },
            )
        },
    ) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            item(key = "__filters") {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("All", "Public", "Private", "Forks").forEach {
                        FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
                    }
                }
            }
            pagedItems(shown, pager, { it.id }, "No repositories here") { RepoCard(it) { onRepo(it) } }
        }
    }
}

@Composable
fun StarsTab(onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val pager = rememberPager<Repo>("stars", reload, key = { it.id }) { gh.starred(it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    TabScaffold("Stars", { reload++ }) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            pagedItems(state, pager, { it.id }, "You haven't starred anything yet") { RepoCard(it) { onRepo(it) } }
        }
    }
}

@Composable
fun InboxTab(
    onRepo: (owner: String, name: String) -> Unit,
    onIssue: (owner: String, name: String, number: Int) -> Unit,
    onCommit: (owner: String, name: String, sha: String) -> Unit,
    onRelease: (owner: String, name: String, id: Long) -> Unit,
) {
    val gh = LocalGitHub.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // Opened here: their dot goes at once, without reloading the list and losing your place.
    var opened by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val scope = rememberCoroutineScope()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val pager = rememberPager<com.adishura.octavia.data.Notification>(
        "inbox", showAll, reload, key = { it.id },
    ) { gh.notifications(showAll, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)

    TabScaffold(
        "Inbox", { reload++ },
        actions = {
            IconButton(onClick = { 
                scope.launch {
                    try { gh.markAllRead(); reload++ }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) {
                        android.widget.Toast.makeText(context, "Couldn't mark all as read. ${com.adishura.octavia.data.friendly(e)}", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }) {
                Icon(painterResource(R.drawable.ic_done_all), "Mark all as read")
            }
        },
    ) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            item(key = "__filters") {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !showAll, onClick = { showAll = false }, label = { Text("Unread") })
                    FilterChip(selected = showAll, onClick = { showAll = true }, label = { Text("All") })
                }
            }
            pagedItems(state, pager, { it.id }, "All caught up") { n ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = if (n.unread && n.id !in opened) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.padding(start = 10.dp).size(8.dp),
                    ) {}
                    Column(Modifier.weight(1f)) {
                        ListRow(
                            title = n.subject.title,
                            subtitle = "${n.repository.fullName} · ${n.subject.type} · ${n.reason.replace('_', ' ')} · ${ago(n.updatedAt)}",
                            leading = { Avatar(n.repository.owner.avatarUrl, 36) },
                            onClick = {
                                if (n.unread) scope.launch {
                                    runCatching { gh.markRead(n.id) }.onSuccess { opened = ArrayList(opened + n.id) }
                                }
                                val owner = n.repository.owner.login
                                val name = n.repository.name
                                when (val to = inboxTarget(n.subject.url)) {
                                    is InboxTarget.Conversation -> onIssue(owner, name, to.number)
                                    is InboxTarget.OneCommit -> onCommit(owner, name, to.sha)
                                    is InboxTarget.OneRelease -> onRelease(owner, name, to.id)
                                    InboxTarget.Repository -> onRepo(owner, name)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchTab(onRepo: (Repo) -> Unit, onUser: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var reload by rememberSaveable { mutableIntStateOf(0) }

    TabScaffold("Search", { reload++ }) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(MAX_QUERY) },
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
            SearchModeSwitch(mode, { mode = it }, Modifier.fillMaxWidth().padding(16.dp))
            when {
                query.isBlank() -> EmptyView("Type something and press search")
                mode == 0 -> RepoResults(query, reload, onRepo)
                else -> UserResults(query, reload, onUser)
            }
        }
    }
}

// GitHub search stops at 1,000 results = 20 pages of 50.
@Composable
private fun RepoResults(query: String, reload: Int, onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    val pager = rememberPager<Repo>("searchRepos", query, reload, maxPages = 20, key = { it.id }) { gh.searchRepos(query, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    LazyColumn(Modifier.fillMaxSize(), state = list) {
        pagedItems(state, pager, { it.id }, "No repositories found") { RepoCard(it) { onRepo(it) } }
    }
}

@Composable
private fun UserResults(query: String, reload: Int, onUser: (String) -> Unit) {
    val gh = LocalGitHub.current
    val pager = rememberPager<com.adishura.octavia.data.Owner>(
        "searchUsers", query, reload, maxPages = 20, key = { it.login },
    ) { gh.searchUsers(query, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    LazyColumn(Modifier.fillMaxSize(), state = list) {
        pagedItems(state, pager, { it.login }, "No people found") { u ->
            ListRow(u.login, u.type, leading = { Avatar(u.avatarUrl, 40) }) { onUser(u.login) }
        }
    }
}

/**
 * Repositories / People: one pill with a tinted highlight that slides to the chosen side.
 * Icons and labels only, no check marks or dividers.
 */
@Composable
private fun SearchModeSwitch(mode: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(
        "Repositories" to androidx.compose.ui.res.painterResource(com.adishura.octavia.R.drawable.ic_repo),
        "People" to androidx.compose.ui.graphics.vector.rememberVectorPainter(com.adishura.octavia.ui.components.OctaviaIcons.People),
    )
    val slide by androidx.compose.animation.core.animateFloatAsState(
        mode.toFloat(),
        androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 500f),
        label = "switch",
    )
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier
            .height(52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        val half = maxWidth / 2
        // The highlight, under the labels.
        Box(
            Modifier
                .offset(x = half * slide)
                .width(half)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, (label, icon) ->
                val on = mode == i
                val tint by androidx.compose.animation.animateColorAsState(
                    if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "tint",
                )
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(selected = on, role = androidx.compose.ui.semantics.Role.RadioButton) { onChange(i) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(label, color = tint, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
