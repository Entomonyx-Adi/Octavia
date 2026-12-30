package com.adishura.octavia.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.AppSettings

val LocalAppSettings = staticCompositionLocalOf<AppSettings> { error("No settings") }

/** Screens at least this wide (after zoom) use the side rail and centred columns. */
val WIDE = 600.dp

/** Keeps reading content in a comfortable centred column on tablets and classroom panels. */
fun Modifier.readable(): Modifier = this
    .fillMaxWidth()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = 880.dp)
