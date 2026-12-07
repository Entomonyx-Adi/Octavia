package com.adishura.octavia.ui.upload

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

data class UploadState(
    val phase: Phase = Phase.Hidden,
    val owner: String = "",
    val repo: String = "",
    val branch: String = "",
    val dir: String = "",
    val message: String = "",
    val items: List<UploadItem> = emptyList(),
)

/**
 * Runs uploads in the ViewModel scope so they keep going through rotation.
 * Files go one by one, each as its own commit; a failure never touches the others.
 */
class UploadViewModel : ViewModel() {
    private val _state = MutableStateFlow(UploadState())
    val state: StateFlow<UploadState> = _state
    private var job: Job? = null
    private var dropPermissions: DragAndDropPermissions? = null
    /** Set once the sheet closes after at least one successful upload, so the file list can reload. */
    val uploadedCount = MutableStateFlow(0)

    fun prepare(
        gh: GitHub,
        resolver: ContentResolver,
        owner: String,
        repo: String,
        branch: String,
        dir: String,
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
        job = viewModelScope.launch {
            val files = withContext(Dispatchers.IO) { uris.distinct().map { resolver.describe(it) } }
            val message = if (files.size == 1) "Add ${files[0].name}" else "Add ${files.size} files"
            _state.value = UploadState(
                phase = Phase.Review, owner = owner, repo = repo, branch = branch, dir = dir, message = message,
                items = files.map { f ->
                    if (f.size > MAX_UPLOAD_BYTES) UploadItem(f, null, ItemStatus.Blocked("Larger than 25 MB"))
                    else UploadItem(f, null, ItemStatus.Checking)
                },
            )
            // Look up what already exists so the user sees "Replaces" before uploading.
            files.forEachIndexed { i, f ->
                if (_state.value.items[i].status != ItemStatus.Checking) return@forEachIndexed
                val status: Pair<String?, ItemStatus> = try {
                    when (val info = gh.pathInfo(owner, repo, branch, repoPath(dir, f.name))) {
                        null -> null to ItemStatus.Ready
                        else -> if (info.first == "file") info.second to ItemStatus.Ready
                        else null to ItemStatus.Blocked("A folder with this name exists")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null to ItemStatus.Failed(friendly(e))
                }
                setItem(i) { it.copy(existingSha = status.first, status = status.second) }
            }
        }
    }

    fun setMessage(m: String) = _state.update { it.copy(message = m.take(200)) }

    fun start(gh: GitHub, resolver: ContentResolver) {
        val s = _state.value
        if (s.phase != Phase.Review || s.items.none { it.status == ItemStatus.Ready }) return
        _state.update { it.copy(phase = Phase.Uploading) }
        job = viewModelScope.launch { runUploads(gh, resolver) }
    }

    fun retryFailed(gh: GitHub, resolver: ContentResolver) {
        if (_state.value.phase != Phase.Finished) return
        _state.update { st ->
            st.copy(phase = Phase.Uploading, items = st.items.map {
                if (it.status is ItemStatus.Failed) it.copy(status = ItemStatus.Ready) else it
            })
        }
        job = viewModelScope.launch {
            // Re-check failed items first: the earlier failure may have been the lookup.
            _state.value.items.forEachIndexed { i, item ->
                if (item.status != ItemStatus.Ready) return@forEachIndexed
                runCatching { gh.pathInfo(_state.value.owner, _state.value.repo, _state.value.branch, repoPath(_state.value.dir, item.file.name)) }
                    .onSuccess { info -> setItem(i) { it.copy(existingSha = info?.takeIf { p -> p.first == "file" }?.second) } }
            }
            runUploads(gh, resolver)
        }
    }

    private suspend fun runUploads(gh: GitHub, resolver: ContentResolver) {
        val s = _state.value
        s.items.forEachIndexed { i, item ->
            if (item.status != ItemStatus.Ready) return@forEachIndexed
            setItem(i) { it.copy(status = ItemStatus.Uploading(0f)) }
            val result = try {
                gh.uploadFile(
                    resolver, item.file, s.owner, s.repo, s.branch,
                    repoPath(s.dir, item.file.name),
                    message = s.message.ifBlank { "Add ${item.file.name}" },
                    sha = item.existingSha,
                ) { p -> setItem(i) { cur -> if (cur.status is ItemStatus.Uploading) cur.copy(status = ItemStatus.Uploading(p)) else cur } }
                ItemStatus.Done
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ItemStatus.Failed(friendly(e))
            }
            setItem(i) { it.copy(status = result) }
        }
        _state.update { it.copy(phase = Phase.Finished) }
        if (_state.value.items.none { it.status is ItemStatus.Failed }) releaseDrop()
    }

    fun dismiss() {
        if (_state.value.phase == Phase.Uploading) return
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

    override fun onCleared() = releaseDrop()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadSheet(vm: UploadViewModel, onUpload: () -> Unit, onRetry: () -> Unit) {
    val s by vm.state.collectAsState()
    if (s.phase == Phase.Hidden) return
    val sheet = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { s.phase != Phase.Uploading },
    )
    ModalBottomSheet(onDismissRequest = vm::dismiss, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            val ready = s.items.count { it.status == ItemStatus.Ready }
            val done = s.items.count { it.status == ItemStatus.Done }
            val failed = s.items.count { it.status is ItemStatus.Failed }
            Text(
                when (s.phase) {
                    Phase.Uploading -> "Uploading…"
                    Phase.Finished -> if (failed == 0) "Uploaded" else "$done uploaded, $failed failed"
                    else -> if (s.items.size == 1) "Upload file" else "Upload ${s.items.size} files"
                },
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                "${s.repo} / ${s.dir.ifBlank { "(root)" }}  ·  ${s.branch}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(16.dp))
            LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(s.items, key = { it.file.uri.toString() }) { ItemRow(it) }
            }
            Spacer(Modifier.size(16.dp))
            if (s.phase == Phase.Review) {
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
                    Phase.Uploading -> Text(
                        "Keep Octavia open until this finishes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
private fun ItemRow(item: UploadItem) {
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
                    ItemStatus.Ready -> (if (item.existingSha != null) "Replaces the existing file" else "New file") to false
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
