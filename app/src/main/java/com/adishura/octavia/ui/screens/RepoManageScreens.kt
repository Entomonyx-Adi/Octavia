package com.adishura.octavia.ui.screens

import com.adishura.octavia.ui.components.GuardPrompt
import com.adishura.octavia.ui.components.rememberGuard
import androidx.compose.runtime.mutableIntStateOf
import com.adishura.octavia.data.MAX_TOPICS_TEXT
import com.adishura.octavia.data.MAX_WEBSITE
import com.adishura.octavia.data.MAX_DESCRIPTION
import com.adishura.octavia.data.MAX_REPO_NAME
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.LICENSES
import com.adishura.octavia.data.Repo
import com.adishura.octavia.data.friendly
import com.adishura.octavia.data.normalizeRepoName
import com.adishura.octavia.data.normalizeTopics
import com.adishura.octavia.data.repoNameProblem
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.Tag
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.readable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Bumped after a repository is created, changed or deleted so lists and pages reload. */
object RepoEvents {
    val version = MutableStateFlow(0)
    fun changed() { version.value++ }
}

// ---------------------------------------------------------------- new repository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewRepoScreen(onBack: () -> Unit, onCreated: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    val scope = rememberCoroutineScope()
    val templates = rememberLoad("gitignoreTemplates") { gh.gitignoreTemplates() }

    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var private by rememberSaveable { mutableStateOf(false) }
    var readme by rememberSaveable { mutableStateOf(true) }
    var license by rememberSaveable { mutableStateOf("apache-2.0") }
    var gitignore by rememberSaveable { mutableStateOf("") }
    var touched by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val problem = repoNameProblem(name)
    val finalName = normalizeRepoName(name)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New repository") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.Close, "Close") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).readable().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(MAX_REPO_NAME); touched = true },
                label = { Text("Name") }, singleLine = true,
                isError = touched && problem != null,
                supportingText = {
                    when {
                        touched && problem != null -> Text(problem)
                        finalName.isNotEmpty() && finalName != name.trim() -> Text("Will be created as $finalName")
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = description, onValueChange = { description = it.take(MAX_DESCRIPTION) },
                label = { Text("Description (optional)") }, minLines = 2, maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(!private, { private = false }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Public") }
                SegmentedButton(private, { private = true }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Private") }
            }
            Text(
                if (private) "Only you and people you invite can see it." else "Anyone on the internet can see it.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()
            Text("Starter files", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Add a README", Modifier.weight(1f).padding(end = 16.dp), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = readme, onCheckedChange = { readme = it })
            }
            Picker("Licence", LICENSES, license) { license = it }
            val gi = (templates as? Load.Done)?.value.orEmpty()
            val giOptions = listOf("" to "None") +
                (listOf("Android", "Kotlin", "Gradle", "Node", "Python", "Java").filter { it in gi } +
                    gi.filterNot { it in setOf("Android", "Kotlin", "Gradle", "Node", "Python", "Java") }).map { it to it }
            Picker(".gitignore", giOptions, gitignore) { gitignore = it }
            Spacer(Modifier.size(4.dp))
            Button(
                onClick = {
                    touched = true
                    if (problem != null) return@Button
                    saving = true
                    scope.launch {
                        try {
                            val r = gh.createRepo(finalName, description.trim(), private, readme, license, gitignore)
                            RepoEvents.changed()
                            onCreated(r)
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            error = friendly(e)
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (saving) "Creating…" else "Create repository") }
        }
    }
    error?.let { ErrorDialog("Couldn't create it", it) { error = null } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Picker(label: String, options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == value }?.second ?: value.ifEmpty { "None" },
            onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (key, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onPick(key); open = false })
            }
        }
    }
}

