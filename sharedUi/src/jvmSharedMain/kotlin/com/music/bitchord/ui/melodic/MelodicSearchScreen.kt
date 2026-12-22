package com.music.bitchord.ui.melodic

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor as VectorSolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.toBitmap
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.components.SwipeToQueueBox
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.clear
import com.music.bitchord.sharedui.resources.albums
import com.music.bitchord.sharedui.resources.artists
import com.music.bitchord.sharedui.resources.more
import com.music.bitchord.sharedui.resources.playlist_action
import com.music.bitchord.sharedui.resources.recent_search_remove
import com.music.bitchord.sharedui.resources.recent_searches
import com.music.bitchord.sharedui.resources.retry
import com.music.bitchord.sharedui.resources.search_top_results
import com.music.bitchord.sharedui.resources.search_exact_matches
import com.music.bitchord.sharedui.resources.artist_label
import com.music.bitchord.sharedui.resources.item_kind_song
import com.music.bitchord.sharedui.resources.album_label
import com.music.bitchord.sharedui.resources.playlists
import com.music.bitchord.sharedui.resources.filter_videos
import com.music.bitchord.sharedui.resources.search_by_artist
import com.music.bitchord.sharedui.resources.search
import com.music.bitchord.sharedui.resources.search_empty
import org.jetbrains.compose.resources.stringResource

private val MelodicSearchBackground = Color.Black
private val MelodicSearchSurface = Color(0xFF1E1E22)
private val MelodicSearchSecondary = Color(0xFF9E9EA4)
private val MelodicHeroBase = Color(0xFF1A1A1D)

