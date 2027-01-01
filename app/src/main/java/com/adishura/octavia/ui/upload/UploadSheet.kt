package com.adishura.octavia.ui.upload

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import com.adishura.octavia.ui.screens.RepoEvents
import com.adishura.octavia.ui.screens.ReleaseEvents
import com.adishura.octavia.data.Transfers
import android.widget.Toast
import android.content.Context
import com.adishura.octavia.data.MAX_COMMIT_MESSAGE
import android.content.ContentResolver
import android.net.Uri
import android.view.DragAndDropPermissions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adishura.octavia.R
import com.adishura.octavia.data.GitHub
import com.adishura.octavia.data.LocalFile
import com.adishura.octavia.data.MAX_UPLOAD_BYTES
import com.adishura.octavia.data.MAX_ASSET_BYTES
import com.adishura.octavia.data.StreamingRawBody
import com.adishura.octavia.data.describe
import com.adishura.octavia.data.friendly
import com.adishura.octavia.data.repoPath
import com.adishura.octavia.ui.screens.size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ItemStatus {
    data object Checking : ItemStatus
    data object Ready : ItemStatus
    data class Uploading(val progress: Float) : ItemStatus
    data object Done : ItemStatus
    data class Failed(val message: String) : ItemStatus
    data class Blocked(val message: String) : ItemStatus
}

data class UploadItem(val file: LocalFile, val existingSha: String?, val status: ItemStatus)

enum class Phase { Hidden, Review, Uploading, Finished }

/** Where files go: a folder in the repository, or a release's attachments. */
sealed interface Target {
    val owner: String
    val repo: String
    data class Folder(override val owner: String, override val repo: String, val branch: String, val dir: String) : Target
    data class ReleaseAssets(
        override val owner: String,
        override val repo: String,
        val releaseName: String,
        val uploadUrl: String,
        /** Existing attachments: file name → asset id. */
        val existing: Map<String, Long>,
    ) : Target
}

data class UploadState(
    val phase: Phase = Phase.Hidden,
    val target: Target? = null,
    val message: String = "",
    val items: List<UploadItem> = emptyList(),
    /** Which upload run the sheet follows; 0 before it starts. */
    val run: Int = 0,
)

/** Uploads outlive the screen that started them, until Octavia closes or you sign out. */
private val uploadScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
private val oneAtATime = Mutex()
private var nextRun = 1

/**
 * Uploads the ready [items] outside any screen, so Octavia can be used meanwhile. The Progress page shows them.
 * [onEnd] always runs, with the number of failed files. [showResult] returns true when a screen shows the result;
 * otherwise a message does. [publish] runs once every file is up; if one fails, the release stays a draft.
 */
private fun runUploads(
    gh: GitHub, app: Context, target: Target, items: List<UploadItem>, message: String, recheck: Boolean,
    onStatus: (Int, ItemStatus) -> Unit = { _, _ -> },
    onEnd: (Int) -> Unit = {},
    showResult: () -> Boolean = { false },
    publish: (suspend () -> Unit)? = null,
): Job {
    var ids = emptyMap<Int, Int>()
    val started = uploadScope.launch(start = CoroutineStart.LAZY) {
        var done = 0
        var failed = 0
        try {
            // One file at a time: GitHub refuses two commits to a branch at once.
            oneAtATime.withLock {
                for ((i, id) in ids) {
                    var item = items[i]
                    onStatus(i, ItemStatus.Uploading(0f))
                    Transfers.begin(id)
                    try {
                        // The earlier failure may have been the lookup, or come after GitHub saved the file.
                        if (recheck && target is Target.Folder) {
                            val info = gh.pathInfo(target.owner, target.repo, target.branch, repoPath(target.dir, item.file.name))
                            item = item.copy(existingSha = info?.takeIf { it.first == "file" }?.second)
                        }
                        upload(gh, app.contentResolver, target, item, message) { sent, total ->
                            Transfers.progress(id, sent, total)
                            if (total > 0) onStatus(i, ItemStatus.Uploading((sent.toFloat() / total).coerceAtMost(1f)))
                        }
                        done++
                        Transfers.finish(id)
                        onStatus(i, ItemStatus.Done)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failed++
                        Transfers.finish(id, friendly(e))
                        onStatus(i, ItemStatus.Failed(friendly(e)))
                    }
                }
            }
        } finally {
            onEnd(failed)
        }
        if (showResult()) return@launch
        val release = (target as? Target.ReleaseAssets)?.releaseName
        val text = when {
            publish != null && failed > 0 -> "$release wasn't published because $failed of ${ids.size} files failed. It's saved as a draft."
            publish != null -> try {
                publish()
                "Published $release"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "The files are attached, but $release wasn't published. ${friendly(e)}"
            }
            failed > 0 -> "$done uploaded, $failed failed. Open Progress on Home to see why."
            done == 1 -> "Uploaded ${items[ids.keys.first()].file.name}"
            else -> "Uploaded $done files to ${target.repo}"
        }
        if (target is Target.ReleaseAssets) ReleaseEvents.changed() else if (done > 0) RepoEvents.changed()
        Toast.makeText(app, text, Toast.LENGTH_LONG).show()
    }
    val place = when (target) {
        is Target.Folder -> "${target.repo} / ${target.dir.ifBlank { "(root)" }} · ${target.branch}"
        is Target.ReleaseAssets -> "${target.repo} · release ${target.releaseName}"
    }
    val ready = items.indices.filter { items[it].status == ItemStatus.Ready }
    // Added last to first, because the Progress page shows the newest on top.
    val added = ready.reversed().associateWith { i ->
        Transfers.add(Transfers.Kind.Upload, items[i].file.name, place, items[i].file.size) { started.cancel() }
    }
    ids = ready.associateWith { added.getValue(it) }
    started.start()
    return started
}

