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
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickMood
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * Standalone Editorial Minimal Home screen built from scratch (no shared UI from `HomeScreen.kt`).
 *
 * Connected to SoundChord's live Home ViewModel state, recommendations, and playback callbacks.
 * Starts as a pure `#FFFFFF` / `#000000` AMOLED editorial canvas with integrated Shazam recognition,
 * History, Settings, and Profile actions ready to design section-by-section.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EditorialHomeScreen(
    homeState: UiState<List<HomeShelf>>,
    topPicks: List<TopPick>?,
    topPicksLoading: Boolean,
    editorialShelves: List<HomeShelf>,
    daypartShelves: List<HomeShelf>,
    stationsForYou: List<TopPick>,
    playlistsForYou: List<TopPick>,
    currentSong: Song?,
    isPlaying: Boolean,
    signedIn: Boolean,
    account: Account?,
    refreshing: Boolean,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onItemClick: (ShelfItem, String) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onTopPickClick: (TopPick, String) -> Unit,
    onMoodClick: (TopPickMood, String) -> Unit,
    onOpenRecognition: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(visualConfig.editorialBackground),
    ) {
        EditorialScreenHeader(
            title = stringResource(R.string.home),
            account = account,
            onOpenProfile = onOpenProfile,
            onOpenSettings = onOpenSettings,
            leadingActions = {
                EditorialRecognitionButton(onClick = onOpenRecognition)
                EditorialHeaderIconButton(
                    icon = Icons.Outlined.History,
                    contentDescription = stringResource(R.string.history),
                    onClick = onOpenHistory,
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
            item(key = "editorial_home_canvas_placeholder") {
                EditorialCleanCanvasPlaceholder(
                    subtitle = stringResource(R.string.editorial_canvas_ready_home),
                )
            }
        }
    }
}
