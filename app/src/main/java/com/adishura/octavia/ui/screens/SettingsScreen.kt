package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.saveable.rememberSaveable
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.data.expiryText
import com.adishura.octavia.data.DELETED_REPOS_URL
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.alpha
import com.adishura.octavia.ui.components.BiometricLock
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import kotlin.math.roundToInt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.ZOOM_STEPS
import com.adishura.octavia.data.RELOCK_MINUTES
import com.adishura.octavia.data.LockMode
import com.adishura.octavia.data.Totp
import com.adishura.octavia.data.GuardMethod
import com.adishura.octavia.ui.components.GuardPrompt
import com.adishura.octavia.ui.components.rememberGuard
import com.adishura.octavia.data.UnlockResult
import androidx.compose.ui.graphics.asImageBitmap
import com.adishura.octavia.data.pinProblem
import com.adishura.octavia.ui.components.LocalAppSettings
import com.adishura.octavia.ui.components.OctaviaIcons
import com.adishura.octavia.ui.components.readable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onSignOut: () -> Unit) {
    val settings = LocalAppSettings.current
    val context = LocalContext.current
    var bioError by remember { mutableStateOf<String?>(null) }
    var setPin by remember { mutableStateOf(false) }
    var linkAuth by remember { mutableStateOf(false) }
    /** CODE or BOTH while linking an authenticator for major actions. */
    var linkGuard by remember { mutableStateOf<GuardMethod?>(null) }
    var backupCodes by remember { mutableStateOf<List<String>?>(null) }
    val guard = rememberGuard()
    val bioProblem = remember { BiometricLock.problem(context) }
    var guardBioError by remember { mutableStateOf<String?>(null) }
    // Sets up [m]; a fingerprint method is checked once first so nobody turns on something that can't pass.
    fun setUpGuard(m: GuardMethod) {
        guardBioError = null
        when {
            m == GuardMethod.OFF -> settings.clearGuard()
            m.usesBiometric -> BiometricLock.prompt(context, "Confirm to use your fingerprint for major actions") { ok, msg ->
                when {
                    !ok -> guardBioError = msg
                    m.usesCode -> linkGuard = m
                    else -> settings.setGuard(m, null)
                }
            }
            else -> linkGuard = m
        }
    }
    // Changing or turning off needs the current confirmation, otherwise it would be easy to bypass.
    fun chooseGuard(m: GuardMethod) {
        if (m == settings.guardMethod) return
        if (!settings.guardOn) setUpGuard(m)
        else guard.confirm(if (m == GuardMethod.OFF) "Turn off confirmation for major actions" else "Change how major actions are confirmed") { setUpGuard(m) }
    }
    var confirmSignOut by remember { mutableStateOf(false) }
    var editCover by rememberSaveable { mutableStateOf(false) }
    /** null = the list of categories; otherwise one of [PAGES]. */
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = page != null) { page = parentOf(page) }
    // Zoom is applied when the finger lifts: rescaling the whole app mid-drag would jump under the finger.
    var zoomIndex by remember(settings.zoom) { mutableFloatStateOf(ZOOM_STEPS.indexOf(settings.zoom).coerceAtLeast(0).toFloat()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(PAGES.firstOrNull { it.key == page }?.title ?: "Settings") },
                navigationIcon = { IconButton(onClick = { if (page != null) page = parentOf(page) else onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = depthOf(targetState) > depthOf(initialState)
                (slideInHorizontally { w -> if (forward) w / 4 else -w / 4 } + fadeIn()) togetherWith
                    (slideOutHorizontally { w -> if (forward) -w / 4 else w / 4 } + fadeOut())
            },
            label = "settings page",
        ) { p ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).readable().padding(bottom = 24.dp)) {
            when (p) {
                null -> SettingsHome(
                    appearance = "Zoom ${(settings.zoom * 100).toInt()}% · " + if (settings.wallpaperColours && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Wallpaper colours" else "Indigo",
                    home = if (settings.coverStamp != 0L) "Cover photo set" else "No cover photo",
                    security = "App lock: ${lockName(settings.lockMode)} · Major actions: ${guardName(settings.guardMethod)}",
                    account = "Deleted repositories, sign out",
                    about = "Octavia ${appVersion(context)}",
                    onOpen = { page = it },
                )
                "appearance" -> {
                Section(OctaviaIcons.ZoomIn, "Zoom", "Bigger text and buttons, for panels.") {
                    StepSlider(
                        label = "Size",
                        value = "${(ZOOM_STEPS[zoomIndex.roundToInt()] * 100).toInt()}%",
                        index = zoomIndex,
                        count = ZOOM_STEPS.size,
                        ticks = ZOOM_STEPS.map { "${(it * 100).toInt()}" },
                        onChange = { zoomIndex = it },
                        onDone = { settings.changeZoom(ZOOM_STEPS[zoomIndex.roundToInt()]) },
                    )
                }
                SectionDivider()
                val canUseWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                Section(OctaviaIcons.Palette, "Colours", null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Wallpaper colours", Modifier.weight(1f).padding(end = 16.dp), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = settings.wallpaperColours && canUseWallpaper,
                            onCheckedChange = settings::changeWallpaperColours,
                            enabled = canUseWallpaper,
                        )
                    }
                    Note(if (canUseWallpaper) "Off uses Octavia indigo." else "Not available on this Android version.", BelowSwitch)
                }
                }
                "home" -> {
                Section(OctaviaIcons.Photos, "Cover photo", null) {
                    Note("Shown behind your profile on Home. Kept on this phone only.")
                    LinkRow(if (settings.coverStamp != 0L) "Change or remove" else "Choose a photo") { editCover = true }
                }
                }
                "security" -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            CategoryRow(OctaviaIcons.Devices, "Signed-in apps", "This device's token, and access on GitHub") { page = "apps" }
                        }
                    }
                Section(Icons.Outlined.Lock, "App lock", null) {
                    LockRow(OctaviaIcons.LockOpen, "Off", null, settings.lockMode == LockMode.OFF) { settings.clearLock() }
                    LockRow(OctaviaIcons.Dialpad, "PIN", null, settings.lockMode == LockMode.PIN) { setPin = true }
                    LockRow(
                        OctaviaIcons.Shield, "Authenticator", "Stratum, Aegis or any 2FA app",
                        settings.lockMode == LockMode.AUTHENTICATOR,
                    ) { linkAuth = true }
                    LockRow(
                        OctaviaIcons.Fingerprint, "Fingerprint or face",
                        bioError ?: bioProblem ?: "Your phone's screen lock works too",
                        settings.lockMode == LockMode.BIOMETRIC,
                        enabled = bioProblem == null,
                    ) {
                        bioError = null
                        // Turn it on only after one successful check, so nobody locks themselves out.
                        BiometricLock.prompt(context, "Confirm to turn on biometric unlock") { ok, msg ->
                            if (ok) settings.setBiometric() else bioError = msg
                        }
                    }

                    if (settings.lockEnabled) {
                        Spacer(Modifier.size(12.dp))
                        var relockIndex by remember(settings.relockMinutes) {
                            mutableFloatStateOf(RELOCK_MINUTES.indexOf(settings.relockMinutes).coerceAtLeast(0).toFloat())
                        }
                        StepSlider(
                            label = "Lock again after",
                            value = relockText(RELOCK_MINUTES[relockIndex.roundToInt()]),
                            index = relockIndex,
                            count = RELOCK_MINUTES.size,
                            ticks = RELOCK_MINUTES.map { if (it == 0) "Now" else if (it == 60) "1h" else "$it" },
                            onChange = { relockIndex = it; settings.changeRelock(RELOCK_MINUTES[it.roundToInt()]) },
                            onDone = {},
                        )
                        if (settings.relockMinutes == 0) {
                            Spacer(Modifier.size(6.dp))
                            Note("Locks whenever you leave Octavia, even briefly for the file picker.")
                        }
                        when (settings.lockMode) {
                            LockMode.PIN -> LinkRow("Change PIN") { setPin = true }
                            LockMode.AUTHENTICATOR -> LinkRow("Link a different authenticator") { linkAuth = true }
                            LockMode.BIOMETRIC, LockMode.OFF -> {}
                        }
                    }
                }
                SectionDivider()
                Section(OctaviaIcons.Shield, "Confirm major actions", "Asked before renaming, archiving, changing visibility of or deleting a repository, and deleting releases or their files.") {
                    LockRow(OctaviaIcons.LockOpen, "Off", null, settings.guardMethod == GuardMethod.OFF) { chooseGuard(GuardMethod.OFF) }
                    LockRow(
                        OctaviaIcons.Dialpad, "Authenticator code", "Aegis, Stratum, 2FAS or any 2FA app",
                        settings.guardMethod == GuardMethod.CODE,
                    ) { chooseGuard(GuardMethod.CODE) }
                    LockRow(
                        OctaviaIcons.Fingerprint, "Fingerprint or face", bioProblem ?: "Quickest when your authenticator is on this phone",
                        settings.guardMethod == GuardMethod.FINGERPRINT, enabled = bioProblem == null,
                    ) { chooseGuard(GuardMethod.FINGERPRINT) }
                    LockRow(
                        OctaviaIcons.Shield, "Both", bioProblem ?: "Fingerprint, then a code",
                        settings.guardMethod == GuardMethod.BOTH, enabled = bioProblem == null,
                    ) { chooseGuard(GuardMethod.BOTH) }
                    guardBioError?.let { Note(it, Modifier.padding(top = 6.dp)) }
                    if (settings.guardOn) {
                        Note(
                            "One confirmation covers 30 seconds, so several deletes in a row ask once." +
                                if (settings.guardMethod.usesCode) " ${settings.backupLeft} backup codes left." else "",
                            Modifier.padding(top = 6.dp),
                        )
                        if (settings.guardMethod.usesCode) LinkRow("Make new backup codes") {
                            guard.confirm("Make new backup codes. The old ones stop working.") { backupCodes = settings.renewBackupCodes() }
                        }
                    }
                    Note("This protects Octavia on this phone. Also turn on two-factor sign-in on GitHub to protect your account itself.", Modifier.padding(top = 6.dp))
                }
                }
                "account" -> {
                Section(Icons.Outlined.Person, "Account", null) {
                    LinkRow("Deleted repositories") { openUrl(context, DELETED_REPOS_URL) }
                    Text(
                        "GitHub keeps deleted repositories for 90 days. Restore them there.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { confirmSignOut = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_logout), null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(14.dp))
                        Text("Sign out", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                    }
                }
                }
                "about" -> AboutPage()
                "apps" -> SignedInAppsPage()
            }
        }
        }
    }

    if (setPin) SetPinDialog(onDone = { pin -> settings.setPin(pin); setPin = false }, onCancel = { setPin = false })
    if (linkAuth) LinkAuthenticatorDialog(onCancel = { linkAuth = false }, existing = remember { settings.existingAuthenticatorSecret() }) { secret, step ->
        if (settings.setAuthenticator(secret, step)) { linkAuth = false; null } else "Couldn't store the key securely on this device."
    }
    linkGuard?.let { m ->
        LinkAuthenticatorDialog(
            onCancel = { linkGuard = null },
            account = "Octavia actions",
            title = "Link an authenticator for major actions",
            purpose = com.adishura.octavia.data.AppSettings.PENDING_GUARD,
            existing = remember { settings.existingAuthenticatorSecret() },
        ) { secret, step ->
            val codes = settings.setGuard(m, secret, step)
            if (codes == null) "Couldn't store the key securely on this device." else { linkGuard = null; backupCodes = codes; null }
        }
    }
    GuardPrompt(guard)
    if (editCover) CoverDialog(onDismiss = { editCover = false })
    backupCodes?.let { codes -> BackupCodesDialog(codes) { backupCodes = null } }
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out?") },
        text = { Text("Your token will be removed from this device.") },
        confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
    )
}

