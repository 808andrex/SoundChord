package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.melodic.MelodicSheetPillButton
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import com.music.bitchord.ui.player.edgeScrollSpeed
import dev.chrisbanes.haze.HazeState

/**
 * Reorderable, toggleable list of lyric providers presented as a Mochy-Music
 * style [ModalBottomSheet] consistent across Liquid Glass and Melodic Dark.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSourcesDialog(
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected by AppSettings.lyricsSources.collectAsStateWithLifecycle()
    val savedOrder by AppSettings.lyricsSourceOrder.collectAsStateWithLifecycle()
    val prioritizeSyllableSync by AppSettings.prioritizeSyllableSync.collectAsStateWithLifecycle()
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
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.lyrics_sources),
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.lyrics_sources_order),
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            Spacer(Modifier.height(14.dp))

            LyricsPriorityModeSelector(
                bestLyricsWin = prioritizeSyllableSync,
                onSelect = AppSettings::setPrioritizeSyllableSync,
            )

            Spacer(Modifier.height(12.dp))

            ReorderableSourceList(
                order = savedOrder,
                selected = selected,
                reorderEnabled = !prioritizeSyllableSync,
                onReorder = AppSettings::setLyricsSourceOrder,
                onToggle = { source ->
                    val checked = source in selected
                    if (checked && selected.size <= 1) return@ReorderableSourceList
                    AppSettings.setLyricsSources(
                        if (checked) selected - source else selected + source,
                    )
                },
            )

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!prioritizeSyllableSync) {
                    MelodicSheetPillButton(
                        label = stringResource(R.string.reset_to_default),
                        palette = palette,
                        onClick = AppSettings::resetLyricsSourceSettings,
                        modifier = Modifier.weight(1f),
                    )
                }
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
private fun LyricsPriorityModeSelector(
    bestLyricsWin: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val haptic = LocalHapticFeedback.current
    val options = listOf(
        true to stringResource(R.string.lyrics_providers_best),
        false to stringResource(R.string.lyrics_providers_order),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .background(palette.rowBg)
            .border(0.75.dp, palette.border, CircleShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (isBest, label) ->
            val active = isBest == bestLyricsWin
            val bg by animateColorAsState(
                targetValue = if (active) palette.pillSelectedBg else Color.Transparent,
                animationSpec = tween(180),
                label = "lyricsModeBg",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(bg)
                    .clickable {
                        if (isBest != bestLyricsWin) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(isBest)
                        }
                    }
                    .padding(horizontal = 8.dp),
            ) {
                Text(
                    text = label,
                    color = palette.textPrimary.copy(alpha = if (active) 1f else 0.65f),
                    fontSize = 12.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ReorderableSourceList(
    order: List<LyricsSource>,
    selected: Set<LyricsSource>,
    reorderEnabled: Boolean,
    onReorder: (List<LyricsSource>) -> Unit,
    onToggle: (LyricsSource) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val haptic = LocalHapticFeedback.current
    var liveOrder by remember(order) { mutableStateOf(order) }
    var draggedSource by remember { mutableStateOf<LyricsSource?>(null) }
    var totalDrag by remember { mutableFloatStateOf(0f) }
    var startIndex by remember { mutableIntStateOf(0) }
    var pitchPx by remember { mutableFloatStateOf(0f) }
    var lockedPitchPx by remember { mutableFloatStateOf(0f) }

    val scrollState = rememberScrollState()
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    val autoScroll = remember { SourceDragAutoScroll() }
    val density = LocalDensity.current
    val edgeZonePx = with(density) { SOURCE_EDGE_SCROLL_ZONE.toPx() }
    val edgeSpeedPx = with(density) { SOURCE_EDGE_SCROLL_SPEED.toPx() }

    fun advanceDrag(delta: Float) {
        val source = draggedSource ?: return
        val pitch = lockedPitchPx
        if (pitch <= 0f) return
        var index = liveOrder.indexOf(source)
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
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else if (travelled < moved - SWAP_THRESHOLD && index > 0) {
                liveOrder = liveOrder.toMutableList().apply { add(index - 1, removeAt(index)) }
                index--
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
            .heightIn(max = SOURCES_MAX_HEIGHT)
            .onSizeChanged { viewportHeightPx = it.height.toFloat() }
            .verticalScroll(scrollState),
    ) {
        liveOrder.forEachIndexed { idx, source ->
            key(source) {
                val checked = source in selected
                val toggleable = !checked || selected.size > 1
                val dragging = source == draggedSource
                val dim = !checked
                val cardShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .onSizeChanged { pitchPx = it.height.toFloat() }
                        .graphicsLayer {
                            translationY = if (dragging) {
                                totalDrag - (liveOrder.indexOf(source) - startIndex) * lockedPitchPx
                            } else {
                                0f
                            }
                            if (dragging) {
                                scaleX = 1.02f
                                scaleY = 1.02f
                            }
                        }
                        .padding(bottom = if (idx < liveOrder.lastIndex) 8.dp else 0.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(palette.rowBg)
                            .border(0.75.dp, palette.border, cardShape)
                            .clickable(
                                enabled = toggleable,
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = { onToggle(source) },
                            )
                            .padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PriorityBadge(position = idx + 1, dim = dim)
                        Spacer(Modifier.width(10.dp))
                        ProviderInitialBadge(source = source, dim = dim)
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (dim) 0.55f else 1f),
                        ) {
                            Text(
                                text = source.label,
                                color = palette.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (dim) {
                                Text(
                                    text = stringResource(R.string.lyrics_provider_paused),
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                            } else {
                                Text(
                                    text = source.detail,
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            SyncCapabilityBar(
                                fill = if (dim) 0.2f else if (source.wordSynced) 1f else 0.55f,
                                active = !dim,
                                trackColor = palette.border,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        IosSwitch(
                            checked = checked,
                            onCheckedChange = { if (toggleable) onToggle(source) },
                            enabled = toggleable,
                        )
                        if (reorderEnabled) {
                            Canvas(
                                modifier = Modifier
                                    .size(38.dp)
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggedSource = source
                                                totalDrag = 0f
                                                startIndex = liveOrder.indexOf(source)
                                                lockedPitchPx = pitchPx
                                                autoScroll.setSpeed(0f)
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDrag = { change, delta ->
                                                change.consume()
                                                advanceDrag(delta.y)
                                            },
                                            onDragEnd = {
                                                draggedSource = null
                                                totalDrag = 0f
                                                autoScroll.setSpeed(0f)
                                                onReorder(liveOrder)
                                            },
                                            onDragCancel = {
                                                draggedSource = null
                                                totalDrag = 0f
                                                autoScroll.setSpeed(0f)
                                                liveOrder = order
                                            },
                                        )
                                    },
                            ) {
                                val w = 18.dp.toPx()
                                val x0 = (size.width - w) / 2
                                val c = palette.textPrimary.copy(alpha = 0.78f)
                                drawLine(c, Offset(x0, size.height / 2 - 3.5.dp.toPx()), Offset(x0 + w, size.height / 2 - 3.5.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                                drawLine(c, Offset(x0, size.height / 2 + 3.5.dp.toPx()), Offset(x0 + w, size.height / 2 + 3.5.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                            }
                        } else {
                            Spacer(Modifier.width(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityBadge(position: Int, dim: Boolean) {
    val palette = rememberMelodicSettingsPalette()
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (dim) palette.textSecondary.copy(alpha = 0.35f) else palette.textPrimary),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = position,
            transitionSpec = {
                val up = targetState < initialState
                (slideInVertically(tween(220)) { if (up) it else -it } + fadeIn(tween(220))) togetherWith
                    (slideOutVertically(tween(220)) { if (up) -it else it } + fadeOut(tween(160)))
            },
            label = "lyricsPriorityBadge",
        ) { n ->
            Text(
                text = "$n",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = palette.background,
            )
        }
    }
}

@Composable
private fun ProviderInitialBadge(source: LyricsSource, dim: Boolean) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .alpha(if (dim) 0.45f else 1f)
            .clip(RoundedCornerShape(10.dp))
            .background(source.badgeColor()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = source.label.trim().take(1).uppercase(),
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = Color.Black.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun SyncCapabilityBar(fill: Float, active: Boolean, trackColor: Color) {
    val fillColor = if (active) Color(0xFF7ADFA0) else Color(0xFF6A6A70)
    Box(
        modifier = Modifier
            .padding(top = 5.dp)
            .width(72.dp)
            .height(3.dp)
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(trackColor, cornerRadius = r)
                drawRoundRect(
                    color = fillColor,
                    size = Size(size.width * fill.coerceIn(0f, 1f), size.height),
                    cornerRadius = r,
                )
            },
    )
}

private fun LyricsSource.badgeColor(): Color = when (this) {
    LyricsSource.LRC_RED -> Color(0xFFFF8A80)
    LyricsSource.BINI_LYRICS -> Color(0xFFFFB74D)
    LyricsSource.BETTER_LYRICS -> Color(0xFF80D8FF)
    LyricsSource.BETTER_LYRICS_PORTATO -> Color(0xFFB388FF)
    LyricsSource.LYRICS_PLUS -> Color(0xFF80CBC4)
    LyricsSource.YOULY_PLUS -> Color(0xFF64FFDA)
    LyricsSource.APPLE_MUSIC -> Color(0xFFFA586A)
    LyricsSource.UNISON -> Color(0xFFCE93D8)
    LyricsSource.YOUTUBE_TRANSCRIPT -> Color(0xFFFFAB91)
    LyricsSource.YOUTUBE_MUSIC -> Color(0xFFFF8A65)
    LyricsSource.KUGOU -> Color(0xFF81D4FA)
    LyricsSource.LRCLIB -> Color(0xFFA5D6A7)
    LyricsSource.GENIUS -> Color(0xFFFFF59D)
    LyricsSource.SIMP_MUSIC, LyricsSource.MEGALOBIZ -> Color(0xFFB0BEC5)
}

private const val SWAP_THRESHOLD = 0.6f
private val SOURCES_MAX_HEIGHT = 360.dp
private val SOURCE_EDGE_SCROLL_ZONE = 28.dp
private val SOURCE_EDGE_SCROLL_SPEED = 220.dp

private class SourceDragAutoScroll {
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
