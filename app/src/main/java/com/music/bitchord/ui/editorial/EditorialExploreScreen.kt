package com.music.bitchord.ui.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * Standalone Editorial Minimal Explore screen built from scratch (no shared UI from `ExploreScreen.kt`).
 *
 * Connected to SoundChord's live Explore ViewModel state, charts, and mood/genre navigation.
 * Starts as a pure `#FFFFFF` / `#000000` AMOLED editorial canvas ready to design section-by-section.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EditorialExploreScreen(
    moodState: UiState<List<MoodGenreSection>>,
    shelves: List<HomeShelf>,
    account: Account?,
    refreshing: Boolean,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onCategoryClick: (MoodGenre) -> Unit,
    onShelfItemClick: (HomeShelf, ShelfItem) -> Unit,
    onShelfMore: (HomeShelf) -> Unit,
    onOpenMoodsGenres: () -> Unit,
    onOpenCharts: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onSongMenu: (Song) -> Unit,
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
            title = stringResource(R.string.explore),
            account = account,
            onOpenProfile = onOpenProfile,
            onOpenSettings = onOpenSettings,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding + 24.dp),
        ) {
            item(key = "editorial_explore_canvas_placeholder") {
                EditorialCleanCanvasPlaceholder(
                    subtitle = stringResource(R.string.editorial_canvas_ready_explore),
                )
            }
        }
    }
}
