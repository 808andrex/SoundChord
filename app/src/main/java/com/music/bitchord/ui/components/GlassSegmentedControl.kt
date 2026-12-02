package com.music.bitchord.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Zenith's iOS 26 Liquid Glass segmented control.
 *
 * Uses [LiquidSegmentedControl] when all segments fit evenly, or switches cleanly
 * to [LiquidScrollSegmentedControl] when localized labels need horizontal room.
 * Callers must gate on `AppVisualTheme.LIQUID_GLASS` so `EDITORIAL_MINIMAL` stays
 * on zero-GPU [PillSegmentedControl].
 */
@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
) {
    if (options.isEmpty()) return
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val inset = with(density) { GLASS_TRACK_PADDING.toPx() }
        val labelPadding = with(density) { GLASS_LABEL_PADDING.toPx() }
        val room = constraints.maxWidth.toFloat() - inset * 2f
        val widest = remember(options, style, measurer, density) {
            options.maxOf { label ->
                measurer.measure(label, style, maxLines = 1, softWrap = false).size.width + labelPadding * 2f
            }
        }
        val label: @Composable (Int, Color) -> Unit = { index, color ->
            Text(
                text = options[index],
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (widest * options.size > room) {
            LiquidScrollSegmentedControl(
                count = options.size,
                selection = selectedIndex,
                onSelect = onSelect,
                minSegmentWidth = with(density) { widest.toDp() },
                enabled = enabled,
                disabled = disabled,
                content = label,
            )
            return@BoxWithConstraints
        }
        LiquidSegmentedControl(
            count = options.size,
            selection = selectedIndex,
            onSelect = onSelect,
            enabled = enabled,
            disabled = disabled,
            content = label,
        )
    }
}

private val GLASS_TRACK_PADDING = 4.dp
private val GLASS_LABEL_PADDING = 18.dp