private class SettingsPage(val key: String, val title: String, val icon: @Composable () -> ImageVector)

private val PAGES = listOf(
    SettingsPage("appearance", "Appearance") { OctaviaIcons.Palette },
    SettingsPage("home", "Home") { Icons.Outlined.Home },
    SettingsPage("security", "Security") { OctaviaIcons.Shield },
    SettingsPage("account", "Account") { Icons.Outlined.Person },
    SettingsPage("about", "About") { Icons.Outlined.Info },
    SettingsPage("apps", "Signed-in apps") { OctaviaIcons.Devices },
)

/** Where Back goes from each page: sub-pages return to their category, categories to the list. */
private fun parentOf(page: String?): String? = when (page) {
    "apps" -> "security"
    else -> null
}

private fun depthOf(page: String?): Int = when (page) { null -> 0; "apps" -> 2; else -> 1 }

private fun lockName(m: LockMode) = when (m) {
    LockMode.OFF -> "Off"
    LockMode.PIN -> "PIN"
    LockMode.AUTHENTICATOR -> "Authenticator"
    LockMode.BIOMETRIC -> "Fingerprint"
}

private fun guardName(m: GuardMethod) = when (m) {
    GuardMethod.OFF -> "Off"
    GuardMethod.CODE -> "Code"
    GuardMethod.FINGERPRINT -> "Fingerprint"
    GuardMethod.BOTH -> "Fingerprint and code"
}

private fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

/** The first Settings screen: categories in rounded groups, each with a tinted icon and what it's set to now. */
@Composable
private fun SettingsHome(appearance: String, home: String, security: String, account: String, about: String, onOpen: (String) -> Unit) {
    val summary = mapOf("appearance" to appearance, "home" to home, "security" to security, "account" to account, "about" to about)
    val groups = listOf(listOf("appearance", "home"), listOf("security", "account"), listOf("about"))
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        groups.forEach { keys ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    keys.forEach { key ->
                        val pg = PAGES.first { it.key == key }
                        CategoryRow(pg.icon(), pg.title, summary.getValue(key)) { onOpen(key) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(icon: ImageVector, title: String, summary: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape, modifier = Modifier.size(42.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Logo, version, links and credits. */
@Composable
private fun AboutPage() {
    val context = LocalContext.current
    // The README banner, fetched from the repository so it changes when the banner there does.
    // Cached by Coil; the logo stands in when offline or while it loads.
    var bannerOk by remember { mutableStateOf(true) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
    ) {
        if (bannerOk) {
            coil.compose.SubcomposeAsyncImage(
                model = coil.request.ImageRequest.Builder(context).data(BANNER_URL).crossfade(true).build(),
                contentDescription = "Octavia banner",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(1774f / 886f).clickable { openUrl(context, ABOUT_REPO) },
                loading = { AboutLogo() },
                error = { bannerOk = false },
            )
        } else {
            AboutLogo()
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "${appVersion(context)} · ${com.adishura.octavia.BuildConfig.RELEASE_NAME}",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.padding(vertical = 6.dp)) {
            CategoryRow(OctaviaIcons.Fork, "Source code", "github.com/Entomonyx-Adi/Octavia") { openUrl(context, ABOUT_REPO) }
            CategoryRow(Icons.Outlined.Info, "Changelog", "What changed in each release") { openUrl(context, "$ABOUT_REPO/blob/main/CHANGELOG.md") }
            CategoryRow(OctaviaIcons.Folder, "Licence", "Apache License 2.0") { openUrl(context, "$ABOUT_REPO/blob/main/LICENSE") }
        }
    }
    Spacer(Modifier.size(16.dp))
    Section(Icons.Outlined.Person, "Credits", null) {
        listOf(
            "Development and Design" to "Claude Opus 5.5",
            "Concept and Testing" to "Aditya Sai Prasad",
        ).forEach { (role, who) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(who, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(role, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Note("Not affiliated with or endorsed by GitHub.", Modifier.padding(top = 8.dp))
    }
}

/**
 * GitHub gives apps no way to list or remove tokens and authorised apps (that API was removed in
 * November 2020), so this page opens the three places on the website where they are managed.
 */
@Composable
private fun SignedInAppsPage() {
    val context = LocalContext.current
    ThisDeviceCard()
    Note(
        "GitHub doesn't let apps see your other devices, so these open on the website, where you can also remove access.",
        Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp),
    )
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(vertical = 6.dp)) {
            CategoryRow(OctaviaIcons.Devices, "Authorised apps", "Apps you signed in to with GitHub") { openUrl(context, "https://github.com/settings/applications") }
            CategoryRow(OctaviaIcons.Key, "Access tokens", "Tokens for apps, git and scripts") { openUrl(context, "https://github.com/settings/tokens") }
            CategoryRow(OctaviaIcons.Computer, "Browsers and devices", "Where you're signed in to the website") { openUrl(context, "https://github.com/settings/sessions") }
        }
    }
}

/** The token on this device: account, how it signed in, expiry and permissions. */
@Composable
private fun ThisDeviceCard() {
    val gh = LocalGitHub.current
    var reload by remember { mutableIntStateOf(0) }
    val info = rememberLoad("tokenInfo", reload) { gh.tokenInfo() }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("This device", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            when (info) {
                Load.Loading -> Text("Asking GitHub…", color = quiet)
                is Load.Failed -> {
                    Text(info.message, color = quiet)
                    LinkRow("Try again") { reload++ }
                }
                is Load.Done -> {
                    val t = info.value
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(t.avatarUrl, 42)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("@${t.login}", style = MaterialTheme.typography.titleMedium)
                            Text("${Build.MODEL} · ${t.kind}", style = MaterialTheme.typography.bodyMedium, color = quiet)
                        }
                    }
                    val (expiry, soon) = expiryText(t.expires)
                    Text(expiry, style = MaterialTheme.typography.bodyLarge, color = if (soon) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    Column {
                        Text("Permissions", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            t.permissions?.let { p -> if (p.isEmpty()) "None: public information only" else p.joinToString("\n") }
                                ?: "GitHub doesn't list them for this kind of token. Open Access tokens below.",
                            style = MaterialTheme.typography.bodyMedium, color = quiet,
                        )
                    }
                }
            }
        }
    }
}

private const val ABOUT_REPO = "https://github.com/Entomonyx-Adi/Octavia"
private const val BANNER_URL = "https://raw.githubusercontent.com/Entomonyx-Adi/Octavia/main/assets/banner/banner.png"

/** Stand-in for the banner: logo, name and tagline. */
@Composable
private fun AboutLogo() {
    Column(
        Modifier.fillMaxWidth().aspectRatio(1774f / 886f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(R.drawable.ic_octavia_logo), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
        Spacer(Modifier.size(10.dp))
        Text("Octavia", style = MaterialTheme.typography.headlineSmall)
        Text("Your GitHub, in Material You", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun relockText(min: Int) = when (min) {
    0 -> "Every time"
    60 -> "1 hour"
    else -> "$min min"
}

private val INDENT = 36.dp

/** Section: small icon + title, content indented under the title. No card outline. */
@Composable
private fun Section(icon: ImageVector, title: String, note: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.padding(start = INDENT, top = 10.dp)) {
            note?.let { Note(it); Spacer(Modifier.size(8.dp)) }
            content()
        }
    }
}

@Composable
private fun SectionDivider() = HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Room between a switch row and the note under it, so a label that wraps to two lines doesn't touch the note. */
private val BelowSwitch = Modifier.padding(top = 6.dp)

/** Slider with fixed stops, its value on the right and stop labels underneath. */
@Composable
private fun StepSlider(
    label: String,
    value: String,
    index: Float,
    count: Int,
    ticks: List<String>,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
    Slider(
        value = index,
        onValueChange = { onChange(it.roundToInt().toFloat()) },
        onValueChangeFinished = onDone,
        valueRange = 0f..(count - 1).toFloat(),
        steps = (count - 2).coerceAtLeast(0),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        ticks.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** One choice in a plain list, with a radio dot. */
@Composable
private fun LockRow(icon: ImageVector, title: String, subtitle: String?, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .selectable(selected = selected, enabled = enabled, onClick = onClick, role = Role.RadioButton)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

@Composable
private fun LinkRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.primary)
    }
}

/** Two-step PIN entry: type, then repeat. */
@Composable
private fun SetPinDialog(onDone: (String) -> Unit, onCancel: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (first == null) "Choose a PIN" else "Repeat the PIN") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                PinDots(entry.length)
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                Spacer(Modifier.size(8.dp))
                PinPad(
                    onDigit = { if (entry.length < 8) { entry += it; message = null } },
                    onDelete = { entry = entry.dropLast(1) },
                    onEnter = {
                        val problem = pinProblem(entry)
                        when {
                            problem != null -> message = problem
                            first == null -> { first = entry; entry = "" }
                            entry == first -> onDone(entry)
                            else -> { message = "PINs didn't match. Start again."; first = null; entry = "" }
                        }
                    },
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
fun PinDots(count: Int, slots: Int = 4) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        repeat(maxOf(slots, count)) { i ->
            Surface(
                shape = CircleShape,
                color = if (i < count) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(14.dp),
            ) {}
        }
    }
}

/** Large number pad, easy to hit on a phone or a wall-mounted panel. */
@Composable
fun PinPad(onDigit: (String) -> Unit, onDelete: () -> Unit, onEnter: () -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "OK"))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { k ->
                    val action = when (k) { "⌫" -> onDelete; "OK" -> onEnter; else -> ({ onDigit(k) }) }
                    if (k == "OK") Button(onClick = action, modifier = Modifier.size(72.dp, 56.dp)) { Text(k) }
                    else FilledTonalButton(onClick = action, modifier = Modifier.size(72.dp, 56.dp)) {
                        Text(k, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun LockScreen(onUnlock: (String) -> UnlockResult, onBiometricOk: () -> Unit, onSignOut: () -> Unit) {
    val settings = LocalAppSettings.current
    if (settings.lockMode == LockMode.BIOMETRIC) return BiometricLockScreen(onBiometricOk, onSignOut)
    val auth = settings.lockMode == LockMode.AUTHENTICATOR
    val max = if (auth) 6 else 8
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    fun submit() {
        message = when (val r = onUnlock(entry)) {
            UnlockResult.Ok -> null
            UnlockResult.Wrong -> if (auth) "That code didn't match. Use the newest one." else "Wrong PIN. Try again."
            UnlockResult.Used -> "That code was just used. Wait for the next one."
            is UnlockResult.Wait -> "Too many tries. Wait ${r.seconds} seconds."
        }
        entry = ""
    }
    Surface(Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(24.dp)) {
                Icon(painterResource(R.drawable.ic_octavia_logo), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
                Text("Octavia is locked", style = MaterialTheme.typography.headlineSmall)
                Text(
                    message ?: if (auth) "Enter the 6-digit code from your authenticator app" else "Enter your PIN",
                    color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                PinDots(entry.length, if (auth) 6 else 4)
                PinPad(
                    onDigit = {
                        if (entry.length < max) { entry += it; message = null }
                        if (auth && entry.length == 6) submit()
                    },
                    onDelete = { entry = entry.dropLast(1) },
                    onEnter = ::submit,
                )
                TextButton(onClick = { confirmSignOut = true }) { Text(if (auth) "Lost your phone? Sign out instead" else "Forgot it? Sign out instead") }
            }
        }
    }
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out instead?") },
        text = { Text("Your token and the lock are removed from this device. Sign in again with a token to keep using Octavia.") },
        confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
    )
}

/** Lock screen for fingerprint or face: opens Android's prompt straight away, with a button to try again. */
@Composable
private fun BiometricLockScreen(onOk: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    fun ask() {
        message = BiometricLock.problem(context)?.let { "$it. Sign out to get back in." }
        if (message == null) BiometricLock.prompt(context, "Use your fingerprint, face or screen lock") { ok, msg ->
            if (ok) onOk() else message = msg
        }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(250) // let the window come to the front first
        ask()
    }
    Surface(Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(24.dp)) {
                Icon(painterResource(R.drawable.ic_octavia_logo), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
                Text("Octavia is locked", style = MaterialTheme.typography.headlineSmall)
                Text(
                    message ?: "Use your fingerprint, face or screen lock",
                    color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.size(8.dp))
                FilledTonalButton(onClick = ::ask) {
                    Icon(OctaviaIcons.Fingerprint, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock")
                }
                TextButton(onClick = { confirmSignOut = true }) { Text("Can't unlock? Sign out instead") }
            }
        }
    }
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out instead?") },
        text = { Text("Your token and the lock are removed from this device. Sign in again with a token to keep using Octavia.") },
        confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
    )
}

/** Shows a QR code for an authenticator app, then asks for one code to prove it's linked. */
@Composable
private fun LinkAuthenticatorDialog(
    onCancel: () -> Unit,
    account: String = "GitHub on Android",
    title: String = "Link your authenticator",
    /** Which half-linked key to reuse: [AppSettings.PENDING_LOCK] or [AppSettings.PENDING_GUARD]. */
    purpose: String = com.adishura.octavia.data.AppSettings.PENDING_LOCK,
    /** A key already in the authenticator: offered first, so no new entry is needed. */
    existing: ByteArray? = null,
    /** Stores the secret; [step] is the code's time step, so the same code can't be used again. Returns an error, or null when done. */
    onLinked: (secret: ByteArray, step: Long) -> String?,
) {
    var reuse by rememberSaveable { mutableStateOf(existing != null) }
    if (reuse && existing != null) {
        ReuseAuthenticatorDialog(existing, onCancel, onNew = { reuse = false }, onLinked = onLinked)
        return
    }
    val context = LocalContext.current
    val settings = LocalAppSettings.current
    // Same key every time this opens until linking finishes, so no duplicate entries with different codes.
    val secret = remember(purpose) { settings.pendingSecret(purpose) }
    var sent by rememberSaveable { mutableStateOf(false) }
    val key = remember { Totp.base32Encode(secret) }
    val link = remember { Totp.uri(key, account) }
    val qr = remember { qrBitmap(link, 640) }
    var noApp by remember { mutableStateOf(false) }
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var step by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (step == 0) title else "Enter a code to finish") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                if (step == 0) {
                    Text("Authenticator on this phone? Tap the button, then tap Save in the authenticator and come back. On another device, scan the code.", textAlign = TextAlign.Center)
                    androidx.compose.material3.FilledTonalButton(onClick = {
                        noApp = false
                        try {
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link)))
                            sent = true
                        } catch (_: android.content.ActivityNotFoundException) {
                            noApp = true
                        }
                    }) { Text(if (sent) "Open again" else "Open in authenticator app") }
                    if (sent) Text(
                        "Already sent. Saved it? Tap Next. Opening again would add a second copy of the same entry.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                    if (noApp) Text(
                        "No app opened the link. Scan the code or type the key below.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    )
                    Surface(color = androidx.compose.ui.graphics.Color.White, shape = MaterialTheme.shapes.medium) {
                        androidx.compose.foundation.Image(qr, "QR code for your authenticator app", Modifier.padding(8.dp).size(220.dp))
                    }
                    Text("Can't scan? Enter this key:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            key.chunked(4).joinToString(" "),
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    Text("Type the 6-digit code your app now shows for $account (it may be listed under Octavia). No entry? Go back and save it in the authenticator first.", textAlign = TextAlign.Center)
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                    PinDots(entry.length, 6)
                    PinPad(
                        onDigit = {
                            if (entry.length < 6) { entry += it; message = null }
                            if (entry.length == 6) {
                                val step = Totp.matchStep(secret, entry, System.currentTimeMillis() / 1000)
                                if (step != null) {
                                    onLinked(secret, step)?.let { message = it }
                                } else {
                                    message = "That code didn't match. Check the panel's clock is correct, then try the newest code."
                                }
                                entry = ""
                            }
                        },
                        onDelete = { entry = entry.dropLast(1) },
                        onEnter = {},
                    )
                }
            }
        },
        confirmButton = { if (step == 0) TextButton(onClick = { step = 1 }) { Text("Next") } else TextButton(onClick = { step = 0; entry = ""; message = null }) { Text("Back") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/** Octavia already has an entry in the authenticator: confirm it with one code instead of adding another. */
@Composable
private fun ReuseAuthenticatorDialog(
    secret: ByteArray,
    onCancel: () -> Unit,
    onNew: () -> Unit,
    onLinked: (secret: ByteArray, step: Long) -> String?,
) {
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Use your Octavia entry") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                Text(
                    "Your authenticator already has a Octavia entry. Type the code it shows now. No new entry is added.",
                    textAlign = TextAlign.Center,
                )
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                PinDots(entry.length, 6)
                PinPad(
                    onDigit = {
                        if (entry.length < 6) { entry += it; message = null }
                        if (entry.length == 6) {
                            val step = Totp.matchStep(secret, entry, System.currentTimeMillis() / 1000)
                            message = if (step != null) onLinked(secret, step)
                            else "That code didn't match this phone's Octavia entry. Try the newest code, or tap New entry instead if you deleted it."
                            entry = ""
                        }
                    },
                    onDelete = { entry = entry.dropLast(1) },
                    onEnter = {},
                )
            }
        },
        confirmButton = { TextButton(onClick = onNew) { Text("New entry instead") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/** Shown once: the backup codes for when the authenticator isn't to hand. */
@Composable
private fun BackupCodesDialog(codes: List<String>, onDone: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Save your backup codes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("If you lose your authenticator, each of these works once instead of a code. They're shown only now.")
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(
                        codes.chunked(2).joinToString("\n") { it.joinToString("     ") },
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
                Text(
                    "Keep them somewhere other than this phone, like paper or a password manager.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("I've saved them") } },
        dismissButton = {
            TextButton(onClick = {
                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Octavia backup codes", codes.joinToString("\n")))
            }) { Text("Copy") }
        },
    )
}

/** Renders text as a black-on-white QR code. */
private fun qrBitmap(text: String, size: Int): androidx.compose.ui.graphics.ImageBitmap {
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(
        text, com.google.zxing.BarcodeFormat.QR_CODE, size, size,
        mapOf(com.google.zxing.EncodeHintType.MARGIN to 1),
    )
    val pixels = IntArray(size * size) { i -> if (matrix.get(i % size, i / size)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}