@Composable
fun MelodicSearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    scrollResetTrigger: Int,
    filter: SearchFilter,
    onFilterChange: (SearchFilter) -> Unit,
    results: UiState<List<SearchResult>>?,
    loadingMore: Boolean,
    onLoadMore: () -> Unit,
    history: List<SearchHistoryEntity>,
    suggestions: List<String>,
    typeaheadResults: List<SearchResult>,
    onSubmit: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onBrowseClick: (BrowseItem) -> Unit,
    onHeroBrowsePlay: (BrowseItem) -> Unit,
    onBrowseLongPress: ((BrowseItem) -> Unit)?,
    onHistoryClick: (SearchHistoryEntity) -> Unit,
    onHistoryRemove: (String) -> Unit,
    moodState: UiState<List<MoodGenreSection>>,
    onOpenMoodGenre: (MoodGenre) -> Unit,
    onRetryMoodGenres: () -> Unit,
    onPrioritizeMoodGenres: (List<MoodGenre>) -> Unit = {},
    avatarUrl: String?,
    onOpenProfile: () -> Unit,
    title: String,
    placeholder: String,
    backLabel: String,
    filterLabels: Map<SearchFilter, String>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    browseListState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    downloadStatuses: Map<String, MelodicDownloadStatus> = emptyMap(),
) {
    var active by rememberSaveable { mutableStateOf(query.isNotBlank()) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    fun closeSearch() {
        active = false
        onQueryChange("")
        focusManager.clearFocus()
        keyboard?.hide()
    }

    fun submitSearch() {
        if (query.isBlank()) return
        active = true
        onSubmit()
        focusManager.clearFocus()
        keyboard?.hide()
    }

    BackHandler(enabled = active) { closeSearch() }

    LaunchedEffect(query) {
        if (query.isNotBlank()) active = true
    }
    LaunchedEffect(filter) {
        if (filter == SearchFilter.APPLE_MUSIC) onFilterChange(SearchFilter.ALL)
    }
    LaunchedEffect(scrollResetTrigger) {
        if (scrollResetTrigger > 0) listState.scrollToItem(0)
    }
    LaunchedEffect(listState, active, query, suggestions, results, loadingMore) {
        if (!active || query.isBlank() || suggestions.isNotEmpty() || results !is UiState.Success) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) to layout.totalItemsCount
        }.collect { (lastVisible, total) ->
            if (!loadingMore && total > 0 && lastVisible >= total - 4) onLoadMore()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MelodicSearchBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        MelodicSearchHeader(
            title = title,
            placeholder = placeholder,
            query = query,
            active = active,
            avatarUrl = avatarUrl,
            onOpenProfile = onOpenProfile,
            onQueryChange = onQueryChange,
            onActivate = {
                active = true
                focusRequester.requestFocus()
                keyboard?.show()
            },
            onBack = ::closeSearch,
            onSubmit = ::submitSearch,
            backLabel = backLabel,
            focusRequester = focusRequester,
        )

        AnimatedContent(
            targetState = active || query.isNotBlank(),
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 16 }) togetherWith
                    fadeOut(tween(180))
            },
            label = "melodic-search-content",
            modifier = Modifier.weight(1f),
        ) { isSearchActive ->
            if (!isSearchActive) {
                MelodicSearchBrowseContent(
                    state = moodState,
                    listState = browseListState,
                    onCategoryClick = onOpenMoodGenre,
                    onRetry = onRetryMoodGenres,
                    onPrioritizeVisible = onPrioritizeMoodGenres,
                    bottomPadding = contentPadding.calculateBottomPadding(),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    val showFilters = query.isNotBlank() && suggestions.isEmpty() && results != null
                    if (showFilters) {
                        MelodicSearchFilterRow(
                            filter = filter,
                            labels = filterLabels,
                            onFilterChange = onFilterChange,
                        )
                    }
                    MelodicSearchActiveContent(
                        query = query,
                        filter = filter,
                        results = results,
                        history = history,
                        suggestions = suggestions,
                        typeaheadResults = typeaheadResults,
                        onSuggestionClick = onSuggestionClick,
                        onSongClick = onSongClick,
                        onSongLongPress = onSongLongPress,
                        onSongSwipe = onSongSwipe,
                        onBrowseClick = onBrowseClick,
                        onHeroBrowsePlay = onHeroBrowsePlay,
                        onBrowseLongPress = onBrowseLongPress,
                        downloadStatuses = downloadStatuses,
                        onHistoryClick = onHistoryClick,
                        onHistoryRemove = onHistoryRemove,
                        bottomPadding = contentPadding.calculateBottomPadding(),
                        loadingMore = loadingMore,
                        listState = listState,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MelodicSearchHeader(
    title: String,
    placeholder: String,
    query: String,
    active: Boolean,
    avatarUrl: String?,
    onOpenProfile: () -> Unit,
    onQueryChange: (String) -> Unit,
    onActivate: () -> Unit,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
    backLabel: String,
    focusRequester: FocusRequester,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 10.dp, bottom = 8.dp),
    ) {
        AnimatedVisibility(
            visible = !active,
            enter = fadeIn(tween(220)) + expandVertically(tween(240)),
            exit = fadeOut(tween(180)) + shrinkVertically(tween(240)),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MelodicSearchAvatar(avatarUrl, onOpenProfile, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
        }
        if (active) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MelodicSearchAvatar(avatarUrl, onOpenProfile, 36.dp)
                MelodicSearchPill(
                    placeholder = placeholder,
                    query = query,
                    active = true,
                    onQueryChange = onQueryChange,
                    onActivate = onActivate,
                    onBack = onBack,
                    onSubmit = onSubmit,
                    backLabel = backLabel,
                    focusRequester = focusRequester,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            MelodicSearchPill(
                placeholder = placeholder,
                query = query,
                active = false,
                onQueryChange = onQueryChange,
                onActivate = onActivate,
                onBack = onBack,
                onSubmit = onSubmit,
                backLabel = backLabel,
                focusRequester = focusRequester,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MelodicSearchAvatar(url: String?, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF242428))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
        }
    }
}

@Composable
private fun MelodicSearchPill(
    placeholder: String,
    query: String,
    active: Boolean,
    onQueryChange: (String) -> Unit,
    onActivate: () -> Unit,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
    backLabel: String,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MelodicSearchSurface)
            .clickable(enabled = !active, onClick = onActivate)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { if (active) onBack() else onActivate() }, modifier = Modifier.size(36.dp)) {
            AnimatedContent(
                targetState = active,
                transitionSpec = { (fadeIn(tween(160)) + scaleIn(initialScale = 0.78f, animationSpec = tween(180))) togetherWith fadeOut(tween(100)) },
                label = "melodic-search-leading-icon",
            ) { isSearchActive ->
                if (isSearchActive) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backLabel, tint = Color.White)
                } else {
                    Icon(MelodicSearchMagnifier, contentDescription = stringResource(Res.string.search), tint = Color.White.copy(alpha = 0.78f))
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    placeholder,
                    color = MelodicSearchSecondary,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (active) Modifier.focusRequester(focusRequester) else Modifier)
                    .onFocusChanged { if (it.isFocused) onActivate() },
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.clear), tint = MelodicSearchSecondary)
            }
        }
    }
}

