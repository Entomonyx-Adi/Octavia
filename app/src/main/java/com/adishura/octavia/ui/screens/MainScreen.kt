package com.adishura.octavia.ui.screens

import com.adishura.octavia.ui.components.OctaviaLogo
import com.adishura.octavia.ui.components.TabSwitch
import com.adishura.octavia.ui.components.TabIcon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.ui.unit.dp
import com.adishura.octavia.ui.components.WIDE
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import com.adishura.octavia.R
import com.adishura.octavia.data.Repo

private data class Tab(val label: String, val icon: @Composable () -> Painter, val selected: @Composable () -> Painter)

private val tabs = listOf(
    Tab("Home", { rememberVectorPainter(Icons.Outlined.Home) }, { rememberVectorPainter(Icons.Filled.Home) }),
    Tab("Repos", { painterResource(R.drawable.ic_repo) }, { painterResource(R.drawable.ic_repo) }),
    Tab("Stars", { painterResource(R.drawable.ic_star_outline) }, { rememberVectorPainter(Icons.Filled.Star) }),
    Tab("Inbox", { rememberVectorPainter(Icons.Outlined.Notifications) }, { rememberVectorPainter(Icons.Filled.Notifications) }),
    Tab("Search", { rememberVectorPainter(Icons.Outlined.Search) }, { rememberVectorPainter(Icons.Filled.Search) }),
)

@Composable
fun MainScreen(
    onRepo: (Repo) -> Unit,
    onRepoName: (owner: String, name: String) -> Unit,
    onUser: (String) -> Unit,
    onIssue: (owner: String, name: String, number: Int) -> Unit,
    onCommit: (owner: String, name: String, sha: String) -> Unit,
    onRelease: (owner: String, name: String, id: Long) -> Unit,
    onSignOut: () -> Unit,
    onNewRepo: () -> Unit = {},
    onSettings: () -> Unit = {},
    onPeople: (String, Boolean) -> Unit = { _, _ -> },
    onProgress: (com.adishura.octavia.data.Transfers.Kind) -> Unit = {},
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val content: @Composable () -> Unit = {
        TabSwitch(tab) { t ->
            when (t) {
                0 -> HomeTab(onRepo, onSettings, onPeople, onProgress)
                1 -> ReposTab(onRepo, onNewRepo)
                2 -> StarsTab(onRepo)
                3 -> InboxTab(onRepoName, onIssue, onCommit, onRelease)
                4 -> SearchTab(onRepo, onUser)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= WIDE) {
            // Tablets and classroom panels: side rail, content beside it.
            Row(Modifier.fillMaxSize()) {
                NavigationRail(Modifier.fillMaxHeight(), header = {
                    OctaviaLogo(40.dp, Modifier.padding(vertical = 12.dp))
                }) {
                    Spacer(Modifier.weight(1f))
                    tabs.forEachIndexed { i, t ->
                        NavigationRailItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { TabIcon(tab == i, t.icon(), t.selected(), t.label) },
                            label = { Text(t.label) },
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
                Box(Modifier.weight(1f).fillMaxHeight()) { content() }
            }
            return@BoxWithConstraints
        }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { TabIcon(tab == i, t.icon(), t.selected(), t.label) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) { content() }
    }
    }
}
