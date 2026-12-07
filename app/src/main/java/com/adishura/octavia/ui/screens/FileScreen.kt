package com.adishura.octavia.ui.screens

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.adishura.octavia.ui.components.rememberLoad

private val IMAGES = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "svg")
private val MARKDOWN = setOf("md", "markdown", "mdx")
private const val MAX_TEXT = 1_000_000L

@OptIn(ExperimentalMaterial3Api::class)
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
    val webUrl = "https://github.com/$owner/$name/blob/$branch/$path"

    Scaffold(
        topBar = {
            TopAppBar(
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
                    IconButton(onClick = { openUrl(context, webUrl) }) {
                        Icon(painterResource(R.drawable.ic_open_in_new), "Open on GitHub")
                    }
                },
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when {
                ext in IMAGES -> ImageFile(owner, name, path, token, ext == "svg")
                size > MAX_TEXT -> EmptyView("This file is too large to preview.\nOpen it on GitHub instead.")
                ext in MARKDOWN -> MarkdownFile(owner, name, branch, path)
                else -> TextFile(owner, name, path)
            }
        }
    }
}

@Composable
private fun ImageFile(owner: String, name: String, path: String, token: String, svg: Boolean) {
    val context = LocalContext.current
    val request = remember(path) {
        ImageRequest.Builder(context)
            .data("https://api.github.com/repos/$owner/$name/contents/${path.split('/').joinToString("/") { android.net.Uri.encode(it) }}")
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/vnd.github.raw+json")
            .apply { if (svg) decoderFactory(SvgDecoder.Factory()) }
            .build()
    }
    Box(Modifier.fillMaxSize().padding(16.dp), Alignment.Center) {
        AsyncImage(model = request, contentDescription = path, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun MarkdownFile(owner: String, name: String, branch: String, path: String) {
    val gh = LocalGitHub.current
    val html = rememberLoad(path) {
        gh.renderMarkdown(gh.rawFile(owner, name, path), "$owner/$name")
    }
    val dir = path.substringBeforeLast('/', "")
    LoadView(html) {
        HtmlView(
            it,
            baseUrl = "https://raw.githubusercontent.com/$owner/$name/$branch/" + if (dir.isEmpty()) "" else "$dir/",
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun TextFile(owner: String, name: String, path: String) {
    val gh = LocalGitHub.current
    val text = rememberLoad(path) { gh.rawFile(owner, name, path) }
    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    LoadView(text) { content ->
        if (content.contains('\u0000')) {
            EmptyView("Binary file — open it on GitHub to download.")
            return@LoadView
        }
        val lines = remember(content) { content.removeSuffix("\n").split('\n') }
        val longest = remember(lines) { lines.maxOfOrNull { it.length } ?: 0 }
        val charW = remember { measurer.measure("M", style).size.width }
        val width = with(density) { (charW * (longest + 2)).toDp() }.coerceIn(200.dp, 6000.dp)
        val gutter = with(density) { (charW * (lines.size.toString().length + 2)).toDp() }

        SelectionContainer {
            Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                LazyColumn(Modifier.width(gutter + width)) {
                    itemsIndexed(lines) { i, line ->
                        Row {
                            Text(
                                (i + 1).toString(),
                                style = style,
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier
                                    .width(gutter)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(end = 8.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            )
                            Text(line.replace("\t", "    "), style = style, softWrap = false, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
        }
    }
}
