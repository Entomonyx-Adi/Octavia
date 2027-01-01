package com.adishura.octavia.ui.screens

import com.adishura.octavia.ui.upload.attachFiles
import com.adishura.octavia.data.MAX_ASSET_BYTES
import com.adishura.octavia.data.describe
import com.adishura.octavia.data.LocalFile
import androidx.compose.material3.FilledTonalButton
import android.widget.Toast
import com.adishura.octavia.ui.components.rememberSave
import com.adishura.octavia.ui.components.GuardPrompt
import com.adishura.octavia.ui.components.rememberGuard
import com.adishura.octavia.data.MAX_IMPORTED_TITLE
import com.adishura.octavia.data.MAX_TITLE
import com.adishura.octavia.data.MAX_REF
import com.adishura.octavia.data.MAX_NOTES
import com.adishura.octavia.ui.components.PickSourceMenu
import com.adishura.octavia.ui.components.rememberPickSource
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.adishura.octavia.ui.components.TopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adishura.octavia.R
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.data.Asset
import com.adishura.octavia.data.Release
import com.adishura.octavia.data.friendly
import com.adishura.octavia.data.tagProblem
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.HtmlView
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.Pager
import com.adishura.octavia.ui.components.PageState
import com.adishura.octavia.ui.components.PullRefreshBox
import com.adishura.octavia.ui.components.Tag
import com.adishura.octavia.ui.components.ago
import com.adishura.octavia.ui.components.keepingLast
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.rememberPullState
import com.adishura.octavia.ui.upload.Phase
import com.adishura.octavia.ui.upload.Target
import com.adishura.octavia.ui.upload.UploadSheet
import com.adishura.octavia.ui.upload.UploadViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Bumped after any release change so every release list reloads. */
object ReleaseEvents {
    val version = MutableStateFlow(0)
    fun changed() { version.value++ }
}

// ---------------------------------------------------------------- list (tab on repo page)

fun LazyListScope.releaseItems(
    state: PageState<Release>,
    pager: Pager<Release>,
    latestId: Long?,
    onOpen: (Release) -> Unit,
) = pagedItems(state, pager, { it.id }, "No releases yet") { r -> ReleaseCard(r, r.id == latestId) { onOpen(r) } }

