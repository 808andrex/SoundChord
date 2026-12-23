package com.music.bitchord.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.CanvasProvider
import com.music.bitchord.ui.melodic.MelodicSheetPillButton
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import com.music.bitchord.ui.player.edgeScrollSpeed

/**
 * Reorderable, toggleable list of animated cover / Canvas providers presented
 * as a standardized [ModalBottomSheet] matching Melodic Dark & Liquid Glass.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanvasProvidersDialog(
    onDismiss: () -> Unit,
) {
    val selected by AppSettings.enabledCanvasProviders.collectAsStateWithLifecycle()
    val savedOrder by AppSettings.canvasProviderOrder.collectAsStateWithLifecycle()
    val spdcToken by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val hasSpotifySession = spdcToken.isNotBlank()
    val palette = rememberMelodicSettingsPalette()
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardBg,
        contentColor = palette.textPrimary,
        shape = sheetShape,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.canvas_providers),
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.canvas_providers_order),
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            Spacer(Modifier.height(14.dp))

            val visibleOrder = savedOrder.filter { it != CanvasProvider.TIDAL }
            val visibleSelected = if (hasSpotifySession) {
                selected - CanvasProvider.TIDAL
            } else {
                selected - CanvasProvider.TIDAL - CanvasProvider.SPOTIFY
            }
            ReorderableCanvasProviderList(
                order = visibleOrder,
                selected = visibleSelected,
                hasSpotifySession = hasSpotifySession,
                onReorder = AppSettings::setCanvasProviderOrder,
                onToggle = { provider ->
                    if (provider == CanvasProvider.SPOTIFY && !hasSpotifySession) {
                        return@ReorderableCanvasProviderList
                    }
                    val checked = provider in visibleSelected
                    if (checked && visibleSelected.size <= 1) return@ReorderableCanvasProviderList
                    AppSettings.setEnabledCanvasProviders(
                        if (checked) visibleSelected - provider else visibleSelected + provider,
                    )
                },
            )

            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MelodicSheetPillButton(
                    label = stringResource(R.string.reset_to_default),
                    palette = palette,
                    onClick = AppSettings::resetCanvasProviderSettings,
                    modifier = Modifier.weight(1f),
                )
                MelodicSheetPillButton(
                    label = stringResource(R.string.done),
                    palette = palette,
                    primary = true,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ReorderableCanvasProviderList(
    order: List<CanvasProvider>,
    selected: Set<CanvasProvider>,
    hasSpotifySession: Boolean,
    onReorder: (List<CanvasProvider>) -> Unit,
    onToggle: (CanvasProvider) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    var liveOrder by remember(order) { mutableStateOf(order) }
    var draggedProvider by remember { mutableStateOf<CanvasProvider?>(null) }
    var totalDrag by remember { mutableFloatStateOf(0f) }
    var startIndex by remember { mutableIntStateOf(0) }
    var pitchPx by remember { mutableFloatStateOf(0f) }
    var lockedPitchPx by remember { mutableFloatStateOf(0f) }

    val scrollState = rememberScrollState()
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    val autoScroll = remember { CanvasDragAutoScroll() }
    val density = LocalDensity.current
    val edgeZonePx = with(density) { PROVIDER_EDGE_SCROLL_ZONE.toPx() }
    val edgeSpeedPx = with(density) { PROVIDER_EDGE_SCROLL_SPEED.toPx() }

    fun advanceDrag(delta: Float) {
        val provider = draggedProvider ?: return
        val pitch = lockedPitchPx
        if (pitch <= 0f) return
        var index = liveOrder.indexOf(provider)
        if (index < 0) return

        totalDrag = (totalDrag + delta).coerceIn(
            -startIndex * pitch,
            (liveOrder.lastIndex - startIndex) * pitch,
        )

        while (true) {
            val travelled = totalDrag / pitch
            val moved = (index - startIndex).toFloat()
            if (travelled > moved + SWAP_THRESHOLD && index < liveOrder.lastIndex) {
                liveOrder = liveOrder.toMutableList().apply { add(index + 1, removeAt(index)) }
                index++
            } else if (travelled < moved - SWAP_THRESHOLD && index > 0) {
                liveOrder = liveOrder.toMutableList().apply { add(index - 1, removeAt(index)) }
                index--
            } else {
                break
            }
        }

        val top = startIndex * pitch + totalDrag - scrollState.value
        val speed = edgeScrollSpeed(
            top = top,
            bottom = top + pitch,
            viewportStart = 0,
            viewportEnd = viewportHeightPx.toInt(),
            zone = edgeZonePx,
            speed = edgeSpeedPx,
        )
        val blocked = when {
            speed < 0f -> index <= 0 || !scrollState.canScrollBackward
            speed > 0f -> index >= liveOrder.lastIndex || !scrollState.canScrollForward
            else -> true
        }
        autoScroll.setSpeed(if (blocked) 0f else speed)
    }

    LaunchedEffect(autoScroll.dir) {
        if (autoScroll.dir == 0) return@LaunchedEffect
        scrollState.scroll {
            var previous = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val seconds = ((now - previous) / 1_000_000_000f).coerceAtMost(1f / 30f)
                previous = now
                val scrolled = scrollBy(autoScroll.speed * seconds)
                if (scrolled == 0f) break
                advanceDrag(scrolled)
            }
        }
    }

    Column(
        modifier = Modifier
            .heightIn(max = PROVIDERS_MAX_HEIGHT)
            .onSizeChanged { viewportHeightPx = it.height.toFloat() }
            .verticalScroll(scrollState),
    ) {
        liveOrder.forEachIndexed { idx, provider ->
            key(provider) {
                val isSpotifyLocked = provider == CanvasProvider.SPOTIFY && !hasSpotifySession
                val checked = !isSpotifyLocked && (provider in selected)
                val toggleable = !isSpotifyLocked && (!checked || selected.size > 1)
                val dragging = provider == draggedProvider
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .onSizeChanged { pitchPx = it.height.toFloat() }
                        .graphicsLayer {
                            translationY = if (dragging) {
                                totalDrag - (liveOrder.indexOf(provider) - startIndex) * lockedPitchPx
                            } else {
                                0f
                            }
                        },
                ) {
                    if (idx > 0) {
                        HorizontalDivider(color = palette.border, thickness = 1.dp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                enabled = toggleable,
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = { onToggle(provider) },
                            )
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = stringResource(R.string.drag_to_reorder),
                            tint = palette.textSecondary.copy(alpha = 0.65f),
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(20.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggedProvider = provider
                                            totalDrag = 0f
                                            startIndex = liveOrder.indexOf(provider)
                                            lockedPitchPx = pitchPx
                                            autoScroll.setSpeed(0f)
                                        },
                                        onDrag = { change, delta ->
                                            change.consume()
                                            advanceDrag(delta.y)
                                        },
                                        onDragEnd = {
                                            draggedProvider = null
                                            totalDrag = 0f
                                            autoScroll.setSpeed(0f)
                                            onReorder(liveOrder)
                                        },
                                        onDragCancel = {
                                            draggedProvider = null
                                            totalDrag = 0f
                                            autoScroll.setSpeed(0f)
                                            liveOrder = order
                                        },
                                    )
                                },
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(provider.labelRes()),
                                color = palette.textPrimary.copy(
                                    alpha = when {
                                        isSpotifyLocked -> 0.45f
                                        !toggleable -> 0.5f
                                        else -> 1f
                                    },
                                ),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(
                                    if (isSpotifyLocked) R.string.canvas_provider_spotify_sign_in_required
                                    else provider.detailRes(),
                                ),
                                color = palette.textSecondary.copy(alpha = if (isSpotifyLocked) 0.45f else 1f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        IosSwitch(
                            checked = checked,
                            onCheckedChange = { if (toggleable) onToggle(provider) },
                            enabled = toggleable,
                        )
                    }
                }
            }
        }
    }
}

@StringRes
fun CanvasProvider.labelRes(): Int = when (this) {
    CanvasProvider.APPLE -> R.string.canvas_provider_apple
    CanvasProvider.TIDAL -> R.string.canvas_provider_tidal
    CanvasProvider.COMMUNITY -> R.string.canvas_provider_community
    CanvasProvider.SPOTIFY -> R.string.canvas_provider_spotify
}

@StringRes
private fun CanvasProvider.detailRes(): Int = when (this) {
    CanvasProvider.APPLE -> R.string.canvas_provider_apple_detail
    CanvasProvider.TIDAL -> R.string.canvas_provider_tidal_detail
    CanvasProvider.COMMUNITY -> R.string.canvas_provider_community_detail
    CanvasProvider.SPOTIFY -> R.string.canvas_provider_spotify_detail
}

private const val SWAP_THRESHOLD = 0.6f
private val PROVIDERS_MAX_HEIGHT = 340.dp
private val PROVIDER_EDGE_SCROLL_ZONE = 28.dp
private val PROVIDER_EDGE_SCROLL_SPEED = 220.dp

private class CanvasDragAutoScroll {
    var dir by mutableIntStateOf(0)
        private set
    var speed: Float = 0f
        private set

    fun setSpeed(value: Float) {
        speed = value
        val next = when {
            value > 0f -> 1
            value < 0f -> -1
            else -> 0
        }
        if (dir != next) dir = next
    }
}
