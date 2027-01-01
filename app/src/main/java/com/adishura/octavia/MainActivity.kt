package com.adishura.octavia

import com.adishura.octavia.ui.components.TransferPill
import com.adishura.octavia.ui.screens.ProgressScreen
import com.adishura.octavia.data.Transfers
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalView
import android.os.Build
import com.adishura.octavia.ui.screens.IssueScreen
import com.adishura.octavia.ui.screens.CommitScreen
import com.adishura.octavia.ui.screens.ForksScreen
import com.adishura.octavia.ui.screens.PeopleScreen
import android.content.Intent
import android.widget.Toast
import androidx.core.content.IntentCompat
import androidx.compose.runtime.LaunchedEffect
import com.adishura.octavia.ui.screens.PickRepoScreen
import com.adishura.octavia.ui.screens.DeletedFilesScreen
import com.adishura.octavia.ui.screens.NewRepoScreen
import com.adishura.octavia.ui.screens.RepoSettingsScreen
import com.adishura.octavia.ui.screens.ReleaseScreen
import com.adishura.octavia.ui.screens.ReleaseEditScreen
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.adishura.octavia.data.AppSettings
import com.adishura.octavia.data.UnlockResult
import com.adishura.octavia.ui.components.LocalAppSettings
import com.adishura.octavia.ui.screens.SettingsScreen
import com.adishura.octavia.ui.screens.LockScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.adishura.octavia.data.GitHub
import com.adishura.octavia.data.Http
import com.adishura.octavia.data.TokenStore
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.screens.FileScreen
import com.adishura.octavia.ui.screens.LoginScreen
import com.adishura.octavia.ui.screens.MainScreen
import com.adishura.octavia.ui.screens.RepoScreen
import com.adishura.octavia.ui.screens.UserScreen
import com.adishura.octavia.ui.theme.OctaviaTheme

