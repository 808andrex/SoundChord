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
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.download.SavedCollection
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * Standalone Editorial Minimal Library screen built from scratch (no shared UI from
 * `LibraryScreen.kt` or `AppleMusicLibraryScreen.kt`).
 *
 * Connected to SoundChord's live Library ViewModel state, downloads, and collection actions.
 * Starts as a pure `#FFFFFF` / `#000000` AMOLED editorial canvas ready to design section-by-section.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EditorialLibraryScreen(
    signedIn: Boolean,
    libraryState: UiState<LibraryPage>,
    downloadedReleases: List<SavedCollection>,
    account: Account?,
    refreshing: Boolean,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onShowAll: (HomeShelf) -> Unit,
    onNewPlaylist: () -> Unit,
    onSignIn: () -> Unit,
    onOpenDownloads: () -> Unit,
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
            title = stringResource(R.string.library),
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
            item(key = "editorial_library_canvas_placeholder") {
                EditorialCleanCanvasPlaceholder(
                    subtitle = stringResource(R.string.editorial_canvas_ready_library),
                )
            }
        }
    }
}
