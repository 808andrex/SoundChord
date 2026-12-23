package com.music.bitchord.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.LyricsProviderState
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import dev.chrisbanes.haze.HazeState
import org.jetbrains.compose.resources.stringResource

/**
 * Manual provider chooser for the lyrics half-player in Liquid Glass.
 *
 * Queries all offered providers in parallel when opened, sorts available
 * providers to the top (in-use -> available -> checking -> unavailable), and
 * offers the dashed "Add lyrics" file picker at the top.
 */
@Composable
internal fun LyricsProviderSheet(
    hazeState: HazeState,
    currentSource: LyricsSource?,
    states: Map<LyricsSource, LyricsProviderState>,
    onSelect: (LyricsSource) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val savedOrder by PlayerSettings.lyricsSourceOrder.collectAsStateWithLifecycle()
    val ordered = remember(savedOrder) { LyricsSource.ordered(savedOrder) }
    val sources = remember(ordered, states, currentSource) {
        val rank = { source: LyricsSource ->
            when {
                source == currentSource -> 0
                states[source] == LyricsProviderState.FOUND -> 1
                states[source] == LyricsProviderState.NOT_FOUND -> 3
                else -> 2
            }
        }
        ordered.sortedBy(rank)
    }
    var requestedSource by remember { mutableStateOf<LyricsSource?>(null) }
    val pickLyricsFile = PlayerPlatform.host.rememberLyricsFilePicker(onApplied = onDismiss)
    val haptics = rememberHaptics()

    LaunchedEffect(Unit) {
        PlayerPlatform.host.checkAllLyricsProviders()
    }
    LaunchedEffect(currentSource, requestedSource) {
        if (requestedSource != null && currentSource == requestedSource) onDismiss()
    }

    PlayerDrawer(
        hazeState = hazeState,
        title = stringResource(Res.string.choose_lyrics_provider),
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.35f),
                            cornerRadius = CornerRadius(18.dp.toPx()),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 10.dp.toPx())),
                            ),
                        )
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = pickLyricsFile != null) {
                        haptics.play(Haptic.Select)
                        pickLyricsFile?.invoke()
                    }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("+", color = Color.White, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Normal)
                Text(stringResource(Res.string.add_lyrics_title), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(Res.string.add_lyrics_hint), color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
            }

            sources.forEach { source ->
                LyricsProviderRow(
                    source = source,
                    state = states[source] ?: LyricsProviderState.NOT_FETCHED,
                    current = source == currentSource,
                    onClick = {
                        val wasFound = states[source] == LyricsProviderState.FOUND
                        requestedSource = source
                        onSelect(source)
                        if (wasFound) onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun LyricsProviderRow(
    source: LyricsSource,
    state: LyricsProviderState,
    current: Boolean,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    val enabled = !current && state != LyricsProviderState.NOT_FOUND
    val status = when {
        current -> stringResource(Res.string.lyrics_provider_current)
        state == LyricsProviderState.FOUND && source == LyricsSource.YOUTUBE_MUSIC -> stringResource(Res.string.lyrics_sync_plain)
        state == LyricsProviderState.FOUND && source.wordSynced -> stringResource(Res.string.lyrics_sync_word)
        state == LyricsProviderState.FOUND -> stringResource(Res.string.lyrics_sync_line)
        state == LyricsProviderState.NOT_FOUND -> stringResource(Res.string.lyrics_provider_not_found)
        else -> stringResource(Res.string.lyrics_provider_fetching)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ROW_SHAPE)
            .background(Color.White.copy(alpha = if (current) 0.12f else 0.06f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
            ) {
                haptics.play(Haptic.Select)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    when (state) {
                        LyricsProviderState.FOUND -> Color(0xFF34C759)
                        LyricsProviderState.NOT_FOUND -> Color(0xFFFF453A)
                        else -> Color(0xFF77777D)
                    },
                ),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = source.label,
            color = Color.White.copy(alpha = if (state == LyricsProviderState.NOT_FOUND) 0.5f else 1f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = status,
            color = if (current) Color.White else Color.White.copy(alpha = 0.6f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
