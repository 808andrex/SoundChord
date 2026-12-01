package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.replay_art_ticker_1
import com.music.bitchord.sharedui.resources.replay_art_ticker_2
import com.music.bitchord.sharedui.resources.replay_art_ticker_3
import com.music.bitchord.sharedui.resources.replay_art_ticker_4
import com.music.bitchord.sharedui.resources.replay_art_your_replay
import com.music.bitchord.ui.player.PlayerSettings
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Stable local playlist browseId prefix for annual Replay playlists (e.g. `local:playlist:replay_year_2026`). */
const val REPLAY_LOCAL_PLAYLIST_PREFIX = "local:playlist:replay_year_"
private const val REPLAY_LEGACY_PLAYLIST_PREFIX = "local:playlist:replay_"

/** Returns the 4-digit year if [browseId] refers to an annual SoundChord Replay playlist, or `null`. */
fun replayYearFromPlaylistId(browseId: String?): Int? {
    if (browseId == null) return null
    val suffix = when {
        browseId.startsWith(REPLAY_LOCAL_PLAYLIST_PREFIX) -> browseId.removePrefix(REPLAY_LOCAL_PLAYLIST_PREFIX)
        browseId.startsWith(REPLAY_LEGACY_PLAYLIST_PREFIX) -> browseId.removePrefix(REPLAY_LEGACY_PLAYLIST_PREFIX)
        else -> return null
    }
    return suffix.toIntOrNull()?.takeIf { it in 2020..2100 }
}

/** Whether [browseId] identifies an annual SoundChord Replay playlist. */
fun isReplayAnnualPlaylistId(browseId: String?): Boolean = replayYearFromPlaylistId(browseId) != null

private const val REPLAY_TICKER_INTERVAL_MS = 2600L

/**
 * Code-animated Apple Music–style full-bleed cover artwork for the annual Replay playlist.
 *
 * Designed to be rendered ONLY when full-bleed / full-screen artwork is active on the
 * `Replay ’26` playlist detail screen or in `NowPlayingScreen` while playing from it.
 * Thumbnails, library rows, queues, and framed-sleeve mode continue using static `R.drawable.cover_replay_26`.
 */
@Composable
fun Replay26AnimatedArtwork(
    year: Int,
    modifier: Modifier = Modifier,
    speedMultiplier: Float = 2.0f,
    paused: Boolean = false,
    contentTopPadding: Dp = 0.dp,
    contentBottomPadding: Dp = 0.dp,
    titleFontSize: TextUnit = 30.sp,
    yearFontSize: TextUnit = 132.sp,
    tickerFontSize: TextUnit = 22.sp,
) {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val effectiveSpeed = if (paused || reduceAnimation) 0f else speedMultiplier

    val shortYear = remember(year) { (year % 100).toString().padStart(2, '0') }
    val yearLabel = remember(year) { year.toString() }

    val line1 = stringResource(Res.string.replay_art_your_replay)
    val tickerPhrases = listOf(
        stringResource(Res.string.replay_art_ticker_1),
        stringResource(Res.string.replay_art_ticker_2),
        stringResource(Res.string.replay_art_ticker_3),
        stringResource(Res.string.replay_art_ticker_4, yearLabel),
    )

    var tickerIndex by remember(year) { mutableIntStateOf(0) }
    LaunchedEffect(paused, reduceAnimation, year) {
        if (paused || reduceAnimation) return@LaunchedEffect
        while (true) {
            delay(REPLAY_TICKER_INTERVAL_MS)
            tickerIndex = (tickerIndex + 1) % tickerPhrases.size
        }
    }

    Box(
        modifier = modifier.background(Color(0xFFFF6B00)),
    ) {
        // Accelerated organic fluid shader background in the warm amber/gold/orange Replay palette.
        OrganicFluidBackground(
            modifier = Modifier.fillMaxSize(),
            colors = ReplayYearFluidPalette,
            animationSpeed = effectiveSpeed,
        )

        // Subtle warm depth scrim so white display typography stays crisp over the brightest gold peaks.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.16f),
                        0.32f to Color.Black.copy(alpha = 0.06f),
                        0.68f to Color.Black.copy(alpha = 0.12f),
                        1.00f to Color.Black.copy(alpha = 0.34f),
                    ),
                ),
        )

        // Centered bold Apple Music Replay typography stack with vertical sliding ticker.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = contentTopPadding,
                    bottom = contentBottomPadding,
                ),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = line1,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = titleFontSize,
                    lineHeight = titleFontSize * 1.12f,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                ),
                color = Color.White.copy(alpha = 0.96f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = shortYear,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = yearFontSize,
                    lineHeight = yearFontSize * 0.94f,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-5.0).sp,
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )

            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds(),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = tickerPhrases[tickerIndex % tickerPhrases.size],
                    transitionSpec = {
                        (
                            slideInVertically(
                                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                                initialOffsetY = { it },
                            ) + fadeIn(animationSpec = tween(durationMillis = 360))
                        ).togetherWith(
                            slideOutVertically(
                                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                                targetOffsetY = { -it },
                            ) + fadeOut(animationSpec = tween(durationMillis = 280)),
                        )
                    },
                    label = "replay26ArtworkTicker",
                ) { phrase ->
                    Text(
                        text = phrase,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = tickerFontSize,
                            lineHeight = tickerFontSize * 1.24f,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.3).sp,
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
