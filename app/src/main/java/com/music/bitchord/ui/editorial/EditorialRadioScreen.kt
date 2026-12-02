package com.music.bitchord.ui.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.soundchord.features.R as FeaturesR
import com.soundchord.features.radio.data.RadioStation

/**
 * Standalone Editorial Minimal Radio screen built from scratch (no shared UI from `RadioScreen.kt`).
 *
 * Connected to SoundChord's live radio stations, favorites, history, and playback callbacks.
 * Starts as a pure `#FFFFFF` / `#000000` AMOLED editorial canvas ready to design section-by-section.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EditorialRadioScreen(
    radioFavorites: List<RadioStation>,
    radioHistory: List<RadioStation>,
    currentSong: Song?,
    isPlaying: Boolean,
    account: Account?,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onPlayStation: (Song) -> Unit,
    onPlayMix: (browseId: String, title: String, thumbnailUrl: String?) -> Unit,
    onStartStation: (Song) -> Unit,
    onOpenRadioHistory: () -> Unit,
    onOpenRadioFavorites: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(visualConfig.editorialBackground),
    ) {
        EditorialScreenHeader(
            title = stringResource(FeaturesR.string.radio_name),
            account = account,
            onOpenProfile = onOpenProfile,
            onOpenSettings = onOpenSettings,
            leadingActions = {
                EditorialHeaderIconButton(
                    icon = Icons.Outlined.History,
                    contentDescription = stringResource(FeaturesR.string.radio_history_title),
                    onClick = onOpenRadioHistory,
                )
            },
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding + 24.dp),
        ) {
            item(key = "editorial_radio_canvas_placeholder") {
                EditorialCleanCanvasPlaceholder(
                    subtitle = stringResource(R.string.editorial_canvas_ready_radio),
                )
            }
        }
    }
}
