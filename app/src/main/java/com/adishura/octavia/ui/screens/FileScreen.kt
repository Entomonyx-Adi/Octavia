package com.adishura.octavia.ui.screens

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import com.adishura.octavia.ui.components.rememberGuard
import com.adishura.octavia.ui.components.GuardPrompt
import com.adishura.octavia.data.friendly
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.Delete
import com.adishura.octavia.data.rawBase
import com.adishura.octavia.data.filePage
import com.adishura.octavia.ui.components.ErrorView
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.adishura.octavia.ui.components.TopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextAlign
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.adishura.octavia.R
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.HtmlView
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.rememberSave
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.Load

private val IMAGES = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "svg")
private val MARKDOWN = setOf("md", "markdown", "mdx")
private const val MAX_TEXT = 1_000_000L

@Composable
fun FileScreen(
    owner: String,
    name: String,
    branch: String,
    path: String,
    size: Long,
    token: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val fileName = path.substringAfterLast('/')
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val gh = LocalGitHub.current
    val save = rememberSave()
    val webUrl = filePage(owner, name, branch, path)
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val retry = { reload++; Unit }
    val scope = rememberCoroutineScope()
    val repo = (rememberLoad("repo", owner, name) { gh.repo(owner, name) } as? Load.Done)?.value
    val canWrite = repo?.permissions?.push == true && !repo.archived
    val guard = rememberGuard()
    var confirm by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun delete() {
        deleting = true
        scope.launch {
            try {
                // Leaving the page midway must not leave a deleted file in the list, so this part always finishes.
                withContext(NonCancellable) {
                    gh.deleteFile(owner, name, path, branch)
                    RepoEvents.changed()
                }
                ensureActive() // already left: going back once more would close the page behind
                gone = true // nothing left to load while the page slides away
                onBack()
                Toast.makeText(context, "Deleted $fileName", Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                deleting = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopBar(
                wide = true,
                title = {
                    Column {
                        Text(fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "$owner/$name · ${size(size)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { save(gh.fileUrl(owner, name, path, branch), fileName) }) {
                        Icon(painterResource(R.drawable.ic_download), "Save to this device")
                    }
                    if (canWrite) IconButton(enabled = !deleting, onClick = { confirm = true }) {
                        Icon(Icons.Filled.Delete, "Delete")
                    }
                    IconButton(onClick = { openUrl(context, webUrl) }) {
                        Icon(painterResource(R.drawable.ic_open_in_new), "Open on GitHub")
                    }
                },
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when {
                gone -> Unit
                ext in IMAGES -> ImageFile(owner, name, branch, path, token, ext == "svg", reload, retry)
                size > MAX_TEXT -> EmptyView("This file is too large to preview.\nSave it to this device with the button above.")
                ext in MARKDOWN -> MarkdownFile(owner, name, branch, path, reload, retry)
                else -> TextFile(owner, name, branch, path, reload, retry)
            }
            if (deleting) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete $fileName?") },
        text = { Text("It's removed from $branch on GitHub as a new commit. You can bring it back from the repository's Deleted files. Copies saved on this device stay.") },
        confirmButton = {
            TextButton(onClick = { confirm = false; guard.confirm("Delete $fileName") { delete() } }) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
    GuardPrompt(guard)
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
private fun ImageFile(owner: String, name: String, branch: String, path: String, token: String, svg: Boolean, reload: Int, onRetry: () -> Unit) {
    var failed by remember(reload) { mutableStateOf(false) }
    val context = LocalContext.current
    val request = remember(path, branch, reload) {
        ImageRequest.Builder(context)
            .data("https://api.github.com/repos/$owner/$name/contents/${path.split('/').joinToString("/") { android.net.Uri.encode(it) }}?ref=${android.net.Uri.encode(branch)}")
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/vnd.github.raw+json")
            .apply { if (svg) decoderFactory(SvgDecoder.Factory()) }
            .build()
    }
    if (failed) return ErrorView("This image couldn't be loaded. Check your connection, or save it to this device with the button above.", onRetry)
    Box(Modifier.fillMaxSize().padding(16.dp), Alignment.Center) {
        AsyncImage(model = request, contentDescription = path, onError = { failed = true }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun MarkdownFile(owner: String, name: String, branch: String, path: String, reload: Int, onRetry: () -> Unit) {
    val gh = LocalGitHub.current
    val html = rememberLoad("markdown", path, reload) {
        gh.renderMarkdown(gh.rawFile(owner, name, path, branch), "$owner/$name")
    }
    val dir = path.substringBeforeLast('/', "")
    LoadView(html, onRetry) {
        HtmlView(
            it,
            baseUrl = rawBase("$owner/$name", branch, dir),
            modifier = Modifier.fillMaxSize(),
            repo = "$owner/$name",
            branch = branch,
        )
    }
}

private const val MAX_LINE = 2_000
private const val MAX_COPY = 400_000

@Composable
private fun TextFile(owner: String, name: String, branch: String, path: String, reload: Int, onRetry: () -> Unit) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val text = rememberLoad("text", path, branch, reload) { gh.rawFile(owner, name, path, branch) }
    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    LoadView(text, onRetry) { content ->
        if (content.contains('\u0000')) {
            EmptyView("This isn't a text file.\nSave it to this device with the button above.")
            return@LoadView
        }
        // Split once, off the main thread, and clip very long lines (e.g. minified JS).
        val lines = rememberLoad("lines", path, reload, content.length) {
            withContext(Dispatchers.Default) {
                content.removeSuffix("\n").split('\n').map { l ->
                    val t = l.replace("\t", "    ")
                    if (t.length > MAX_LINE) t.take(MAX_LINE) + " …" else t
                }
            }
        }
        val ready = (lines as? Load.Done)?.value ?: return@LoadView
        val longest = remember(ready) { ready.maxOfOrNull { it.length } ?: 0 }
        val charW = remember { measurer.measure("M", style).size.width }
        val width = with(density) { (charW * (longest + 2)).toDp() }.coerceIn(200.dp, 16000.dp)
        val gutter = with(density) { (charW * (ready.size.toString().length + 2)).toDp() }

        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                LazyColumn(Modifier.width(gutter + width)) {
                    itemsIndexed(ready) { i, line ->
                        Row {
                            Text(
                                (i + 1).toString(),
                                style = style,
                                color = MaterialTheme.colorScheme.outline,
                                textAlign = TextAlign.End,
                                modifier = Modifier
                                    .width(gutter)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(end = 8.dp),
                            )
                            Text(line, style = style, softWrap = false, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = {
                    val msg = if (content.length > MAX_COPY) {
                        "File is too large to copy"
                    } else {
                        runCatching {
                            val cm = context.getSystemService(ClipboardManager::class.java)
                            cm.setPrimaryClip(ClipData.newPlainText(path, content))
                            "Copied"
                        }.getOrDefault("Couldn't copy")
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                },
                icon = { Icon(painterResource(R.drawable.ic_copy), "Copy") },
                text = { Text("Copy") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
}