// ---------------------------------------------------------------- settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoSettingsScreen(
    owner: String,
    name: String,
    onBack: () -> Unit,
    onRenamed: (newName: String) -> Unit,
    onDeleted: () -> Unit,
) {
    val gh = LocalGitHub.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val repo = rememberLoad("settingsRepo", owner, name, reload) { gh.repo(owner, name) }

    var filled by rememberSaveable { mutableStateOf(false) }
    var description by rememberSaveable { mutableStateOf("") }
    var homepage by rememberSaveable { mutableStateOf("") }
    var topics by rememberSaveable { mutableStateOf("") }
    var newName by rememberSaveable { mutableStateOf(name) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }
    val guard = rememberGuard()
    var deleteTyped by remember { mutableStateOf("") }

    LaunchedEffect(repo) {
        val r = (repo as? Load.Done)?.value ?: return@LaunchedEffect
        if (!filled) {
            description = r.description.orEmpty(); homepage = r.homepage.orEmpty()
            topics = r.topics.joinToString(", "); newName = r.name; filled = true
        }
    }

    fun act(done: String, block: suspend () -> Unit, after: () -> Unit = { reload++ }) {
        working = true
        scope.launch {
            try {
                block(); RepoEvents.changed()
                android.widget.Toast.makeText(context, done, android.widget.Toast.LENGTH_SHORT).show()
                after()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = friendly(e)
            } finally {
                working = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        LoadView(repo, { reload++ }) { r ->
            if (r.permissions?.admin != true) {
                Column(Modifier.fillMaxSize().padding(pad).padding(24.dp)) {
                    Text("Only the repository's admins can change its settings.", style = MaterialTheme.typography.bodyLarge)
                }
                return@LoadView
            }
            Column(
                Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).readable().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(if (r.private) "Private" else "Public")
                    if (r.archived) Tag("Archived")
                }

                // Details
                Section("Details") {
                    OutlinedTextField(description, { description = it.take(MAX_DESCRIPTION) }, label = { Text("Description") },
                        minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(homepage, { homepage = it.take(MAX_WEBSITE) }, label = { Text("Website") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(topics, { topics = it.take(MAX_TOPICS_TEXT) }, label = { Text("Topics") },
                        supportingText = { Text("Separate with commas, e.g. android, kotlin") },
                        modifier = Modifier.fillMaxWidth())
                    val parsed = normalizeTopics(topics)
                    if (parsed.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        parsed.forEach { Tag(it) }
                    }
                    Button(
                        onClick = {
                            act("Details saved", {
                                gh.updateRepo(owner, r.name, description = description.trim(), homepage = homepage.trim())
                                gh.setTopics(owner, r.name, parsed)
                            })
                        },
                        enabled = !working && !r.archived,
                    ) { Text("Save details") }
                }

                // Rename
                Section("Name") {
                    val problem = repoNameProblem(newName)
                    val final = normalizeRepoName(newName)
                    OutlinedTextField(newName, { newName = it.take(MAX_REPO_NAME) }, label = { Text("Repository name") }, singleLine = true,
                        isError = problem != null,
                        supportingText = {
                            when {
                                problem != null -> Text(problem)
                                final != newName.trim() -> Text("Will be renamed to $final")
                                else -> Text("GitHub redirects the old address to the new one.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { confirm = "rename" }, enabled = !working && problem == null && final != r.name && !r.archived) {
                        Text("Rename")
                    }
                }

                // Visibility
                Section("Visibility") {
                    Text(
                        if (r.private) "Private: only you and people you invite can see it."
                        else "Public: anyone on the internet can see it.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = { confirm = "visibility" }, enabled = !working && !r.archived) {
                        Text(if (r.private) "Make public" else "Make private")
                    }
                }

                // Archive
                Section("Archive") {
                    Text(
                        if (r.archived) "Archived: read-only. Unarchive to change it again."
                        else "Archiving makes it read-only. You can unarchive it any time.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = { confirm = "archive" }, enabled = !working) {
                        Text(if (r.archived) "Unarchive" else "Archive")
                    }
                }

                // Danger zone
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Danger zone", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        Text(
                            "Deleting removes the repository, its files, releases and history for good. It can't be undone.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(
                            onClick = { deleteTyped = ""; confirm = "delete" },
                            enabled = !working,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("Delete repository") }
                    }
                }
                Spacer(Modifier.size(24.dp))
            }

            // ---- confirmations
            GuardPrompt(guard)
            when (confirm) {
                "rename" -> {
                    val final = normalizeRepoName(newName)
                    ConfirmDialog("Rename to $final?", "Links to ${r.name} keep working: GitHub redirects them.", "Rename", { confirm = null }) {
                        confirm = null
                        guard.confirm("Rename ${r.name} to $final") { act("Renamed", { gh.updateRepo(owner, r.name, newName = final) }) { onRenamed(final) } }
                    }
                }
                "visibility" -> ConfirmDialog(
                    if (r.private) "Make ${r.name} public?" else "Make ${r.name} private?",
                    if (r.private) "Everyone will be able to see its code, history and releases. Check it has no passwords or keys first."
                    else "People who aren't invited will lose access, including any stars and watchers from others.",
                    if (r.private) "Make public" else "Make private", { confirm = null },
                ) {
                    confirm = null
                    guard.confirm(if (r.private) "Make ${r.name} public" else "Make ${r.name} private") {
                        act("Visibility changed", { gh.updateRepo(owner, r.name, private = !r.private) })
                    }
                }
                "archive" -> ConfirmDialog(
                    if (r.archived) "Unarchive ${r.name}?" else "Archive ${r.name}?",
                    if (r.archived) "It becomes editable again." else "It becomes read-only: no pushes, issues or releases until you unarchive it.",
                    if (r.archived) "Unarchive" else "Archive", { confirm = null },
                ) {
                    confirm = null
                    guard.confirm(if (r.archived) "Unarchive ${r.name}" else "Archive ${r.name}") {
                        act(if (r.archived) "Unarchived" else "Archived", { gh.updateRepo(owner, r.name, archived = !r.archived) })
                    }
                }
                "delete" -> {
                    val full = "${r.owner.login}/${r.name}"
                    AlertDialog(
                        onDismissRequest = { confirm = null },
                        title = { Text("Delete $full?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("This can't be undone. If you only want to stop working on it, archive it instead.")
                                Text("Type $full to confirm:", style = MaterialTheme.typography.bodyMedium)
                                OutlinedTextField(
                                    deleteTyped, { deleteTyped = it }, singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = { confirm = null; guard.confirm("Delete $full for good") { act("Deleted", { gh.deleteRepo(owner, r.name) }) { onDeleted() } } },
                                enabled = deleteTyped.trim() == full,
                            ) { Text("Delete for good", color = if (deleteTyped.trim() == full) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline) }
                        },
                        dismissButton = {
                            Row {
                                if (!r.archived) TextButton(onClick = { confirm = "archive" }) { Text("Archive instead") }
                                TextButton(onClick = { confirm = null }) { Text("Cancel") }
                            }
                        },
                    )
                }
            }
        }
    }
    error?.let { ErrorDialog("That didn't work", it) { error = null } }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ErrorDialog(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}
