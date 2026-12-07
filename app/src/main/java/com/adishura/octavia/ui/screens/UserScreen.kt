package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.adishura.octavia.R
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.rememberLoad

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScreen(login: String, onBack: () -> Unit, onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    val user = rememberLoad(login, reload) { gh.user(login) }
    val chart = rememberLoad(login, reload) { gh.contributions(login) }
    val repos = rememberLoad(login, reload) { gh.userRepos(login) }

    Scaffold(
        topBar = {
            TopAppBar(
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
            LazyColumn(Modifier.fillMaxSize().padding(pad)) {
                profileItems(u, chart, repos, "Repositories", onRepo)
            }
        }
    }
}
