package com.adishura.octavia.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.ContributionCalendar
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val CELL = 12.dp
private val GAP = 3.dp
private val LABEL_W = 26.dp
private val MONTH_H = 16.dp

@Composable
fun ContributionCard(state: Load<ContributionCalendar>) {
    ElevatedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp)) {
            when (state) {
                Load.Loading -> Box(Modifier.fillMaxWidth().height(140.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                is Load.Failed -> Text(
                    "Contribution chart unavailable: ${state.message}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                is Load.Done -> {
                    Text(
                        "${"%,d".format(state.value.total)} contributions in the last year",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.size(12.dp))
                    ContributionGrid(state.value)
                    Spacer(Modifier.size(10.dp))
                    Legend()
                }
            }
        }
    }
}

/** Colour steps built from the theme's primary colour, so the chart follows dynamic colour. */
@Composable
private fun levels(): List<Color> {
    val c = MaterialTheme.colorScheme
    return listOf(
        c.surfaceVariant,
        c.primary.copy(alpha = 0.30f),
        c.primary.copy(alpha = 0.55f),
        c.primary.copy(alpha = 0.80f),
        c.primary,
    )
}

private fun level(count: Int, max: Int): Int = when {
    count <= 0 || max <= 0 -> 0
    count >= max * 0.75 -> 4
    count >= max * 0.5 -> 3
    count >= max * 0.25 -> 2
    else -> 1
}

@Composable
private fun ContributionGrid(cal: ContributionCalendar) {
    val colors = levels()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)
    val measurer = rememberTextMeasurer()
    val max = cal.weeks.flatten().maxOfOrNull { it.count } ?: 0
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }

    Row {
        // Day labels stay fixed while the grid scrolls.
        Canvas(Modifier.width(LABEL_W).height(MONTH_H + (CELL + GAP) * 7)) {
            val step = (CELL + GAP).toPx()
            listOf(1 to "Mon", 3 to "Wed", 5 to "Fri").forEach { (row, label) ->
                val y = MONTH_H.toPx() + row * step
                drawText(measurer, label, Offset(0f, y - 1.dp.toPx()), labelStyle)
            }
        }
        Box(Modifier.horizontalScroll(scroll)) {
            val w = (CELL + GAP) * cal.weeks.size
            Canvas(Modifier.width(w).height(MONTH_H + (CELL + GAP) * 7)) {
                val step = (CELL + GAP).toPx()
                val cell = CELL.toPx()
                val radius = CornerRadius(3.dp.toPx())
                var lastMonth = -1
                cal.weeks.forEachIndexed { x, week ->
                    val first = week.firstOrNull() ?: return@forEachIndexed
                    val month = LocalDate.parse(first.date).monthValue
                    if (month != lastMonth && x < cal.weeks.size - 2) {
                        val name = LocalDate.parse(first.date).month
                            .getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        if (lastMonth != -1 || week.size == 7) {
                            drawText(measurer, name, Offset(x * step, 0f), labelStyle)
                        }
                        lastMonth = month
                    }
                    week.forEach { day ->
                        drawRoundRect(
                            color = colors[level(day.count, max)],
                            topLeft = Offset(x * step, MONTH_H.toPx() + day.weekday * step),
                            size = Size(cell, cell),
                            cornerRadius = radius,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend() {
    val colors = levels()
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        colors.forEach {
            Canvas(Modifier.size(CELL).padding(1.dp)) {
                drawRoundRect(it, cornerRadius = CornerRadius(3.dp.toPx()))
            }
        }
        Spacer(Modifier.width(6.dp))
        Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Suppress("unused")
private val shape = RoundedCornerShape(3.dp)