class MainActivity : ComponentActivity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var settings: AppSettings
    /** App lock: true while the PIN screen must be shown. */
    private val locked = mutableStateOf(false)
    private var stoppedAt = 0L
    /** Set once the UI exists; removes the token and the lock. */
    private var signOut: () -> Unit = {}

    /** Forgets saved pages and pictures, so the next person can't see private ones. */
    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    private fun clearSaved() {
        Transfers.cancelAll()
        Http.clearCache()
        val images = coil.Coil.imageLoader(this)
        images.memoryCache?.clear()
        Thread { runCatching { images.diskCache?.clear() } }.start()
        // README and issue pictures have a store of their own.
        runCatching { android.webkit.WebView(this).apply { clearCache(true); destroy() } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("locked", locked.value)
        // Rotating isn't leaving. Before Android 9 this runs ahead of onStop, so take the time here.
        outState.putLong(
            "stoppedAt",
            if (isChangingConfigurations) 0L else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) SystemClock.elapsedRealtime() else stoppedAt,
        )
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) stoppedAt = SystemClock.elapsedRealtime()
        // Leaving Octavia ends the 30-second window: the next major action asks again.
        if (::settings.isInitialized) settings.endGuardGrace()
    }

    override fun onStart() {
        super.onStart()
        // Lock again after the chosen time away (e.g. the panel was left for the next class).
        if (::settings.isInitialized && settings.lockEnabled && stoppedAt > 0 &&
            SystemClock.elapsedRealtime() - stoppedAt > settings.relockMinutes * 60_000L
        ) locked.value = true
    }
    /** Files handed to Octavia with "Share". Kept until uploaded or cancelled. */
    private val shared = mutableStateOf<List<Uri>>(emptyList())

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readShare(intent)
    }

    private fun readShare(intent: Intent?) {
        if (intent == null) return
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return
        }.ifEmpty {
            intent.clipData?.let { c -> (0 until c.itemCount).mapNotNull { c.getItemAt(it).uri } }.orEmpty()
        }
        if (uris.isEmpty()) {
            Toast.makeText(this, "Octavia can upload files, not text", Toast.LENGTH_SHORT).show()
            return
        }
        shared.value = uris.distinct()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = TokenStore(this)
        settings = AppSettings(this)
        // A rotation or theme change recreates the screen: keep the lock state, don't re-lock.
        locked.value = savedInstanceState?.getBoolean("locked") ?: settings.lockEnabled
        stoppedAt = savedInstanceState?.getLong("stoppedAt") ?: 0L
        val crash = CrashLog.read(this)
        if (savedInstanceState == null) readShare(intent)

        setContent {
          val base = LocalDensity.current
          CompositionLocalProvider(
              LocalAppSettings provides settings,
              // Zoom scales text and touch targets together, for classroom panels.
              LocalDensity provides Density(base.density * settings.zoom, base.fontScale),
          ) {
            OctaviaTheme(wallpaperColours = settings.wallpaperColours) {
              Box(Modifier.fillMaxSize()) {
                Surface {
                    var token by remember { mutableStateOf(store.token) }
                    signOut = {
                        store.token = null; token = null; settings.clearLock(); settings.clearGuard(); settings.removeCover(); locked.value = false
                        clearSaved()
                    }
                    var expired by remember { mutableStateOf(false) }
                    var crashText by remember { mutableStateOf(crash) }
                    val current = token

                    if (current == null) {
                        LoginScreen(expired = expired) { store.token = it; token = it; expired = false }
                    } else {
                        val gh = remember(current) {
                            GitHub(current, cacheDir) {
                                // Called from a network thread: switch to the main thread.
                                main.post {
                                    if (token == current) {
                                        // Revoked token: forget saved pages too, like signing out.
                                        clearSaved()
                                        store.token = null; token = null; expired = true
                                    }
                                }
                            }
                        }
                        CompositionLocalProvider(LocalGitHub provides gh) {
                            val nav = rememberNavController()
                            Box(Modifier.fillMaxSize()) {
                                OctaviaNav(
                                    nav = nav,
                                    token = current,
                                    shared = shared.value,
                                    clearShared = { shared.value = emptyList() },
                                ) { signOut() }
                                Column(
                                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val page by nav.currentBackStackEntryAsState()
                                    TransferPill(
                                        visible = page?.destination?.route != PROGRESS_ROUTE, // it shows the same and more
                                        onOpen = { nav.openProgress(it) },
                                    )
                                    OfflinePill(gh)
                                }
                            }
                        }
                    }

                    crashText?.let { text ->
                        CrashDialog(text) { CrashLog.clear(this@MainActivity); crashText = null }
                    }
                }
                if (locked.value && settings.lockEnabled) {
                    // Covers the page; the lock itself is a window of its own, because an open dialog
                    // (backup codes, for example) would otherwise stay visible above it.
                    Surface(Modifier.fillMaxSize()) {}
                    val zoomed = LocalDensity.current
                    Dialog(
                        onDismissRequest = { moveTaskToBack(true) },
                        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                    ) {
                        (LocalView.current.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
                        CompositionLocalProvider(LocalDensity provides zoomed) {
                            LockScreen(
                                onUnlock = { entry -> settings.unlock(entry).also { if (it == UnlockResult.Ok) locked.value = false } },
                                onBiometricOk = { locked.value = false },
                                onSignOut = { signOut() },
                            )
                        }
                    }
                }
              }
            }
          }
        }
    }
}

