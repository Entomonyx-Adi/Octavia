package com.adishura.octavia.ui.screens

import com.adishura.octavia.data.rawBase
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import com.adishura.octavia.ui.components.PickSourceMenu
import com.adishura.octavia.ui.components.rememberPickSource
import androidx.activity.compose.BackHandler
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.DragAndDropPermissions
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adishura.octavia.ui.upload.Phase
import com.adishura.octavia.ui.upload.Target
import com.adishura.octavia.data.Release
import com.adishura.octavia.ui.components.rememberPager
import com.adishura.octavia.ui.components.AutoLoad
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.adishura.octavia.ui.upload.UploadSheet
import com.adishura.octavia.ui.upload.UploadViewModel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.adishura.octavia.ui.components.TopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.data.ContentItem
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.HtmlView
import com.adishura.octavia.ui.components.ListRow
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.RepoStats
import com.adishura.octavia.ui.components.Tag
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.PullState
import com.adishura.octavia.ui.components.PullRefreshBox
import com.adishura.octavia.ui.components.rememberPullState
import com.adishura.octavia.ui.components.keepingLast
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RepoScreen(
    owner: String,
    name: String,
    onBack: () -> Unit,
    onUser: (String) -> Unit,
    onFile: (repo: Repo, item: ContentItem, branch: String) -> Unit,
    shared: List<Uri> = emptyList(),
    onSharedDone: () -> Unit = {},
    onRelease: (Long) -> Unit = {},
    onNewRelease: () -> Unit = {},
    onSettings: () -> Unit = {},
    onDeletedFiles: () -> Unit = {},
    onForks: () -> Unit = {},
    onCommit: (String) -> Unit = {},
    onIssue: (Int) -> Unit = {},
) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    // Arriving from "Share to Octavia" opens the Files tab so a folder can be picked.
    val pages = rememberPagerState(initialPage = if (shared.isNotEmpty()) TAB_FILES else TAB_README) { TAB_COUNT }
    // The tab the user is on; the FABs follow the settled page so they don't flicker mid-swipe.
    val tab = pages.currentPage
    fun goTo(t: Int) { scope.launch { pages.animateScrollToPage(t) } }
    var path by rememberSaveable { mutableStateOf("") }
    // null means the repository's default branch.
    var pickedBranch by rememberSaveable { mutableStateOf<String?>(null) }
    // Everything on this page reloads together on pull-to-refresh; old content stays until new arrives.
    val repoVersion by RepoEvents.version.collectAsState()
    var menu by remember { mutableStateOf(false) }
    val (repo, repoBusy) = rememberLoad("repo", owner, name, reload, repoVersion) { gh.repo(owner, name) }.keepingLast()
    val branch = pickedBranch ?: (repo as? Load.Done)?.value?.defaultBranch
    // Keyed by the picked branch (null = default branch, which GitHub uses when no ref is sent).
    val (readme, readmeBusy) = rememberLoad("readme", owner, name, pickedBranch, reload, repoVersion) { gh.readmeHtml(owner, name, pickedBranch) }.keepingLast()
    val (files, filesBusy) = rememberLoad("files", owner, name, path, pickedBranch, reload, repoVersion) {
        try { gh.contents(owner, name, path, pickedBranch) }
        catch (e: com.adishura.octavia.data.GitHubException) {
            // Git keeps no empty folders: deleting a folder's last file removes the folder too.
            if (e.code == 404 && path.isNotEmpty() && repoVersion > 0) emptyList() else throw e
        }
    }.keepingLast()
    val releaseVersion by ReleaseEvents.version.collectAsState()
    val releasePager = rememberPager<Release>("releases", owner, name, reload, releaseVersion, key = { it.id }) { gh.releases(owner, name, it) }
    val latestRelease = rememberLoad("latestRelease", owner, name, reload, releaseVersion) { gh.latestReleaseId(owner, name) }
    val refreshing = repoBusy || (tab == TAB_README && readmeBusy) || (tab == TAB_FILES && filesBusy)
    var starred by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(owner, name, reload) { starred = runCatching { gh.isStarred(owner, name) }.getOrNull() }
    val pull = rememberPullState()

    // ---- Upload ----
    val uploads: UploadViewModel = viewModel()
    val uploadState by uploads.state.collectAsState()
    val uploaded by uploads.uploadedCount.collectAsState()
    LaunchedEffect(uploaded) { if (uploaded > 0) reload++ }
    val loaded = (repo as? Load.Done)?.value
    val canUpload = loaded?.permissions?.push == true
    val resolver = context.contentResolver
    fun upload(uris: List<Uri>, perms: DragAndDropPermissions? = null) {
        val r = loaded ?: return run { perms?.release() }
        uploads.prepare(gh, resolver, Target.Folder(r.owner.login, r.name, branch ?: r.defaultBranch, path), uris, perms)
    }
    var pickMenu by remember { mutableStateOf(false) }
    val picker = rememberPickSource { uris -> upload(uris) }
    LaunchedEffect(uploadState.phase, shared) {
        // Shared files are done once their upload sheet closes.
        if (shared.isNotEmpty() && uploadState.phase == Phase.Hidden && uploaded > 0) onSharedDone()
    }
    var dragOver by remember { mutableStateOf(false) }
    val activity = context.findActivity()
    val dropTarget = remember(loaded, path, canUpload, branch) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                dragOver = false
                if (!canUpload) return false
                val e = event.toAndroidDragEvent()
                val perms = runCatching { activity?.requestDragAndDropPermissions(e) }.getOrNull()
                val clip = e.clipData
                val uris = clip?.let { c -> (0 until c.itemCount).mapNotNull { c.getItemAt(it).uri } }.orEmpty()
                if (uris.isEmpty()) { perms?.release(); return false }
                goTo(TAB_FILES)
                upload(uris, perms)
                return true
            }
            override fun onEntered(event: DragAndDropEvent) { dragOver = canUpload }
            override fun onExited(event: DragAndDropEvent) { dragOver = false }
            override fun onEnded(event: DragAndDropEvent) { dragOver = false }
        }
    }

    Scaffold(
        topBar = {
            TopBar(
                title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    starred?.let { s ->
                        IconToggleButton(checked = s, onCheckedChange = { want ->
                            starred = want
                            scope.launch {
                                runCatching { gh.setStarred(owner, name, want) }.onFailure { starred = !want }
                            }
                        }) {
                            if (s) Icon(Icons.Filled.Star, "Unstar", tint = MaterialTheme.colorScheme.primary)
                            else Icon(painterResource(R.drawable.ic_star_outline), "Star")
                        }
                    }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Open on GitHub") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_open_in_new), null) },
                            onClick = { menu = false; openUrl(context, "https://github.com/$owner/$name") },
                        )
                        (repo as? Load.Done)?.value?.let { r ->
                            DropdownMenuItem(
                                text = { Text(if (r.forks > 0) "Forks (${r.forks})" else "Forks") },
                                leadingIcon = { Icon(com.adishura.octavia.ui.components.OctaviaIcons.Fork, null) },
                                onClick = { menu = false; onForks() },
                            )
                        }
                        if (canUpload) DropdownMenuItem(
                            text = { Text("Deleted files") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_restore), null) },
                            onClick = { menu = false; onDeletedFiles() },
                        )
                        if ((repo as? Load.Done)?.value?.permissions?.admin == true) DropdownMenuItem(
                            text = { Text("Settings") },
                            leadingIcon = { Icon(Icons.Filled.Settings, null) },
                            onClick = { menu = false; onSettings() },
                        )
                    }
                },
            )
        },
    ) { pad ->
        PullRefreshBox(
            refreshing = refreshing,
            onRefresh = { reload++ },
            state = pull,
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .dragAndDropTarget(shouldStartDragAndDrop = { true }, target = dropTarget),
        ) {
            Column(Modifier.fillMaxSize().readable()) {
                LoadView(repo, { reload++ }) { r ->
                    // The header scrolls (by zero) so a pull on it also reaches the refresh box.
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        RepoHeader(r, onUser)
                    }
                    val b = branch ?: r.defaultBranch
                    // Five equal tabs when they fit (most phones and panels); scrolling tabs on narrow screens.
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val tabs: @Composable () -> Unit = {
                            TAB_TITLES.forEachIndexed { i, title -> Tab(tab == i, { goTo(i) }, text = { Text(title, maxLines = 1) }) }
                        }
                        if (maxWidth >= 400.dp) PrimaryTabRow(selectedTabIndex = tab) { tabs() }
                        else PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) { tabs() }
                    }
                    // Swipe between tabs, or tap them. Neighbouring tabs stay ready so a swipe is smooth.
                    val saved = rememberSaveableStateHolder()
                    HorizontalPager(
                        state = pages,
                        beyondViewportPageCount = 1,
                        key = { it },
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        saved.SaveableStateProvider(page) {
                            when (page) {
                                TAB_README -> ReadmeTab(r, b, readme, pull)
                                TAB_FILES -> Column(Modifier.fillMaxSize()) {
                                    if (shared.isNotEmpty() && canUpload) ShareBanner(shared.size)
                                    if (shared.isNotEmpty() && loaded != null && !canUpload) ShareBanner(-1)
                                    FilesTab(r, b, { pickedBranch = it; path = "" }, files, path, { path = it }, { reload++ }) { onFile(r, it, b) }
                                }
                                TAB_COMMITS -> CommitsTab(r, b, reload + repoVersion, { pickedBranch = it; path = "" }) { onCommit(it.sha) }
                                TAB_ISSUES -> IssuesTab(r, reload) { onIssue(it.number) }
                                else -> {
                                    val rs by releasePager.state.collectAsState()
                                    val list = rememberLazyListState()
                                    AutoLoad(list, releasePager)
                                    LazyColumn(Modifier.fillMaxSize(), state = list) {
                                        releaseItems(rs, releasePager, (latestRelease as? Load.Done)?.value) { onRelease(it.id) }
                                        item { Spacer(Modifier.size(88.dp)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (pages.settledPage == TAB_RELEASES && canUpload) {
                ExtendedFloatingActionButton(
                    onClick = onNewRelease,
                    icon = { Icon(Icons.Filled.Add, "Draft release") },
                    text = { Text("Draft release") },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
            if (pages.settledPage == TAB_FILES && canUpload && uploadState.phase == Phase.Hidden) {
                Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                    ExtendedFloatingActionButton(
                        onClick = { if (shared.isNotEmpty()) upload(shared) else pickMenu = true },
                        icon = { Icon(painterResource(R.drawable.ic_upload), if (shared.isNotEmpty()) "Upload here" else "Upload") },
                        text = { Text(if (shared.isNotEmpty()) "Upload here" else "Upload") },
                    )
                    PickSourceMenu(pickMenu, { pickMenu = false }, picker)
                }
            }
            if (dragOver) DropOverlay(path)
        }
    }
    UploadSheet(
        vm = uploads,
        onUpload = { uploads.start(gh, resolver) },
        onRetry = { uploads.retryFailed(gh, resolver) },
    )
}

@Composable
private fun ShareBanner(count: Int) {
    Surface(
        color = if (count < 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            if (count < 0) "You can't upload to this repository. Go back and pick one you own."
            else "Open the folder for your ${if (count == 1) "file" else "$count files"}, then tap Upload here.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun DropOverlay(path: String) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(12.dp)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f), MaterialTheme.shapes.extraLarge)
            .border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraLarge),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_upload), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.size(12.dp))
            Text("Drop to upload", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text("to /${path}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun RepoHeader(repo: Repo, onUser: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        TextButton(onClick = { onUser(repo.owner.login) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Avatar(repo.owner.avatarUrl, 22)
            Spacer(Modifier.width(8.dp))
            Text(repo.owner.login, style = MaterialTheme.typography.labelLarge)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(repo.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            if (repo.private) Tag("Private") else Tag("Public")
        }
        repo.description?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.size(6.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        val license = repo.license?.let { l -> l.spdx?.takeIf { it != "NOASSERTION" } ?: l.name }
        if (repo.topics.isNotEmpty() || license != null) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                license?.let { AssistChip(onClick = {}, label = { Text(it) }) }
                repo.topics.take(8).forEach { AssistChip(onClick = {}, label = { Text(it) }) }
            }
        }
        Spacer(Modifier.size(8.dp))
        RepoStats(repo)
    }
}

private const val TAB_README = 0
private const val TAB_FILES = 1
private const val TAB_COMMITS = 2
private const val TAB_ISSUES = 3
private const val TAB_RELEASES = 4
private const val TAB_COUNT = 5
private val TAB_TITLES = listOf("README", "Files", "Commits", "Issues", "Releases")

@Composable
private fun ReadmeTab(repo: Repo, branch: String, html: Load<String?>, pull: PullState) {
    LoadView(html) {
        if (it == null) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                EmptyView("This repository has no README")
            }
        } else HtmlView(
            it,
            baseUrl = rawBase(repo.fullName, branch),
            repo = repo.fullName,
            branch = branch,
            modifier = Modifier.fillMaxSize(),
            pull = pull,
        )
    }
}

@Composable
private fun FilesTab(
    repo: Repo,
    branch: String,
    onBranch: (String) -> Unit,
    items: Load<List<ContentItem>>,
    path: String,
    setPath: (String) -> Unit,
    retry: () -> Unit,
    onFile: (ContentItem) -> Unit,
) {
    BackHandler(enabled = path.isNotEmpty()) { setPath(path.substringBeforeLast('/', "")) }

    Column(Modifier.fillMaxSize()) {
        // Branch, then the folder path
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BranchChip(repo, branch, onBranch)
            TextButton(onClick = { setPath("") }) { Text(repo.name) }
            val parts = path.split('/').filter { it.isNotEmpty() }
            parts.forEachIndexed { i, part ->
                Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { setPath(parts.take(i + 1).joinToString("/")) }) { Text(part) }
            }
        }
        HorizontalDivider()
        LoadView(items, retry) { list ->
            if (list.isEmpty()) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { EmptyView("Empty folder") }
            else LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.path }) { item ->
                    val dir = item.type == "dir"
                    ListRow(
                        title = item.name,
                        subtitle = if (dir) null else size(item.size),
                        leading = {
                            Icon(
                                painterResource(if (dir) R.drawable.ic_folder else R.drawable.ic_file),
                                null,
                                tint = if (dir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = { if (dir) setPath(item.path) else onFile(item) },
                    )
                }
            }
        }
    }
}

fun size(bytes: Long): String = when {
    bytes >= 1_048_576 -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_048_576f)
    bytes >= 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}
