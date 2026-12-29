package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.height
import com.adishura.octavia.ui.components.OctaviaIcons
import com.adishura.octavia.ui.components.LocalAppSettings
import com.adishura.octavia.data.COVER_H
import com.adishura.octavia.data.COVER_W
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.ContributionCalendar
import com.adishura.octavia.data.User
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.ContributionCard
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.compact

/** Profile header and contribution chart, shared by Home and other users' pages. */
fun LazyListScope.profileItems(
    user: User,
    contributions: Load<ContributionCalendar>,
    reposTitle: String,
    onCover: (() -> Unit)? = null,
    onPeople: ((following: Boolean) -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    item(key = "__header") { ProfileHeader(user, onCover, onPeople, action) }
    if (user.type == "User") item(key = "__chart") { ContributionCard(contributions) }
    item(key = "__title") {
        Text(
            reposTitle,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
        )
    }
}

/** Your cover photo (kept on this phone), or a quiet "Add cover photo" placeholder. Tap to change. */
@Composable
private fun CoverBanner(onClick: () -> Unit) {
    val settings = LocalAppSettings.current
    val stamp = settings.coverStamp
    // Banner shape on phones, but never taller than 180 dp on wide panels.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
    val height = minOf(maxWidth * COVER_H / COVER_W, 180.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClickLabel = "Change cover photo", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (stamp != 0L) {
            coil.compose.AsyncImage(
                model = coil.request.ImageRequest.Builder(LocalContext.current)
                    .data(settings.coverFile)
                    .memoryCacheKey("cover-$stamp")
                    .diskCachePolicy(coil.request.CachePolicy.DISABLED)
                    .build(),
                contentDescription = "Cover photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(OctaviaIcons.AddPhoto, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text("Add cover photo", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        }
    }
}
}

@Composable
private fun ProfileHeader(
    user: User,
    onCover: (() -> Unit)?,
    onPeople: ((following: Boolean) -> Unit)?,
    action: (@Composable () -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        if (onCover != null) {
            CoverBanner(onCover)
            Spacer(Modifier.size(16.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(user.avatarUrl, 76)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(user.name ?: user.login, style = MaterialTheme.typography.headlineSmall)
                Text("@${user.login}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        user.bio?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.size(12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        val meta = listOfNotNull(user.company, user.location, user.blog?.takeIf { it.isNotBlank() })
        if (meta.isNotEmpty()) {
            Spacer(Modifier.size(8.dp))
            Text(meta.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Stat(compact(user.followers), "followers", onPeople?.let { { it(false) } })
            Spacer(Modifier.width(12.dp))
            Stat(compact(user.following), "following", onPeople?.let { { it(true) } })
            Spacer(Modifier.width(12.dp))
            Stat(compact(user.publicRepos), "repos", null)
        }
        action?.let {
            Spacer(Modifier.size(12.dp))
            it()
        }
    }
}

@Composable
private fun Stat(value: String, label: String, onClick: (() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = "Show $label", onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
