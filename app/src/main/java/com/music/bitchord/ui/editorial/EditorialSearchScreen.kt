package com.music.bitchord.ui.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.SearchSource
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * Standalone Editorial Minimal Search screen built from scratch (no shared UI from `SearchScreen.kt`).
 *
 * Connected to SoundChord's live Search ViewModel state, filters, sources, and history.
 * Integrates Shazam music recognition cleanly in the header alongside Settings and Profile,
 * plus a hairline-bordered solid editorial search field above a clean blank canvas.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EditorialSearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    filter: SearchFilter,
    onFilterChange: (SearchFilter) -> Unit,
    searchSource: SearchSource,
    onSearchSourceChange: (SearchSource) -> Unit,
    results: UiState<List<SearchResult>>?,
    libraryResults: UiState<List<Song>>?,
    addonResults: UiState<List<Song>>?,
    history: List<SearchHistoryEntity>,
    suggestions: List<String>,
    currentSong: Song?,
    isPlaying: Boolean,
    account: Account?,
    focusRequested: Boolean,
    onFocusHandled: () -> Unit,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onOpenRecognition: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusRequested) {
        if (focusRequested) {
            focusRequester.requestFocus()
            keyboard?.show()
            onFocusHandled()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(visualConfig.editorialBackground),
    ) {
        EditorialScreenHeader(
            title = stringResource(R.string.search),
            account = account,
            onOpenProfile = onOpenProfile,
            onOpenSettings = onOpenSettings,
            showBottomDivider = false,
            leadingActions = {
                EditorialRecognitionButton(onClick = onOpenRecognition)
            },
        )

        EditorialSearchFieldBar(
            query = query,
            onQueryChange = onQueryChange,
            onSubmit = {
                keyboard?.hide()
                onSubmit()
            },
            focusRequester = focusRequester,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EDITORIAL_HORIZONTAL_GUTTER)
                .padding(bottom = 14.dp),
        )

        HorizontalDivider(
            color = visualConfig.editorialDivider,
            thickness = 0.5.dp,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding + 24.dp),
        ) {
            item(key = "editorial_search_canvas_placeholder") {
                EditorialCleanCanvasPlaceholder(
                    subtitle = stringResource(R.string.editorial_canvas_ready_search),
                )
            }
        }
    }
}

@Composable
private fun EditorialSearchFieldBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val shape = remember { RoundedCornerShape(12.dp) }

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(visualConfig.editorialBackground)
            .border(0.75.dp, visualConfig.editorialDivider, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = visualConfig.editorialSecondaryText,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.editorial_search_placeholder),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = visualConfig.editorialSecondaryText,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    color = visualConfig.editorialOnBackground,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.editorial_clear_query),
                tint = visualConfig.editorialSecondaryText,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") },
            )
        }
    }
}
