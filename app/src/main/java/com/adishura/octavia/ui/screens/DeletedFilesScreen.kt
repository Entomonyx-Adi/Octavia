package com.adishura.octavia.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.DELETED_LOOKBACK
import com.adishura.octavia.data.DeletedFile
import com.adishura.octavia.data.friendly
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.ListRow
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.ui.components.rememberLoad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Files deleted in the branch's recent commits, each restorable as one new commit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeletedFilesScreen(owner: String, name: String, onBack: () -> Unit) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val state = rememberLoad("deletedFiles", owner, name, reload) {
        val branch = gh.repo(owner, name).defaultBranch
        branch to gh.deletedFiles(owner, name, branch)
    }
    var confirm by remember { mutableStateOf<Pair<String, DeletedFile>?>(null) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Deleted files") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).readable()) {
            LoadView(state, { reload++ }) { (branch, files) ->
                Text(
                    "From the last $DELETED_LOOKBACK commits on $branch. Tap a file to put it back.",
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (files.isEmpty()) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyView("No deleted files")
                } else LazyColumn(Modifier.fillMaxSize()) {
                    items(files, key = { it.path }) { f ->
                        ListRow(
                            title = f.name,
                            subtitle = f.folder.ifEmpty { "Top folder" },
                            leading = { Icon(painterResource(R.drawable.ic_file), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            onClick = { error = null; confirm = branch to f },
                        )
                    }
                }
            }
        }
    }

    confirm?.let { (branch, f) ->
        AlertDialog(
            onDismissRequest = { if (!working) confirm = null },
            title = { Text("Restore ${f.name}?") },
            text = {
                Column {
                    Text("It goes back to ${f.folder.ifEmpty { "the top folder" }} on $branch as a new commit.")
                    error?.let { Text(it, Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error) }
                    if (working) LinearProgressIndicator(Modifier.padding(top = 16.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = !working, onClick = {
                    working = true
                    scope.launch {
                        try {
                            gh.restoreFile(owner, name, branch, f)
                            RepoEvents.changed()
                            Toast.makeText(context, "Restored ${f.name}", Toast.LENGTH_SHORT).show()
                            confirm = null
                            reload++
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            error = friendly(e)
                        } finally {
                            working = false
                        }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(enabled = !working, onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}
