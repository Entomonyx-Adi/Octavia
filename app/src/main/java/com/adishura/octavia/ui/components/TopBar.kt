package com.adishura.octavia.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * The top bar of every screen. Its colour spans the whole width, while its title and buttons line up
 * with the centred content below on tablets and panels. [wide] is for screens whose content is full width.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    wide: Boolean = false,
) = TopBar(title, null, navigationIcon, actions, wide)

/** The same bar, tucking away with [scroll] and tinted once content is under it. */
@ExperimentalMaterial3Api
@Composable
fun TopBar(
    title: @Composable () -> Unit,
    scroll: TopAppBarScrollBehavior?,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    wide: Boolean = false,
) {
    val scrolled = (scroll?.state?.overlappedFraction ?: 0f) > 0.01f
    val colour by animateColorAsState(
        if (scrolled) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface,
        label = "bar colour",
    )
    Box(Modifier.fillMaxWidth().background(colour)) {
        TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scroll,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
            modifier = if (wide) Modifier else Modifier.readable(),
        )
    }
}