private val MelodicSearchMagnifier: ImageVector = ImageVector.Builder(
    name = "MelodicSearchMagnifier",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        fill = null,
        stroke = VectorSolidColor(Color.White),
        strokeLineWidth = 1.5f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(17f, 17f)
        lineTo(21f, 21f)
        moveTo(19f, 11f)
        curveTo(19f, 15.4183f, 15.4183f, 19f, 11f, 19f)
        curveTo(6.58172f, 19f, 3f, 15.4183f, 3f, 11f)
        curveTo(3f, 6.58172f, 6.58172f, 3f, 11f, 3f)
        curveTo(15.4183f, 3f, 19f, 6.58172f, 19f, 11f)
        close()
    }
}.build()

@Composable
private fun MelodicSearchBrowseContent(
    state: UiState<List<MoodGenreSection>>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onCategoryClick: (MoodGenre) -> Unit,
    onRetry: () -> Unit,
    onPrioritizeVisible: (List<MoodGenre>) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    when (state) {
        UiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ThreeDotsLoadingIndicator()
        }
        is UiState.Error -> {
            val offlineMode by com.music.bitchord.data.Http.offlineModeState.collectAsStateWithLifecycle()
            val hasNetwork by com.music.bitchord.data.Http.hasNetworkState.collectAsStateWithLifecycle()
            if (offlineMode || !hasNetwork || state.message == "Offline mode is enabled") {
                com.music.bitchord.ui.components.OfflineStateView(
                    onRetry = onRetry,
                    fillScreen = true,
                    modifier = modifier,
                )
            } else {
                Column(
                    modifier = modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(state.message, color = MelodicSearchSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(Res.string.retry),
                        color = Color.White,
                        modifier = Modifier.padding(top = 12.dp).clip(CircleShape).clickable(onClick = onRetry).padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
        is UiState.Success -> if (state.data.isEmpty()) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.search_empty), color = MelodicSearchSecondary)
            }
        } else {
            LaunchedEffect(listState, state.data) {
                snapshotFlow {
                    listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                        val key = info.key as? String ?: return@mapNotNull null
                        if (!key.startsWith("melodic-search-grid-")) return@mapNotNull null
                        key.removePrefix("melodic-search-grid-").toIntOrNull()
                    }
                }.collect { visibleSectionIndices ->
                    val missing = visibleSectionIndices
                        .flatMap { idx -> state.data.getOrNull(idx)?.items.orEmpty() }
                        .filter { it.artworkUrls.isEmpty() }
                    if (missing.isNotEmpty()) onPrioritizeVisible(missing)
                }
            }
            LazyColumn(
                state = listState,
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding + 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.data.forEachIndexed { sectionIndex, section ->
                    item(key = "melodic-search-section-${sectionIndex}-${section.title}") {
                        Column {
                            Text(
                                section.title,
                                color = Color.White,
                                fontSize = MelodicScale.sectionTitleSize,
                                lineHeight = 27.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                            )
                            Box(Modifier.fillMaxWidth().height(0.7.dp).background(Color.White.copy(alpha = 0.17f)))
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    item(key = "melodic-search-grid-${sectionIndex}") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            section.items.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    row.forEach { mood ->
                                        MelodicSearchCategoryCard(
                                            mood = mood,
                                            onClick = { onCategoryClick(mood) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MelodicSearchCategoryCard(mood: MoodGenre, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint = remember(mood.stripeColor) { melodicMoodTint(mood.stripeColor) }
    val start = remember(tint) { tint.copy(alpha = 0.55f).compositeOver(MelodicSearchSurface) }
    val end = remember(tint) { tint.copy(alpha = 0.16f).compositeOver(MelodicSearchSurface) }
    Box(
        modifier = modifier
            .height(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(start, end)))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp).size(width = 84.dp, height = 76.dp),
        ) {
            val covers = mood.artworkUrls.ifEmpty { listOfNotNull(mood.thumbnailUrl) }
            if (covers.size > 1) {
                MelodicSearchLayeredCover(covers[1], size = 44.dp, rotation = -24f, x = (-2).dp, y = 2.dp)
            }
            covers.firstOrNull()?.let { cover ->
                MelodicSearchLayeredCover(cover, size = 48.dp, rotation = -6f, x = 28.dp, y = 13.dp)
            }
        }
        Text(
            text = mood.title,
            color = Color.White,
            fontSize = 15.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 14.dp, end = 70.dp),
        )
    }
}

@Composable
private fun BoxScope.MelodicSearchLayeredCover(url: String, size: androidx.compose.ui.unit.Dp, rotation: Float, x: androidx.compose.ui.unit.Dp, y: androidx.compose.ui.unit.Dp) {
    val context = LocalPlatformContext.current
    val request = remember(url, context) {
        val sizedUrl = url.artworkAt(160)
        ImageRequest.Builder(context)
            .data(sizedUrl)
            .size(160, 160)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCacheKey(sizedUrl)
            .diskCacheKey(sizedUrl)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .align(Alignment.CenterStart)
            .offset(x, y)
            .size(size)
            .graphicsLayer { rotationZ = rotation }
            .clip(RoundedCornerShape(8.dp)),
    )
}

private fun melodicMoodTint(stripeColor: Long?): Color {
    val argb = stripeColor?.toInt() ?: return Color(0xFF3A3A44)
    val red = (argb shr 16) and 0xFF
    val green = (argb shr 8) and 0xFF
    val blue = argb and 0xFF
    if (red == 0 && green == 0 && blue == 0) return Color(0xFF3A3A44)
    fun lift(channel: Int) = (channel + (170 - channel) * 0.45f).toInt().coerceIn(40, 220)
    return Color(lift(red), lift(green), lift(blue))
}

@Composable
private fun MelodicSearchFilterRow(
    filter: SearchFilter,
    labels: Map<SearchFilter, String>,
    onFilterChange: (SearchFilter) -> Unit,
) {
    val filters = listOf(
        SearchFilter.ALL,
        SearchFilter.SONGS,
        SearchFilter.ALBUMS,
        SearchFilter.ARTISTS,
        SearchFilter.PLAYLISTS,
        SearchFilter.VIDEOS,
        SearchFilter.LIBRARY,
    )
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
    ) {
        items(filters, key = { it.name }) { item ->
            val selected = filter == item
            Box(
                modifier = Modifier
                    .height(MelodicScale.secondaryPillHeight)
                    .clip(CircleShape)
                    .background(if (selected) Color(0xFFF2F2F5) else MelodicSearchSurface)
                    .clickable { onFilterChange(item) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = labels[item].orEmpty(),
                    color = if (selected) Color(0xFF121214) else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicSearchActiveContent(
    query: String,
    filter: SearchFilter,
    results: UiState<List<SearchResult>>?,
    history: List<SearchHistoryEntity>,
    suggestions: List<String>,
    typeaheadResults: List<SearchResult>,
    onSuggestionClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onBrowseClick: (BrowseItem) -> Unit,
    onHeroBrowsePlay: (BrowseItem) -> Unit,
    onBrowseLongPress: ((BrowseItem) -> Unit)?,
    downloadStatuses: Map<String, MelodicDownloadStatus>,
    onHistoryClick: (SearchHistoryEntity) -> Unit,
    onHistoryRemove: (String) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    loadingMore: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
) {
    val suggesting = query.isNotBlank() && suggestions.isNotEmpty()
    val rows = (results as? UiState.Success)?.data.orEmpty()
    val hero = remember(rows) { rows.firstOrNull() }
    val albumsLabel = stringResource(Res.string.albums)
    val artistsLabel = stringResource(Res.string.artists)
    val playlistsLabel = stringResource(Res.string.playlists)
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        verticalArrangement = if (query.isBlank()) Arrangement.spacedBy(12.dp) else Arrangement.Top,
    ) {
        if (query.isBlank()) {
            if (history.isNotEmpty()) {
                item(key = "melodic-search-history-title") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(Res.string.recent_searches), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
                itemsIndexed(history, key = { index, it -> "melodic-search-history-$index-${it.id}" }) { _, entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = { onHistoryClick(entry) }).padding(vertical = MelodicScale.trackRowVerticalPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MelodicSearchResultArtwork(entry.artworkUrl, Modifier.padding(start = 16.dp))
                        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                            Text(entry.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(entry.subtitle, color = MelodicScale.songSubtitleColor, fontSize = MelodicScale.songSubtitleSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onHistoryRemove(entry.id) }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.recent_search_remove, entry.title), tint = MelodicSearchSecondary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            } else {
                item(key = "melodic-search-no-history") {
                    Text(stringResource(Res.string.search_empty), color = MelodicSearchSecondary, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp))
                }
            }
        } else if (suggesting) {
            item(key = "melodic-search-suggestions-title") {
                Text(stringResource(Res.string.search), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
            itemsIndexed(suggestions.drop(1).take(4), key = { index, term -> "melodic-search-suggestion-$index-$term" }) { _, term ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onSuggestionClick(term) }.padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(MelodicSearchMagnifier, contentDescription = null, tint = MelodicSearchSecondary, modifier = Modifier.size(22.dp))
                    Text(term, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(start = 14.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { onSuggestionClick(term) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.NorthWest, contentDescription = null, tint = MelodicSearchSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            typeaheadResults.forEachIndexed { index, item ->
                item(key = "melodic-search-typeahead-$index-${item.hashCode()}") {
                    MelodicSearchResultRow(
                        result = item,
                        onSongClick = onSongClick,
                        onSongLongPress = onSongLongPress,
                        onSongSwipe = onSongSwipe,
                        onBrowseClick = onBrowseClick,
                        onBrowseLongPress = onBrowseLongPress,
                        downloadStatuses = downloadStatuses,
                    )
                }
            }
        } else {
            when (results) {
                null, UiState.Loading -> item(key = "melodic-search-loading") {
                    Box(Modifier.fillMaxWidth().padding(top = 42.dp), contentAlignment = Alignment.Center) {
                        ThreeDotsLoadingIndicator(dotSize = 8.dp, spacing = 6.dp)
                    }
                }
                is UiState.Error -> item(key = "melodic-search-error") {
                    val offlineMode by com.music.bitchord.data.Http.offlineModeState.collectAsStateWithLifecycle()
                    val hasNetwork by com.music.bitchord.data.Http.hasNetworkState.collectAsStateWithLifecycle()
                    if (offlineMode || !hasNetwork || results.message == "Offline mode is enabled") {
                        com.music.bitchord.ui.components.OfflineStateView()
                    } else {
                        Text(results.message, color = MelodicSearchSecondary, modifier = Modifier.fillMaxWidth().padding(20.dp))
                    }
                }
                is UiState.Success -> {
                    if (rows.isEmpty()) {
                        item(key = "melodic-search-empty") {
                            Text(stringResource(Res.string.search_empty), color = MelodicSearchSecondary, modifier = Modifier.fillMaxWidth().padding(20.dp))
                        }
                    }
                    if (rows.isNotEmpty() && filter == SearchFilter.ALL) {
                        item(key = "melodic-search-top-result-header") {
                            MelodicSearchSectionHeader(stringResource(Res.string.search_top_results), Modifier.padding(start = 16.dp, top = 14.dp, bottom = 10.dp))
                        }
                        item(key = "melodic-search-top-result-card") {
                            MelodicSearchHeroCard(
                                result = hero ?: rows.first(),
                                onSongClick = onSongClick,
                                onBrowseClick = onBrowseClick,
                                onBrowsePlay = onHeroBrowsePlay,
                            )
                        }
                        val songs = rows.filterIsInstance<SearchResult.Track>().filterNot { it.song.isVideo }
                        val videos = rows.filterIsInstance<SearchResult.Track>().filter { it.song.isVideo }
                        val browse = rows.filterIsInstance<SearchResult.Browse>().map { it.item }
                        val albums = browse.filter { it.type == BrowseType.ALBUM }
                        val artists = browse.filter { it.type == BrowseType.ARTIST }
                        val playlists = browse.filter { it.type == BrowseType.PLAYLIST }
                        if (songs.isNotEmpty()) {
                            item(key = "melodic-search-songs-header") { MelodicSearchSectionHeader(stringResource(Res.string.search_exact_matches), Modifier.padding(start = 16.dp, top = 18.dp, bottom = 6.dp)) }
                            itemsIndexed(songs, key = { index, it -> "melodic-search-song-$index-${it.song.videoId}" }) { _, result ->
                                MelodicSearchResultRow(result, onSongClick, onSongLongPress, onSongSwipe, onBrowseClick, onBrowseLongPress, downloadStatuses)
                            }
                        }
                        if (videos.isNotEmpty()) {
                            item(key = "melodic-search-videos-header") { MelodicSearchSectionHeader(stringResource(Res.string.filter_videos), Modifier.padding(start = 16.dp, top = 18.dp, bottom = 6.dp)) }
                            itemsIndexed(videos, key = { index, it -> "melodic-search-video-$index-${it.song.videoId}" }) { _, result ->
                                MelodicSearchResultRow(result, onSongClick, onSongLongPress, onSongSwipe, onBrowseClick, onBrowseLongPress, downloadStatuses)
                            }
                        }
                        MelodicSearchBrowseSection("albums", albumsLabel, albums, hero, onBrowseClick, onBrowseLongPress)
                        MelodicSearchBrowseSection("artists", artistsLabel, artists, hero, onBrowseClick, onBrowseLongPress)
                        MelodicSearchBrowseSection("playlists", playlistsLabel, playlists, hero, onBrowseClick, onBrowseLongPress)
                    } else {
                        itemsIndexed(rows, key = { index, result -> "melodic-search-result-$index-${result.hashCode()}" }) { _, result ->
                            MelodicSearchResultRow(result, onSongClick, onSongLongPress, onSongSwipe, onBrowseClick, onBrowseLongPress, downloadStatuses)
                        }
                    }
                    if (loadingMore) {
                        item(key = "melodic-search-loading-more") {
                            Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                                ThreeDotsLoadingIndicator(color = MelodicSearchSecondary, dotSize = 7.dp, spacing = 5.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicSearchSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

private fun LazyListScope.MelodicSearchBrowseSection(
    key: String,
    title: String,
    items: List<BrowseItem>,
    hero: SearchResult?,
    onBrowseClick: (BrowseItem) -> Unit,
    onBrowseLongPress: ((BrowseItem) -> Unit)?,
) {
    val rows = items.filterNot { item ->
        val featured = (hero as? SearchResult.Browse)?.item
        featured?.browseId == item.browseId
    }
    if (rows.isEmpty()) return
    item(key = "melodic-search-$key-header") {
        MelodicSearchSectionHeader(title, Modifier.padding(start = 16.dp, top = 18.dp, bottom = 6.dp))
    }
    itemsIndexed(rows, key = { index, item -> "melodic-search-$key-$index-${item.browseId ?: item.title}" }) { _, item ->
        MelodicSearchResultRow(
            SearchResult.Browse(item),
            onSongClick = {},
            onSongLongPress = {},
            onSongSwipe = {},
            onBrowseClick = onBrowseClick,
            onBrowseLongPress = onBrowseLongPress,
            downloadStatuses = emptyMap(),
        )
    }
}

@Composable
private fun MelodicSearchHeroCard(
    result: SearchResult,
    onSongClick: (Song) -> Unit,
    onBrowseClick: (BrowseItem) -> Unit,
    onBrowsePlay: (BrowseItem) -> Unit,
) {
    val song = when (result) {
        is SearchResult.TopTrack -> result.song
        is SearchResult.Track -> result.song
        is SearchResult.Browse -> null
    }
    val browse = (result as? SearchResult.Browse)?.item
    val artist = browse?.type == BrowseType.ARTIST
    val artwork = song?.thumbnailUrl ?: browse?.thumbnailUrl
    val painter = rememberAsyncImagePainter(artwork?.artworkAt(512))
    val painterState by painter.state.collectAsState()
    val loadedImage = (painterState as? coil3.compose.AsyncImagePainter.State.Success)?.result?.image
    val sampledImage = remember(loadedImage) {
        runCatching { loadedImage?.toBitmap(48, 48)?.asImageBitmap() }.getOrNull()
    }
    val dominant = remember(sampledImage) {
        runCatching { sampledImage?.dominantColor() }.getOrNull() ?: Color(0xFF34343D)
    }
    val heroTint = remember(dominant) { dominant.copy(alpha = 0.42f).compositeOver(MelodicHeroBase) }
    val title = song?.title ?: browse?.title.orEmpty()
    val subtitle = when {
        artist -> stringResource(Res.string.artist_label)
        song != null -> buildList {
            add(stringResource(Res.string.item_kind_song))
            if (song.artist.isNotBlank()) add(stringResource(Res.string.search_by_artist, song.artist))
            song.durationText?.takeIf(String::isNotBlank)?.let(::add)
        }.joinToString(" • ")
        browse?.type == BrowseType.ALBUM -> "${stringResource(Res.string.album_label)} • ${browse.subtitle.substringAfter(" • ", browse.subtitle)}"
        browse?.type == BrowseType.PLAYLIST -> "${stringResource(Res.string.playlist_action)} • ${browse.subtitle.substringAfter(" • ", browse.subtitle)}"
        else -> stringResource(Res.string.artist_label)
    }
    val imageSize = 104.dp
    val cardHeight = 196.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(cardHeight)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(heroTint, MelodicHeroBase)))
            .clickable { song?.let(onSongClick) ?: browse?.let(onBrowseClick) },
    ) {
        if (artwork != null) {
            AsyncImage(
                model = artwork.artworkAt(512),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().graphicsLayer {
                    alpha = 0.55f
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        renderEffect = android.graphics.RenderEffect
                            .createBlurEffect(70f, 70f, android.graphics.Shader.TileMode.CLAMP)
                            .asComposeRenderEffect()
                    }
                },
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.55f to Color.Black.copy(alpha = 0.62f),
                        1f to Color.Black.copy(alpha = 0.88f),
                    ),
                ),
            )
            androidx.compose.foundation.Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
                    .size(imageSize)
                    .clip(if (artist) CircleShape else RoundedCornerShape(14.dp)),
            )
        } else {
            Box(Modifier.align(Alignment.TopStart).padding(16.dp).size(imageSize).clip(if (artist) CircleShape else RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 16.dp, end = if (song == null && !artist) 0.dp else 64.dp)) {
            Text(title, color = Color.White, fontSize = if (artist) 22.sp else 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = MelodicSearchSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (song != null || (!artist && browse != null)) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp).size(48.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { song?.let(onSongClick) ?: browse?.let(onBrowsePlay) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp))
            }
        }
    }
}

private fun ImageBitmap.dominantColor(): Color {
    val pixels = toPixelMap()
    val stepX = (width / 24).coerceAtLeast(1)
    val stepY = (height / 24).coerceAtLeast(1)
    val buckets = HashMap<Int, Int>()
    for (y in 0 until height step stepY) for (x in 0 until width step stepX) {
        val pixel = pixels[x, y]
        if (pixel.alpha > 0.5f) {
            val red = (pixel.red * 31).toInt().coerceIn(0, 31)
            val green = (pixel.green * 31).toInt().coerceIn(0, 31)
            val blue = (pixel.blue * 31).toInt().coerceIn(0, 31)
            val key = (red shl 10) or (green shl 5) or blue
            buckets[key] = (buckets[key] ?: 0) + 1
        }
    }
    val dominant = buckets.maxByOrNull { it.value }?.key ?: return Color(0xFF34343D)
    fun muted(channel: Int) = (channel * 255 / 31 * 0.58f).toInt().coerceIn(12, 180)
    return Color(muted((dominant shr 10) and 31), muted((dominant shr 5) and 31), muted(dominant and 31))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicSearchResultRow(
    result: SearchResult,
    onSongClick: (Song) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onBrowseClick: (BrowseItem) -> Unit,
    onBrowseLongPress: ((BrowseItem) -> Unit)?,
    downloadStatuses: Map<String, MelodicDownloadStatus>,
) {
    when (result) {
        is SearchResult.TopTrack -> MelodicSearchSongRow(result.song, onSongClick, onSongLongPress, onSongSwipe, downloadStatuses)
        is SearchResult.Track -> MelodicSearchSongRow(result.song, onSongClick, onSongLongPress, onSongSwipe, downloadStatuses)
        is SearchResult.Browse -> {
            val item = result.item
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                            .combinedClickable(onClick = { onBrowseClick(item) }, onLongClick = { onBrowseLongPress?.invoke(item) })
                    .padding(vertical = MelodicScale.trackRowVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MelodicSearchResultArtwork(item.thumbnailUrl, Modifier.padding(start = 16.dp), circle = item.type == BrowseType.ARTIST)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(item.title, color = Color.White, fontSize = MelodicScale.songTitleSize, lineHeight = MelodicScale.songTitleLineHeight, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.subtitle.ifBlank { browseTypeLabel(item.type) }, color = MelodicScale.songSubtitleColor, fontSize = MelodicScale.songSubtitleSize, lineHeight = MelodicScale.songSubtitleLineHeight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (onBrowseLongPress != null && item.type != BrowseType.ARTIST) {
                    IconButton(onClick = { onBrowseLongPress(item) }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(Res.string.more), tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                } else Spacer(Modifier.width(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicSearchSongRow(
    song: Song,
    onClick: (Song) -> Unit,
    onLongPress: (Song) -> Unit,
    onSwipe: (Song) -> Unit,
    downloadStatuses: Map<String, MelodicDownloadStatus>,
) {
    SwipeToQueueBox(
        onSwipeToQueue = { onSwipe(song) },
        song = song,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MelodicSearchBackground)
                .combinedClickable(onClick = { onClick(song) }, onLongClick = { onLongPress(song) })
                .padding(vertical = MelodicScale.trackRowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MelodicSearchResultArtwork(song.thumbnailUrl, Modifier.padding(start = 16.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                Text(song.title, color = Color.White, fontSize = MelodicScale.songTitleSize, lineHeight = MelodicScale.songTitleLineHeight, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MelodicTrackStatusBadge(downloadStatuses[song.videoId] ?: MelodicDownloadStatus.NONE)
                    if (song.isExplicit == true) MelodicExplicitBadge()
                    Text(song.artist, color = MelodicScale.songSubtitleColor, fontSize = MelodicScale.songSubtitleSize, lineHeight = MelodicScale.songSubtitleLineHeight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = { onLongPress(song) }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(Res.string.more), tint = Color.White, modifier = Modifier.size(21.dp))
            }
        }
    }
}

@Composable
private fun MelodicSearchResultArtwork(url: String?, modifier: Modifier = Modifier, circle: Boolean = false) {
    Box(
        modifier = modifier.size(MelodicScale.trackArtworkSize).clip(if (circle) CircleShape else MelodicScale.trackArtworkShape).background(Color(0xFF242428)),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(model = url.artworkAt(256), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun browseTypeLabel(type: BrowseType): String = when (type) {
    BrowseType.ALBUM -> stringResource(Res.string.albums)
    BrowseType.ARTIST -> stringResource(Res.string.artists)
    BrowseType.PLAYLIST -> stringResource(Res.string.playlist_action)
    BrowseType.OTHER -> ""
}