/** Attaches [files] to a saved release in the background; then [publish], if given. */
fun attachFiles(gh: GitHub, context: Context, target: Target.ReleaseAssets, files: List<LocalFile>, publish: (suspend () -> Unit)?) {
    val items = files.map { UploadItem(it, target.existing[it.name]?.toString(), ItemStatus.Ready) }
    runUploads(gh, context.applicationContext, target, items, message = "", recheck = false, publish = publish)
}

private suspend fun upload(
    gh: GitHub, resolver: ContentResolver, t: Target, item: UploadItem, message: String, progress: (Long, Long) -> Unit,
) = when (t) {
    is Target.Folder -> gh.uploadFile(
        resolver, item.file, t.owner, t.repo, t.branch,
        repoPath(t.dir, item.file.name),
        message = message.ifBlank { "Add ${item.file.name}" },
        sha = item.existingSha,
        onProgress = progress,
    )
    is Target.ReleaseAssets -> uploadAsset(gh, resolver, t, item, progress)
}

private suspend fun uploadAsset(
    gh: GitHub,
    resolver: ContentResolver,
    t: Target.ReleaseAssets,
    item: UploadItem,
    progress: (Long, Long) -> Unit,
) = withContext(Dispatchers.IO) {
    // The uploads server needs the exact length; if Android doesn't know it, copy to a temp file first.
    var temp: java.io.File? = null
    try {
        val length: Long
        val open: () -> java.io.InputStream
        if (item.file.size >= 0) {
            length = item.file.size
            open = { resolver.openInputStream(item.file.uri) ?: throw java.io.IOException("Couldn't open the file") }
        } else {
            val f = java.io.File.createTempFile("asset", null)
            temp = f
            resolver.openInputStream(item.file.uri)?.use { ins -> f.outputStream().use { ins.copyTo(it) } }
                ?: throw java.io.IOException("Couldn't open the file")
            if (f.length() > MAX_ASSET_BYTES) throw java.io.IOException("File is larger than 1 GB")
            length = f.length()
            open = { f.inputStream() }
        }
        val type = resolver.getType(item.file.uri) ?: "application/octet-stream"
        val oldId = item.existingSha?.toLongOrNull()
        if (oldId == null) {
            gh.uploadAsset(t.uploadUrl, item.file.name, StreamingRawBody(open, length, type, progress))
        } else {
            // Replacing: GitHub refuses two files with the same name. Upload under a temporary
            // name first, so the old file is only removed once the new one is safely on GitHub.
            val temp = "${item.file.name}.uploading"
            val uploaded = gh.uploadAsset(t.uploadUrl, temp, StreamingRawBody(open, length, type, progress))
            gh.deleteAsset(t.owner, t.repo, oldId, ignoreMissing = true)
            gh.renameAsset(t.owner, t.repo, uploaded.id, item.file.name)
        }
    } finally {
        temp?.delete()
    }
}

/**
 * What the upload sheet shows, kept through rotation.
 * Files go one by one, each as its own commit; a failure never touches the others.
 */
