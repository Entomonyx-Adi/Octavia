package com.adishura.octavia.ui.screens

import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.adishura.octavia.ui.components.TopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.adishura.octavia.R
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.rememberPager
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.AutoLoad
import com.adishura.octavia.ui.components.RepoCard

@Composable
fun UserScreen(login: String, onBack: () -> Unit, onRepo: (Repo) -> Unit, onPeople: (String, Boolean) -> Unit = { _, _ -> }) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val user = rememberLoad("user", login, reload) { gh.user(login) }
    val chart = rememberLoad("chart", login, reload) { gh.contributions(login) }
    val pager = rememberPager<Repo>("repos", login, reload, key = { it.id }) { gh.userRepos(login, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)

    Scaffold(
        topBar = {
            TopBar(
                title = { Text(login) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { openUrl(context, "https://github.com/$login") }) {
                        Icon(painterResource(R.drawable.ic_open_in_new), "Open on GitHub")
                    }
                },
            )
        },
    ) { pad ->
        LoadView(user, { reload++ }) { u ->
            LazyColumn(Modifier.fillMaxSize().padding(pad).readable(), state = list) {
                profileItems(u, chart, "Repositories", onPeople = { onPeople(login, it) }, action = { FollowButton(login) })
                pagedItems(state, pager, { it.id }, "No public repositories") { RepoCard(it) { onRepo(it) } }
            }
        }
    }
}

/** Follow or unfollow someone. Hidden on your own page. */
@Composable
private fun FollowButton(login: String) {
    val gh = LocalGitHub.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val me = rememberLoad("me") { gh.me() }
    // Wait until it's known who is signed in, so your own page never offers to follow yourself.
    val myLogin = (me as? com.adishura.octavia.ui.components.Load.Done)?.value?.login ?: return
    if (myLogin.equals(login, ignoreCase = true)) return
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val state = rememberLoad("isFollowing", login, reload) { gh.isFollowing(login) }
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var error by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val on = (state as? com.adishura.octavia.ui.components.Load.Done)?.value ?: return
    androidx.compose.foundation.layout.Column {
        val click = {
            busy = true; error = null
            scope.launch {
                try { gh.setFollowing(login, !on); reload++ }
                catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; error = com.adishura.octavia.data.friendly(e) }
                finally { busy = false }
            }
            Unit
        }
        if (on) androidx.compose.material3.OutlinedButton(onClick = click, enabled = !busy) { Text("Following") }
        else androidx.compose.material3.Button(onClick = click, enabled = !busy) { Text("Follow") }
        error?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
    }
}