@Composable
private fun ReleaseCard(r: Release, latest: Boolean, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Badges(r, latest)
            }
            Spacer(Modifier.size(4.dp))
            Text(
                listOfNotNull(
                    r.tag,
                    (r.publishedAt ?: r.createdAt)?.let { (if (r.draft) "created " else "") + ago(it) },
                    "${r.assets.size} ${if (r.assets.size == 1) "file" else "files"}",
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Badges(r: Release, latest: Boolean) {
    if (r.draft) Tag("Draft")
    if (r.prerelease) Tag("Pre-release")
    if (latest && !r.draft) Tag("Latest")
}

// ---------------------------------------------------------------- release page

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseScreen(owner: String, name: String, id: Long, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version by ReleaseEvents.version.collectAsState()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val (release, busy) = rememberLoad("release", owner, name, id, version, reload) { gh.release(owner, name, id) }.keepingLast()
    val repo = rememberLoad("repo", owner, name) { gh.repo(owner, name) }
    val canWrite = (repo as? Load.Done)?.value?.permissions?.push == true
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var deleteAsset by remember { mutableStateOf<Asset?>(null) }
    val guard = rememberGuard()
    val save = rememberSave()
    val pull = rememberPullState()

    val uploads: UploadViewModel = viewModel()
    val uploadState by uploads.state.collectAsState()
    val uploaded by uploads.uploadedCount.collectAsState()
    LaunchedEffect(uploaded) { if (uploaded > 0) reload++ }
    val r = (release as? Load.Done)?.value
    var pickMenu by remember { mutableStateOf(false) }
    val picker = rememberPickSource { uris ->
        if (uris.isNotEmpty() && r != null) {
            uploads.prepare(
                gh, context.contentResolver,
                Target.ReleaseAssets(owner, name, r.title, r.uploadUrl, r.assets.associate { it.name to it.id }),
                uris,
            )
        }
    }

    fun act(block: suspend () -> Unit, after: () -> Unit = {}) {
        working = true
        scope.launch {
            try {
                block(); ReleaseEvents.changed(); after()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                error = friendly(e)
            } finally {
                working = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopBar(
                title = { Text(r?.title ?: "Release", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (canWrite && r != null) IconButton(onClick = { onEdit(id) }) { Icon(Icons.Filled.Edit, "Edit") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (canWrite && r?.draft == true) DropdownMenuItem(text = { Text("Publish") }, onClick = { menu = false; confirm = "publish" })
                        DropdownMenuItem(text = { Text("Open on GitHub") }, onClick = {
                            menu = false; r?.let { openUrl(context, it.htmlUrl) }
                        })
                        if (canWrite && r != null) DropdownMenuItem(text = { Text("Delete release") }, onClick = { menu = false; confirm = "delete" })
                    }
                },
            )
        },
    ) { pad ->
        PullRefreshBox(refreshing = busy || working, onRefresh = { reload++ }, state = pull, modifier = Modifier.fillMaxSize().padding(pad)) {
            LoadView(release, { reload++ }) { rel ->
                Column(Modifier.fillMaxSize().readable()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Badges(rel, false) }
                        Spacer(Modifier.size(6.dp))
                        Text(
                            listOfNotNull(
                                "Tag ${rel.tag}",
                                rel.target.takeIf { it.isNotBlank() }?.let { "on $it" },
                                rel.author?.login?.let { "by $it" },
                                (rel.publishedAt ?: rel.createdAt)?.let { ago(it) },
                            ).joinToString("  ·  "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(tab == 0, { tab = 0 }, text = { Text("Notes") })
                        Tab(tab == 1, { tab = 1 }, text = { Text("Files (${rel.assets.size})") })
                    }
                    if (tab == 0) {
                        val body = rel.body.orEmpty()
                        if (body.isBlank()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { EmptyView("No release notes") }
                        } else {
                            val html = rememberLoad("notes", owner, name, body, reload) { rel.bodyHtml ?: gh.renderMarkdown(body, "$owner/$name") }
                            LoadView(html, { reload++ }) {
                                HtmlView(it, "https://github.com/$owner/$name/", Modifier.fillMaxSize(), pull)
                            }
                        }
                    } else {
                        if (rel.assets.isEmpty()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                EmptyView(if (canWrite) "No files yet. Tap Attach files to add your APK." else "No files")
                            }
                        } else LazyColumn(Modifier.fillMaxSize()) {
                            items(rel.assets, key = { it.id }) { a -> AssetRow(a, canWrite, { save(gh.assetUrl(owner, name, a.id), a.name) }) { deleteAsset = a } }
                            item { Spacer(Modifier.size(88.dp)) }
                        }
                    }
                }
            }
            if (tab == 1 && canWrite && r != null && uploadState.phase == Phase.Hidden) {
                Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                    ExtendedFloatingActionButton(
                        onClick = { pickMenu = true },
                        icon = { Icon(painterResource(R.drawable.ic_upload), "Attach files") },
                        text = { Text("Attach files") },
                    )
                    PickSourceMenu(pickMenu, { pickMenu = false }, picker)
                }
            }
        }
    }

    UploadSheet(uploads, onUpload = { uploads.start(gh, context) }, onRetry = { uploads.retryFailed(gh, context) })

    val rel = r
    when {
        confirm == "publish" && rel != null -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Publish ${rel.title}?") },
            text = { Text("This creates the tag ${rel.tag} on ${rel.target.ifBlank { "the default branch" }} and makes the release visible to everyone who can see this repository.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    act({ gh.updateRelease(owner, name, id, rel.tag, rel.target, rel.name.orEmpty(), rel.body.orEmpty(), draft = false, prerelease = rel.prerelease) }) { reload++ }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
        confirm == "delete" && rel != null -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Delete ${rel.title}?") },
            text = { Text("The release and its ${rel.assets.size} files are deleted. The tag ${rel.tag} stays in the repository.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    guard.confirm("Delete ${rel.title}") { act({ gh.deleteRelease(owner, name, id) }) { onBack() } }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
    GuardPrompt(guard)
    deleteAsset?.let { a ->
        AlertDialog(
            onDismissRequest = { deleteAsset = null },
            title = { Text("Delete ${a.name}?") },
            text = { Text("This file is removed from the release.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteAsset = null
                    guard.confirm("Delete ${a.name}") { act({ gh.deleteAsset(owner, name, a.id) }) { reload++ } }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteAsset = null }) { Text("Cancel") } },
        )
    }
    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("That didn't work") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun AssetRow(a: Asset, canDelete: Boolean, onSave: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Save to this device", onClick = onSave).padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_file), null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${size(a.size)}  ·  ${a.downloads} ${if (a.downloads == 1) "download" else "downloads"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            a.digest?.removePrefix("sha256:")?.let {
                Text(
                    "SHA-256  $it",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (canDelete) IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Delete ${a.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    HorizontalDivider(Modifier.padding(start = 56.dp))
}

// ---------------------------------------------------------------- draft editor

/** Keeps the picked files through rotation. */
private val FILES_SAVER = androidx.compose.runtime.saveable.listSaver<List<LocalFile>, String>(
    save = { l -> l.flatMap { listOf(it.uri.toString(), it.name, it.size.toString()) } },
    restore = { l -> l.chunked(3).map { (u, n, s) -> LocalFile(Uri.parse(u), n, s.toLong()) } },
)

@Composable
fun ReleaseEditScreen(
    owner: String,
    name: String,
    id: Long?,
    onBack: () -> Unit,
    onSaved: (id: Long, created: Boolean) -> Unit,
) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = rememberLoad("repo", owner, name) { gh.repo(owner, name) }
    val existing = if (id != null) rememberLoad("release", owner, name, id) { gh.release(owner, name, id) } else null

    var filled by rememberSaveable { mutableStateOf(false) }
    var tag by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var pre by rememberSaveable { mutableStateOf(false) }
    var wasDraft by rememberSaveable { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmPublish by remember { mutableStateOf(false) }
    var tagTouched by remember { mutableStateOf(false) }
    var files by rememberSaveable(stateSaver = FILES_SAVER) { mutableStateOf(emptyList<LocalFile>()) }
    var pickMenu by remember { mutableStateOf(false) }
    val attached = (existing as? Load.Done)?.value?.assets.orEmpty().map { it.name }
    val picker = rememberPickSource { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val picked = withContext(Dispatchers.IO) { uris.map { context.contentResolver.describe(it) } }
            val (fits, tooBig) = picked.partition { it.size <= MAX_ASSET_BYTES }
            // A release can't hold two files with the same name: the one picked last counts.
            files = (files + fits).reversed().distinctBy { it.name }.reversed()
            if (tooBig.isNotEmpty()) Toast.makeText(context, "Larger than 1 GB: ${tooBig.joinToString { it.name }}", Toast.LENGTH_LONG).show()
        }
    }

    // Fill the form once: from the release being edited, or the repository's default branch.
    LaunchedEffect(repo, existing) {
        if (filled) return@LaunchedEffect
        val e = (existing as? Load.Done)?.value
        val rp = (repo as? Load.Done)?.value
        if (id != null && e != null) {
            tag = e.tag; target = e.target; title = e.name.orEmpty(); notes = e.body.orEmpty()
            pre = e.prerelease; wasDraft = e.draft; filled = true
        } else if (id == null && rp != null) {
            target = rp.defaultBranch; filled = true
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (text == null) error = "Couldn't read that file"
            else {
                notes = text.take(MAX_NOTES)
                if (title.isBlank()) Regex("^#\\s+(.+)$", RegexOption.MULTILINE).find(text)?.groupValues?.get(1)
                    ?.replace(Regex("<[^>]+>"), "")?.trim()?.take(MAX_IMPORTED_TITLE)?.let { title = it }
            }
        }
    }

    val tagError = tagProblem(tag.trim())
    fun save(draft: Boolean) {
        tagTouched = true
        if (tagError != null) return
        saving = true
        scope.launch {
            try {
                val t = tag.trim(); val tg = target.trim().ifBlank { (repo as? Load.Done)?.value?.defaultBranch ?: "main" }
                // With files, it goes public only once they are all attached.
                val publishAfter = wasDraft && !draft && files.isNotEmpty()
                val r = if (id == null) gh.createRelease(owner, name, t, tg, title.trim(), notes, draft || publishAfter, pre)
                else gh.updateRelease(owner, name, id, t, tg, title.trim(), notes, draft || publishAfter, pre)
                if (files.isNotEmpty()) attachFiles(
                    gh, context, Target.ReleaseAssets(owner, name, r.title, r.uploadUrl, r.assets.associate { it.name to it.id }), files,
                    publish = if (publishAfter) ({ gh.publishRelease(owner, name, r.id) }) else null,
                )
                ReleaseEvents.changed()
                onSaved(r.id, id == null)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                error = friendly(e)
            } finally {
                saving = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopBar(
                title = { Text(if (id == null) "Draft a release" else "Edit release") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.Close, "Close") } },
            )
        },
    ) { pad ->
        val ready = filled || (id == null && repo is Load.Failed)
        if (!ready) {
            Box(Modifier.fillMaxSize().padding(pad)) {
                LoadView(existing ?: repo, {}) { }
            }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).readable().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = tag, onValueChange = { tag = it.take(MAX_REF); tagTouched = true },
                    label = { Text("Tag") }, placeholder = { Text("RC-VI") }, singleLine = true,
                    isError = tagTouched && tagError != null,
                    supportingText = { if (tagTouched && tagError != null) Text(tagError) },
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = target, onValueChange = { target = it.take(MAX_REF) },
                    label = { Text("Branch") }, singleLine = true, modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = title, onValueChange = { title = it.take(MAX_TITLE) },
                label = { Text("Title") }, placeholder = { Text("Octavia RC VI · Name") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = notes, onValueChange = { notes = it.take(MAX_NOTES) },
                label = { Text("Release notes (Markdown)") }, minLines = 8, maxLines = 16,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { importer.launch(arrayOf("text/*", "application/octet-stream")) }) {
                    Text("Import notes from .md file")
                }
            }
            Box {
                FilledTonalButton(onClick = { pickMenu = true }, enabled = !saving) {
                    Icon(painterResource(R.drawable.ic_upload), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Attach files")
                }
                PickSourceMenu(pickMenu, { pickMenu = false }, picker)
            }
            files.forEach { f ->
                key(f.name) { Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_file), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val note = listOfNotNull(
                            f.size.takeIf { it >= 0 }?.let { size(it) },
                            if (f.name in attached) "Replaces the existing file" else null,
                        ).joinToString("  ·  ")
                        if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(enabled = !saving, onClick = { files = files - f }) { Icon(Icons.Filled.Close, "Remove ${f.name}") }
                } }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                    Text("Pre-release", style = MaterialTheme.typography.bodyLarge)
                    Text("Marks it as not ready for everyone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = pre, onCheckedChange = { pre = it })
            }
            Spacer(Modifier.size(4.dp))
            Text(
                listOfNotNull(
                    if (wasDraft) "A draft stays private until you publish it." else "This release is published. Saving updates it straight away.",
                    if (files.isNotEmpty()) "Files upload after you save or publish. Keep Octavia open until they finish." else null,
                ).joinToString(" "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                if (wasDraft) {
                    OutlinedButton(onClick = { tagTouched = true; if (tagError == null) confirmPublish = true }, enabled = !saving) { Text("Publish") }
                    Button(onClick = { save(draft = true) }, enabled = !saving) { Text(if (saving) "Saving…" else "Save draft") }
                } else {
                    Button(onClick = { save(draft = false) }, enabled = !saving) { Text(if (saving) "Saving…" else "Save") }
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }

    if (confirmPublish) AlertDialog(
        onDismissRequest = { confirmPublish = false },
        title = { Text("Publish now?") },
        text = {
            val first = when (files.size) { 0 -> ""; 1 -> "${files[0].name} uploads first. Then "; else -> "Your ${files.size} files upload first. Then " }
            Text(
                (if (first.isEmpty()) "This" else "${first}this") + " creates the tag ${tag.trim()} and makes the release public." +
                    if (files.isEmpty()) "" else " If a file fails, it stays a draft.",
            )
        },
        confirmButton = { TextButton(onClick = { confirmPublish = false; save(draft = false) }) { Text("Publish") } },
        dismissButton = { TextButton(onClick = { confirmPublish = false }) { Text("Cancel") } },
    )
    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Couldn't save") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}