class UploadViewModel : ViewModel() {
    private val _state = MutableStateFlow(UploadState())
    val state: StateFlow<UploadState> = _state
    private var job: Job? = null
    private var dropPermissions: DragAndDropPermissions? = null
    private var cleared = false
    /** Set once the sheet closes after at least one successful upload, so the file list can reload. */
    val uploadedCount = MutableStateFlow(0)

    fun prepare(
        gh: GitHub,
        resolver: ContentResolver,
        target: Target,
        uris: List<Uri>,
        permissions: DragAndDropPermissions? = null,
    ) {
        if (_state.value.phase == Phase.Uploading || uris.isEmpty()) {
            permissions?.release()
            return
        }
        releaseDrop()
        dropPermissions = permissions
        job?.cancel()
        val limit = if (target is Target.ReleaseAssets) MAX_ASSET_BYTES else MAX_UPLOAD_BYTES
        val limitText = if (target is Target.ReleaseAssets) "Larger than 1 GB" else "Larger than 25 MB"
        job = viewModelScope.launch {
            val files = withContext(Dispatchers.IO) { uris.distinct().map { resolver.describe(it) } }
            val message = if (files.size == 1) "Add ${files[0].name}" else "Add ${files.size} files"
            _state.value = UploadState(
                phase = Phase.Review, target = target, message = message,
                items = files.map { f ->
                    if (f.size > limit) UploadItem(f, null, ItemStatus.Blocked(limitText))
                    else UploadItem(f, null, ItemStatus.Checking)
                },
            )
            files.forEachIndexed { i, f ->
                if (_state.value.items[i].status != ItemStatus.Checking) return@forEachIndexed
                val status: Pair<String?, ItemStatus> = when (target) {
                    is Target.ReleaseAssets -> target.existing[f.name]?.toString() to ItemStatus.Ready
                    is Target.Folder -> try {
                        when (val info = gh.pathInfo(target.owner, target.repo, target.branch, repoPath(target.dir, f.name))) {
                            null -> null to ItemStatus.Ready
                            else -> if (info.first == "file") info.second to ItemStatus.Ready
                            else null to ItemStatus.Blocked("A folder with this name exists")
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null to ItemStatus.Failed(friendly(e))
                    }
                }
                setItem(i) { it.copy(existingSha = status.first, status = status.second) }
            }
        }
    }

    fun setMessage(m: String) = _state.update { it.copy(message = m.take(MAX_COMMIT_MESSAGE)) }

    fun start(gh: GitHub, context: Context) {
        val s = _state.value
        if (s.phase != Phase.Review || s.items.none { it.status == ItemStatus.Ready }) return
        launchRun(gh, context.applicationContext, recheck = false)
    }

    fun retryFailed(gh: GitHub, context: Context) {
        if (_state.value.phase != Phase.Finished) return
        _state.update { st ->
            st.copy(items = st.items.map { if (it.status is ItemStatus.Failed) it.copy(status = ItemStatus.Ready) else it })
        }
        launchRun(gh, context.applicationContext, recheck = true)
    }

    /** The sheet follows along while it shows this run; once hidden, only the Progress page does. */
    private fun launchRun(gh: GitHub, app: Context, recheck: Boolean) {
        val target = _state.value.target ?: return
        val run = nextRun++
        _state.update { it.copy(phase = Phase.Uploading, run = run) }
        val s = _state.value
        val drop = dropPermissions
        dropPermissions = null // the run lets go of it
        fun watched() = !cleared && _state.value.run == run
        job = runUploads(
            gh, app, target, s.items, s.message, recheck,
            onStatus = { i, status ->
                // A late report must not bring a finished file back to "uploading".
                if (watched()) setItem(i) {
                    val late = status is ItemStatus.Uploading && it.status != ItemStatus.Ready && it.status !is ItemStatus.Uploading
                    if (late) it else it.copy(status = status)
                }
            },
            onEnd = { failed ->
                // Kept for "Retry failed".
                if (failed > 0 && watched()) dropPermissions = drop else runCatching { drop?.release() }
            },
            showResult = { watched().also { w -> if (w) _state.update { it.copy(phase = Phase.Finished) } } },
        )
    }

    /** Closes the sheet. A running upload carries on and shows on the Progress page. */
    fun dismiss() {
        if (_state.value.phase == Phase.Uploading) {
            job = null
            uploadedCount.update { it + 1 } // shared files are taken care of now
            _state.value = UploadState()
            return
        }
        val done = _state.value.items.count { it.status == ItemStatus.Done }
        job?.cancel()
        releaseDrop()
        _state.value = UploadState()
        if (done > 0) uploadedCount.update { it + done }
    }

    private fun setItem(i: Int, f: (UploadItem) -> UploadItem) = _state.update { st ->
        if (i !in st.items.indices) st else st.copy(items = st.items.toMutableList().also { it[i] = f(it[i]) })
    }

    private fun releaseDrop() {
        runCatching { dropPermissions?.release() }
        dropPermissions = null
    }

    override fun onCleared() { cleared = true; releaseDrop() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadSheet(vm: UploadViewModel, onUpload: () -> Unit, onRetry: () -> Unit) {
    val s by vm.state.collectAsState()
    if (s.phase == Phase.Hidden) return
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = vm::dismiss, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            val ready = s.items.count { it.status == ItemStatus.Ready }
            val done = s.items.count { it.status == ItemStatus.Done }
            val failed = s.items.count { it.status is ItemStatus.Failed }
            Text(
                when (s.phase) {
                    Phase.Uploading -> "Uploading…"
                    Phase.Finished -> if (failed == 0) "Uploaded" else "$done uploaded, $failed failed"
                    else -> {
                        val verb = if (s.target is Target.ReleaseAssets) "Attach" else "Upload"
                        if (s.items.size == 1) "$verb file" else "$verb ${s.items.size} files"
                    }
                },
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                when (val t = s.target) {
                    is Target.Folder -> "${t.repo} / ${t.dir.ifBlank { "(root)" }}  ·  ${t.branch}"
                    is Target.ReleaseAssets -> "${t.repo}  ·  release ${t.releaseName}"
                    null -> ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(16.dp))
            LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(s.items, key = { it.file.uri.toString() }) { ItemRow(it, s.phase == Phase.Uploading) }
            }
            Spacer(Modifier.size(16.dp))
            if (s.phase == Phase.Review && s.target is Target.Folder) {
                OutlinedTextField(
                    value = s.message,
                    onValueChange = vm::setMessage,
                    label = { Text("Commit message") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(16.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                when (s.phase) {
                    Phase.Review -> {
                        OutlinedButton(onClick = vm::dismiss) { Text("Cancel") }
                        Button(onClick = onUpload, enabled = ready > 0 && s.items.none { it.status == ItemStatus.Checking }) {
                            Text(if (ready == 1) "Upload" else "Upload $ready")
                        }
                    }
                    Phase.Uploading -> {
                        Text(
                            "You can hide this and carry on. Keep Octavia open until it finishes.",
                            Modifier.weight(1f).align(Alignment.CenterVertically),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = vm::dismiss) { Text("Hide") }
                    }
                    Phase.Finished -> {
                        if (failed > 0) OutlinedButton(onClick = onRetry) { Text("Retry failed") }
                        Button(onClick = vm::dismiss) { Text("Done") }
                    }
                    Phase.Hidden -> {}
                }
            }
        }
    }
}

@Composable
private fun ItemRow(item: UploadItem, uploading: Boolean) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(if (item.status == ItemStatus.Done) R.drawable.ic_done_all else R.drawable.ic_file),
                null,
                tint = if (item.status == ItemStatus.Done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val (note, error) = when (val st = item.status) {
                    ItemStatus.Checking -> "Checking…" to false
                    ItemStatus.Ready -> (if (uploading) "Waiting…" else if (item.existingSha != null) "Replaces the existing file" else "New") to false
                    is ItemStatus.Uploading -> (if (st.progress >= 1f) "Saving on GitHub…" else "${(st.progress * 100).toInt()}%") to false
                    ItemStatus.Done -> "Uploaded" to false
                    is ItemStatus.Failed -> st.message to true
                    is ItemStatus.Blocked -> st.message to true
                }
                Text(
                    listOfNotNull(item.file.size.takeIf { it >= 0 }?.let { size(it) }, note).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        error -> MaterialTheme.colorScheme.error
                        item.existingSha != null && item.status == ItemStatus.Ready -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val st = item.status
        if (st is ItemStatus.Uploading) {
            Spacer(Modifier.size(6.dp))
            if (st.progress <= 0f || st.progress >= 1f) LinearProgressIndicator(Modifier.fillMaxWidth())
            else LinearProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}