@Composable
private fun OfflinePill(gh: GitHub) {
    val offline by gh.offline.collectAsState()
    AnimatedVisibility(
        visible = offline,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 3.dp,
        ) {
            Text(
                "Offline · showing saved data",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun CrashDialog(text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Octavia crashed last time") },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.heightIn(max = 360.dp),
            ) {
                Text(
                    text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Octavia crash report")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                runCatching { context.startActivity(Intent.createChooser(send, "Share crash report")) }
                onDismiss()
            }) { Text("Share") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Dismiss") } },
    )
}

private const val PROGRESS_ROUTE = "progress/{kind}"
private fun NavHostController.openProgress(kind: Transfers.Kind) = navigate("progress/${kind.name}") { launchSingleTop = true }

@Composable
private fun OctaviaNav(
    nav: NavHostController,
    token: String,
    shared: List<Uri>,
    clearShared: () -> Unit,
    onSignOut: () -> Unit,
) {
    // A share arrived: ask which repository it goes to.
    LaunchedEffect(shared) {
        if (shared.isNotEmpty()) nav.navigate("pick") { launchSingleTop = true }
    }
    val e: (String) -> String = { Uri.encode(it) }
    fun repo(owner: String, name: String) = nav.navigate("repo/${e(owner)}/${e(name)}")
    fun user(login: String) = nav.navigate("user/${e(login)}")
    fun people(login: String, following: Boolean) =
        nav.navigate("people/${e(login)}/${if (following) "following" else "followers"}")
    // Ignore a second back tap while the first pop is animating (avoids an empty back stack).
    fun back() { if (nav.previousBackStackEntry != null) nav.popBackStack() }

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
                onIssue = { owner, name, n -> nav.navigate("issue/${e(owner)}/${e(name)}/$n") },
                onCommit = { owner, name, sha -> nav.navigate("commit/${e(owner)}/${e(name)}/${e(sha)}") },
                onRelease = { owner, name, id -> nav.navigate("release/${e(owner)}/${e(name)}/$id") },
                onSignOut = onSignOut,
                onNewRepo = { nav.navigate("newRepo") },
                onSettings = { nav.navigate("settings") },
                onPeople = ::people,
                onProgress = { nav.openProgress(it) },
            )
        }
        composable(PROGRESS_ROUTE) { b ->
            ProgressScreen(
                if (b.arguments?.getString("kind") == Transfers.Kind.Upload.name) Transfers.Kind.Upload else Transfers.Kind.Download,
                onBack = ::back,
            )
        }
        composable("settings") {
            SettingsScreen(onBack = ::back, onSignOut = onSignOut)
        }
        composable("newRepo") {
            NewRepoScreen(
                onBack = ::back,
                onCreated = { r ->
                    nav.navigate("repo/${e(r.owner.login)}/${e(r.name)}") { popUpTo("newRepo") { inclusive = true } }
                },
            )
        }
        composable("repoSettings/{owner}/{name}") { b ->
            val owner = b.arguments?.getString("owner").orEmpty()
            val name = b.arguments?.getString("name").orEmpty()
            RepoSettingsScreen(
                owner, name,
                onBack = ::back,
                // The old repo page is stale after a rename or delete: rebuild from Home.
                onRenamed = { newName -> nav.navigate("repo/${e(owner)}/${e(newName)}") { popUpTo("main") } },
                onDeleted = { nav.popBackStack("main", inclusive = false) },
            )
        }
        composable("deleted/{owner}/{name}") { b ->
            DeletedFilesScreen(b.arguments?.getString("owner").orEmpty(), b.arguments?.getString("name").orEmpty(), onBack = ::back)
        }
        composable("pick") {
            PickRepoScreen(
                count = shared.size,
                onPick = { r -> nav.navigate("repo/${e(r.owner.login)}/${e(r.name)}?share=true") },
                onCancel = { clearShared(); back() },
            )
        }
        composable(
            "repo/{owner}/{name}?share={share}",
            arguments = listOf(navArgument("share") { type = NavType.BoolType; defaultValue = false }),
        ) { b ->
            val owner = b.arguments?.getString("owner").orEmpty()
            val name = b.arguments?.getString("name").orEmpty()
            val sharing = b.arguments?.getBoolean("share") == true
            RepoScreen(
                owner, name,
                shared = if (sharing) shared else emptyList(),
                onSharedDone = clearShared,
                onRelease = { id -> nav.navigate("release/${e(owner)}/${e(name)}/$id") },
                onNewRelease = { nav.navigate("releaseEdit/${e(owner)}/${e(name)}") },
                onSettings = { nav.navigate("repoSettings/${e(owner)}/${e(name)}") },
                onDeletedFiles = { nav.navigate("deleted/${e(owner)}/${e(name)}") },
                onForks = { nav.navigate("forks/${e(owner)}/${e(name)}") },
                onBack = ::back,
                onUser = ::user,
                onFile = { r, item, branch ->
                    nav.navigate("file/${e(r.owner.login)}/${e(r.name)}/${e(branch)}?path=${e(item.path)}&size=${item.size}")
                },
                onCommit = { sha -> nav.navigate("commit/${e(owner)}/${e(name)}/${e(sha)}") },
                onIssue = { n -> nav.navigate("issue/${e(owner)}/${e(name)}/$n") },
            )
        }
        composable(
            "file/{owner}/{name}/{branch}?path={path}&size={size}",
            arguments = listOf(
                navArgument("path") { type = NavType.StringType; defaultValue = "" },
                navArgument("size") { type = NavType.LongType; defaultValue = 0L },
            ),
        ) { b ->
            val a = b.arguments
            FileScreen(
                owner = a?.getString("owner").orEmpty(),
                name = a?.getString("name").orEmpty(),
                branch = a?.getString("branch").orEmpty(),
                path = a?.getString("path").orEmpty(),
                size = a?.getLong("size") ?: 0L,
                token = token,
                onBack = ::back,
            )
        }
        composable(
            "release/{owner}/{name}/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { b ->
            val owner = b.arguments?.getString("owner").orEmpty()
            val name = b.arguments?.getString("name").orEmpty()
            ReleaseScreen(
                owner, name, b.arguments?.getLong("id") ?: 0L,
                onBack = ::back,
                onEdit = { id -> nav.navigate("releaseEdit/${e(owner)}/${e(name)}?id=$id") },
            )
        }
        composable(
            "releaseEdit/{owner}/{name}?id={id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
        ) { b ->
            val owner = b.arguments?.getString("owner").orEmpty()
            val name = b.arguments?.getString("name").orEmpty()
            val id = b.arguments?.getLong("id")?.takeIf { it > 0 }
            ReleaseEditScreen(
                owner, name, id,
                onBack = ::back,
                onSaved = { newId, created ->
                    if (created) {
                        // New draft: go straight to its page so files can be attached.
                        nav.navigate("release/${e(owner)}/${e(name)}/$newId") {
                            popUpTo("releaseEdit/{owner}/{name}?id={id}") { inclusive = true }
                        }
                    } else back()
                },
            )
        }
        composable("people/{login}/{kind}") { b ->
            PeopleScreen(
                login = b.arguments?.getString("login").orEmpty(),
                following = b.arguments?.getString("kind") == "following",
                onBack = ::back,
                onUser = ::user,
            )
        }
        composable("commit/{owner}/{name}/{sha}") { b ->
            CommitScreen(
                b.arguments?.getString("owner").orEmpty(), b.arguments?.getString("name").orEmpty(),
                b.arguments?.getString("sha").orEmpty(), onBack = ::back,
            )
        }
        composable("issue/{owner}/{name}/{number}") { b ->
            IssueScreen(
                b.arguments?.getString("owner").orEmpty(), b.arguments?.getString("name").orEmpty(),
                b.arguments?.getString("number")?.toIntOrNull() ?: 0, onBack = ::back,
            )
        }
        composable("forks/{owner}/{name}") { b ->
            ForksScreen(
                b.arguments?.getString("owner").orEmpty(), b.arguments?.getString("name").orEmpty(),
                onBack = ::back, onRepo = { repo(it.owner.login, it.name) },
            )
        }
        composable("user/{login}") { b ->
            UserScreen(
                login = b.arguments?.getString("login").orEmpty(),
                onBack = ::back,
                onPeople = ::people,
                onRepo = { repo(it.owner.login, it.name) },
            )
        }
    }
}
