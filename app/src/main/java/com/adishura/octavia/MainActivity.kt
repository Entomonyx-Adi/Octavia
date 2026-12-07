package com.adishura.octavia

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.adishura.octavia.data.GitHub
import com.adishura.octavia.data.TokenStore
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.screens.FileScreen
import com.adishura.octavia.ui.screens.LoginScreen
import com.adishura.octavia.ui.screens.MainScreen
import com.adishura.octavia.ui.screens.RepoScreen
import com.adishura.octavia.ui.screens.UserScreen
import com.adishura.octavia.ui.theme.OctaviaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = TokenStore(this)
        setContent {
            OctaviaTheme {
                Surface {
                    var token by remember { mutableStateOf(store.token) }
                    val current = token
                    if (current == null) {
                        LoginScreen { store.token = it; token = it }
                    } else {
                        val gh = remember(current) { GitHub(current) }
                        CompositionLocalProvider(LocalGitHub provides gh) {
                            OctaviaNav(current) { store.token = null; token = null }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OctaviaNav(token: String, onSignOut: () -> Unit) {
    val nav = rememberNavController()
    val e: (String) -> String = { Uri.encode(it) }
    fun repo(owner: String, name: String) = nav.navigate("repo/${e(owner)}/${e(name)}")
    fun user(login: String) = nav.navigate("user/${e(login)}")

    NavHost(
        navController = nav,
        startDestination = "main",
        enterTransition = { slideInHorizontally { it / 4 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 4 } + fadeOut() },
    ) {
        composable("main") {
            MainScreen(
                onRepo = { repo(it.owner.login, it.name) },
                onRepoName = ::repo,
                onUser = ::user,
                onSignOut = onSignOut,
            )
        }
        composable("repo/{owner}/{name}") { b ->
            val owner = b.arguments?.getString("owner").orEmpty()
            val name = b.arguments?.getString("name").orEmpty()
            RepoScreen(
                owner, name,
                onBack = { nav.popBackStack() },
                onUser = ::user,
                onFile = { r, item ->
                    nav.navigate("file/${e(r.owner.login)}/${e(r.name)}/${e(r.defaultBranch)}?path=${e(item.path)}&size=${item.size}")
                },
            )
        }
        composable(
            "file/{owner}/{name}/{branch}?path={path}&size={size}",
            arguments = listOf(
                navArgument("path") { type = NavType.StringType; defaultValue = "" },
                navArgument("size") { type = NavType.LongType; defaultValue = 0L },
            ),
        ) { b ->
            val a = b.arguments!!
            FileScreen(
                owner = a.getString("owner").orEmpty(),
                name = a.getString("name").orEmpty(),
                branch = a.getString("branch").orEmpty(),
                path = a.getString("path").orEmpty(),
                size = a.getLong("size"),
                token = token,
                onBack = { nav.popBackStack() },
            )
        }
        composable("user/{login}") { b ->
            UserScreen(
                login = b.arguments?.getString("login").orEmpty(),
                onBack = { nav.popBackStack() },
                onRepo = { repo(it.owner.login, it.name) },
            )
        }
    }
}
