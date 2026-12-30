package com.adishura.octavia.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

private const val TAB_MS = 240

/**
 * Switches between tabs with a short slide and fade: towards the left when moving to a
 * later tab, towards the right when going back. Each tab keeps its scroll position and
 * typed text while hidden. Follows the system "Remove animations" setting.
 */
@Composable
fun TabSwitch(tab: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    val saved = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = tab,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            val move = tween<androidx.compose.ui.unit.IntOffset>(TAB_MS, easing = FastOutSlowInEasing)
            (slideInHorizontally(move) { dir * it / 6 } + fadeIn(tween(TAB_MS))) togetherWith
                (slideOutHorizontally(move) { -dir * it / 6 } + fadeOut(tween(TAB_MS / 2)))
        },
        label = "tabs",
    ) { t ->
        saved.SaveableStateProvider(t) { content(t) }
    }
}

/**
 * A navigation icon that gives a small, soft pop (about 12%) when its tab is chosen,
 * and fades between its outlined and filled forms. Nothing moves while it stays selected.
 */
@Composable
fun TabIcon(selected: Boolean, icon: androidx.compose.ui.graphics.painter.Painter, filled: androidx.compose.ui.graphics.painter.Painter, label: String) {
    val scale = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    val first = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(selected) {
        // No pop when the screen first appears, only when the user picks the tab.
        if (selected && !first.value) {
            scale.animateTo(1.12f, tween(110, easing = FastOutSlowInEasing))
            scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 500f))
        }
        first.value = false
    }
    androidx.compose.animation.Crossfade(
        targetState = selected,
        animationSpec = tween(TAB_MS / 2),
        modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        label = "tabIcon",
    ) { on ->
        androidx.compose.material3.Icon(if (on) filled else icon, label)
    }
}
