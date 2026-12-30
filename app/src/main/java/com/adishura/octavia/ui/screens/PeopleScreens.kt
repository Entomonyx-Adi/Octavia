package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.adishura.octavia.data.Owner
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.AutoLoad
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.ListRow
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.RepoCard
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.readable
import com.adishura.octavia.ui.components.rememberPager

/** Who follows [login] ([following] false), or whom [login] follows ([following] true). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(login: String, following: Boolean, onBack: () -> Unit, onUser: (String) -> Unit) {
    val gh = LocalGitHub.current
    val pager = rememberPager<Owner>(if (following) "following" else "followers", login, key = { it.login }) {
        if (following) gh.following(login, it) else gh.followers(login, it)
    }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (following) "$login follows" else "$login's followers") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        )
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).readable(), state = list) {
            pagedItems(state, pager, { it.login }, if (following) "Not following anyone yet" else "No followers yet") { u ->
                ListRow(u.login, null, leading = { Avatar(u.avatarUrl, 40) }) { onUser(u.login) }
            }
        }
    }
}

/** Forks of a repository, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForksScreen(owner: String, name: String, onBack: () -> Unit, onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    val pager = rememberPager<Repo>("forks", owner, name, key = { it.id }) { gh.forks(owner, name, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Forks of $name") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        )
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).readable(), state = list) {
            pagedItems(state, pager, { it.id }, "No forks yet") { RepoCard(it) { onRepo(it) } }
        }
    }
}
