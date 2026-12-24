package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.music.bitchord.ui.components.VideoThumbnails
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.components.SwipeToQueueBox
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.player.PlayerSettings
import org.jetbrains.compose.resources.stringResource
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.artist_about
import com.music.bitchord.sharedui.resources.artist_albums
import com.music.bitchord.sharedui.resources.artist_apple_music_playlists
import com.music.bitchord.sharedui.resources.artist_verified
import com.music.bitchord.sharedui.resources.artist_follow
import com.music.bitchord.sharedui.resources.artist_following
import com.music.bitchord.sharedui.resources.artist_featured_on
import com.music.bitchord.sharedui.resources.artist_latest_release
import com.music.bitchord.sharedui.resources.artist_latest_videos
import com.music.bitchord.sharedui.resources.artist_more
import com.music.bitchord.sharedui.resources.artist_popular
import com.music.bitchord.sharedui.resources.artist_similar
import com.music.bitchord.sharedui.resources.search
import com.music.bitchord.sharedui.resources.sort_by
import com.music.bitchord.sharedui.resources.sort_date_added_toggle
import com.music.bitchord.sharedui.resources.sort_default
import com.music.bitchord.sharedui.resources.sort_title_ascending
import com.music.bitchord.sharedui.resources.sort_title_descending
import com.music.bitchord.sharedui.resources.artist_singles
import com.music.bitchord.sharedui.resources.see_more
import com.music.bitchord.sharedui.resources.artist_bio_source_wikipedia
import com.music.bitchord.sharedui.resources.share_artist_title

private val MelodicBase = Color(0xFF0D0D0D)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun MelodicArtistScreen(
    page: DetailPage,
    downloadStatuses: Map<String, MelodicDownloadStatus> = emptyMap(),
    shuffleEnabled: Boolean = false,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onToggleSubscription: (() -> Unit)?,
    onPlay: (List<Song>) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    libraryItems: List<ShelfItem>,
    onSectionItemClick: (ShelfItem) -> Unit,
    onSectionMore: (HomeShelf) -> Unit,
    appleMusicPlaylists: List<ShelfItem> = emptyList(),
    onLoadAppleMusicPlaylists: () -> Unit = {},
    aboutPhotoUrl: String? = null,
    onLoadAboutPhoto: (List<String>) -> Unit = {},
) {
    LaunchedEffect(page.browseId) { onLoadAppleMusicPlaylists() }
    val context = LocalContext.current
    var showShareSheet by remember(page.browseId) { mutableStateOf(false) }
    val artworkPalette = rememberArtworkPalette(page.thumbnailUrl, dark = true)
    val dominantColor = artworkPalette.elevated
    val songs = (page.songs as? UiState.Success)?.data.orEmpty()
    val sections = page.sections
    val catalogueTitles = remember(songs, sections) {
        (songs.map { it.title } + sections.flatMap { shelf -> shelf.items.map { it.title } })
            .filter(String::isNotBlank)
            .distinct()
    }
    LaunchedEffect(page.browseId, catalogueTitles) {
        if (catalogueTitles.isNotEmpty()) onLoadAboutPhoto(catalogueTitles)
    }
    val popular = remember(sections, songs) { songs.take(5) }
    val popularShelf = HomeShelf(
        title = com.music.bitchord.data.YtMusicRepository.ARTIST_POPULAR_SHELF,
        items = songs.map { song -> ShelfItem(song.title, song.artist, song.thumbnailUrl, song.videoId, null, isVideo = song.isVideo) },
        moreBrowseId = page.artistSongsBrowseId,
        moreParams = page.artistSongsParams,
        layout = com.music.bitchord.data.model.ShelfLayout.LIST,
    )
    val isSinglesTitle: (String) -> Boolean = { label ->
        label.contains("single", true) || label.contains("sencillo", true) || Regex("\\bep\\b", RegexOption.IGNORE_CASE).containsMatchIn(label)
    }
    val singles = sections
        .filter { isSinglesTitle(it.title) }
        .filter { shelf -> shelf.items.any { it.isAlbum || it.browseId?.startsWith("MPRE", ignoreCase = true) == true } }
        .distinctBy { "singles" }
    val albums = sections
        .filter { it.title.contains("album", true) || it.title.contains("álbum", true) }
        .filter { shelf -> shelf.items.any { it.isAlbum || it.browseId?.startsWith("MPRE", ignoreCase = true) == true } }
        .distinctBy { "albums" }
    val videos = sections
        .filter { it.layout.name == "VIDEO" || it.items.any(ShelfItem::isVideo) }
        .take(1)
    val similar = sections.filter { shelf ->
        shelf.title.contains("similar", true) || shelf.title.contains("related", true) ||
            (shelf.items.isNotEmpty() && shelf.items.count { it.browseId?.startsWith("UC") == true } * 2 >= shelf.items.size)
    }.distinctBy { "similar_artists" }
    val classifiedShelves = singles.toSet() + albums + videos + similar
    val featuredPlaylists = sections
        .filterNot { it in classifiedShelves }
        .filter { shelf ->
            shelf.items.isNotEmpty() && shelf.items.all { item ->
                val id = item.browseId.orEmpty()
                val isAlbum = item.isAlbum || id.startsWith("MPRE", true) || id.startsWith("OLAK", true)
                val isArtist = id.startsWith("UC", true)
                val isPlaylist = id.startsWith("VL", true) || id.startsWith("PL", true) || id.startsWith("RD", true) ||
                    item.subtitle.contains("playlist", true) || item.subtitle.contains("lista de reproducción", true)
                !isAlbum && !isArtist && !item.isVideo && item.browseId != null && isPlaylist
            }
        }
        .distinctBy { it.title.trim().lowercase() }
    var aboutSheetOpen by remember(page.browseId) { mutableStateOf(false) }
    val title = page.title
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(MelodicBase)) {
        AnimatedVisibility(
            visible = page.songs is UiState.Success,
            modifier = Modifier.fillMaxSize(),
            enter = if (reduceAnimation) EnterTransition.None else fadeIn(animationSpec = tween(200)),
            exit = if (reduceAnimation) ExitTransition.None else fadeOut(animationSpec = tween(100)),
        ) {
            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 28.dp),
            ) {
            item {
                Box(Modifier.fillMaxWidth().height(350.dp)) {
                    AsyncImage(
                        model = page.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.25f),
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.60f to Color.Transparent,
                            0.82f to MelodicBase.copy(alpha = 0.68f),
                            1.0f to MelodicBase,
                        ),
                    )))
                    Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 22.dp, vertical = 22.dp)) {
                        Text(title, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(page.monthlyListenerCount ?: page.subscriberCountText.orEmpty(), color = Color(0xFFB3B3B8), fontSize = 13.sp)
                        Spacer(Modifier.height(18.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                stringResource(if (page.subscription?.subscribed == true) Res.string.artist_following else Res.string.artist_follow),
                                color = Color.White,
                                modifier = Modifier.clip(CircleShape).background(dominantColor.copy(alpha = 0.26f).compositeOver(Color(0xFF1C1C20))).clickable(enabled = onToggleSubscription != null) { onToggleSubscription?.invoke() }.padding(horizontal = 20.dp, vertical = 11.dp),
                            )
                            RoundControl(MelodicArtistIcons.Shuffle, "Shuffle", dominantColor.copy(alpha = 0.26f).compositeOver(Color(0xFF1C1C20)), iconTint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White) { onShuffle(songs) }
                            RoundControl(MelodicArtistIcons.Play, "Play", MaterialTheme.colorScheme.primary, 50.dp, iconTint = MaterialTheme.colorScheme.onPrimary) { onPlay(songs) }
                        }
                    }
                }
            }
            val latestReleaseShelf = sections.firstOrNull { it.title.contains("album", true) || it.title.contains("single", true) || it.title.contains("álbum", true) || it.title.contains("sencillo", true) }
            val latestRelease = latestReleaseShelf?.items?.firstOrNull()
            if (latestRelease != null) {
                val release = latestRelease
                val releaseYear = Regex("20\\d{2}").find("${release.title} ${release.subtitle}")?.value
                item {
                    val releaseType = stringResource(if (latestReleaseShelf?.title?.contains("single", true) == true || latestReleaseShelf?.title?.contains("sencillo", true) == true) Res.string.artist_singles else Res.string.artist_albums)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp).heightIn(min = 98.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(
                            dominantColor.copy(alpha = 0.32f).compositeOver(Color(0xFF16161A)),
                            dominantColor.copy(alpha = 0.16f).compositeOver(Color(0xFF16161A)),
                        )))
                        .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .clickable { onSectionItemClick(release) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(Res.string.artist_latest_release).uppercase(), color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp, letterSpacing = 0.8.sp)
                            Text(release.title, color = Color(0xFFF2F2F5), fontSize = MelodicScale.cardTitleSize, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (releaseYear != null) "$releaseType • $releaseYear" else releaseType,
                                color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Art(release.thumbnailUrl, 72.dp, RoundedCornerShape(10.dp))
                    }
                }
            }
            if (popular.isNotEmpty()) item {
                Column(Modifier.padding(top = 8.dp)) {
                    val canShowMore = !popularShelf.moreBrowseId.isNullOrBlank()
                    SectionHeading(
                        stringResource(Res.string.artist_popular),
                        if (canShowMore) stringResource(Res.string.artist_more) else null,
                    ) {
                        if (canShowMore) onSectionMore(popularShelf)
                    }
                    popular.forEachIndexed { index, song ->
                        SwipeToQueueBox(
                            onSwipeToQueue = {},
                            song = song,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.fillMaxWidth().background(MelodicBase).clickable { onSongClick(popular, index) }.padding(horizontal = 20.dp, vertical = MelodicScale.trackRowVerticalPadding), verticalAlignment = Alignment.CenterVertically) {
                                Art(song.thumbnailUrl, MelodicScale.trackArtworkSize, MelodicScale.trackArtworkShape)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(song.title, color = Color.White, fontSize = MelodicScale.songTitleSize, lineHeight = MelodicScale.songTitleLineHeight, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        MelodicTrackStatusBadge(downloadStatuses[song.videoId] ?: MelodicDownloadStatus.NONE)
                                        if (song.isExplicit == true) MelodicExplicitBadge()
                                        Text(song.artist, color = MelodicScale.songSubtitleColor, fontSize = MelodicScale.songSubtitleSize, lineHeight = MelodicScale.songSubtitleLineHeight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Text("⋮", color = Color.White, fontSize = 23.sp, modifier = Modifier.clickable { onSongLongPress(song) }.padding(horizontal = 12.dp))
                            }
                        }
                    }
                }
            }
            singles.forEach { shelf -> item { ShelfBlock(shelf, stringResource(Res.string.artist_singles), onSectionItemClick, onSectionMore) } }
            albums.forEach { shelf -> item { ShelfBlock(shelf, stringResource(Res.string.artist_albums), onSectionItemClick, onSectionMore) } }
            videos.forEach { shelf -> item { ShelfBlock(shelf, stringResource(Res.string.artist_latest_videos), onSectionItemClick, onSectionMore, video = true) } }
            featuredPlaylists.forEach { shelf -> item { ShelfBlock(shelf, stringResource(Res.string.artist_featured_on), onSectionItemClick, onSectionMore, showMore = false) } }
            similar.forEach { shelf -> item { ShelfBlock(shelf, stringResource(Res.string.artist_similar), onSectionItemClick, onSectionMore, circular = true, showMore = false) } }
            if (appleMusicPlaylists.isNotEmpty()) item {
                val appleTitle = stringResource(Res.string.artist_apple_music_playlists)
                val appleShelf = HomeShelf(
                    title = appleTitle,
                    items = appleMusicPlaylists,
                    subtitle = "apple_music_artist_playlists",
                    layout = com.music.bitchord.data.model.ShelfLayout.CARDS,
                )
                ShelfBlock(appleShelf, appleTitle, onSectionItemClick, onSectionMore, showMore = false)
            }
            item {
                val aboutShape = RoundedCornerShape(16.dp)
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp)) {
                    Text(stringResource(Res.string.artist_about), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
                    Box(
                        Modifier.fillMaxWidth()
                            .height(390.dp)
                            .clip(aboutShape)
                            .background(Color(0xFF141416))
                            .clickable { aboutSheetOpen = true },
                    ) {
                        AsyncImage(
                            model = aboutPhotoUrl ?: page.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.matchParentSize().graphicsLayer(scaleX = 1.18f, scaleY = 1.18f),
                        )
                        Box(
                            Modifier.matchParentSize().background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.38f to Color.Transparent,
                                        0.62f to Color(0xCC121215),
                                        1.0f to Color(0xF5101013),
                                    ),
                                ),
                            ),
                        )
                        Column(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp),
                        ) {
                            Text(stringResource(Res.string.artist_verified), color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                            Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                            Text(page.monthlyListenerCount ?: page.subscriberCountText.orEmpty(), color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                page.description.orEmpty(),
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { aboutSheetOpen = true },
                            )
                            Text(
                                stringResource(Res.string.see_more),
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 6.dp).clickable { aboutSheetOpen = true },
                            )
                        }
                    }
                }
            }
            }
        }
        when (val loadState = page.songs) {
            UiState.Loading -> Box(
                Modifier.fillMaxSize().background(MelodicBase),
                contentAlignment = Alignment.Center,
            ) {
                ThreeDotsLoadingIndicator()
            }
            is UiState.Error -> {
                val offlineMode by com.music.bitchord.data.Http.offlineModeState.collectAsStateWithLifecycle()
                val hasNetwork by com.music.bitchord.data.Http.hasNetworkState.collectAsStateWithLifecycle()
                if (offlineMode || !hasNetwork || loadState.message == "Offline mode is enabled") {
                    com.music.bitchord.ui.components.OfflineStateView(
                        fillScreen = true,
                        modifier = Modifier.background(MelodicBase),
                    )
                } else {
                    Box(
                        Modifier.fillMaxSize().background(MelodicBase).padding(horizontal = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(loadState.message, color = Color(0xFFB3B3B8))
                    }
                }
            }
            is UiState.Success -> Unit
        }
        if (aboutSheetOpen) {
            val aboutSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
            ModalBottomSheet(
                onDismissRequest = { aboutSheetOpen = false },
                sheetState = aboutSheetState,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                containerColor = Color(0xFF121212),
                contentColor = Color.White,
                dragHandle = {
                    Box(
                        Modifier.fillMaxWidth().height(28.dp).background(Color(0xFF121212)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.34f)))
                    }
                },
            ) {
                Column(
                    Modifier.fillMaxWidth().fillMaxHeight(0.86f).background(Color(0xFF121212)).navigationBarsPadding(),
                ) {
                    Box(Modifier.fillMaxWidth().height(220.dp)) {
                        AsyncImage(
                            model = aboutPhotoUrl ?: page.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.50f to Color(0x33121212),
                                        0.86f to Color(0xDD121212),
                                        1.0f to Color(0xFF121212),
                                    ),
                                ),
                            ),
                        )
                    }
                    Column(
                        Modifier.fillMaxWidth().background(Color(0xFF121212)).padding(horizontal = 20.dp).padding(bottom = 18.dp),
                    ) {
                        Text(stringResource(Res.string.artist_verified), color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                        Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text(page.monthlyListenerCount ?: page.subscriberCountText.orEmpty(), color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).background(Color(0xFF121212)).padding(horizontal = 20.dp, vertical = 18.dp),
                    ) {
                        Text(
                            page.description.orEmpty(),
                            color = Color(0xFFE4E4E7),
                            fontSize = 15.sp,
                            lineHeight = 23.sp,
                        )
                        Spacer(Modifier.height(24.dp))
                        Text(stringResource(Res.string.artist_bio_source_wikipedia), color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
                    }
                }
            }
        }
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().height(48.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundControl(Icons.AutoMirrored.Rounded.ArrowBack, "Back", Color.Black.copy(alpha = 0.32f), 38.dp, onClick = onBack)
            Spacer(Modifier.weight(1f))
            RoundControl(MelodicNowPlayingIcons.Share, "Share", Color.Black.copy(alpha = 0.32f), 38.dp) {
                showShareSheet = true
            }
        }
    }
    if (showShareSheet) {
        val shareUrl = "https://music.youtube.com/channel/${page.browseId}"
        MelodicShareLinkSheet(
            title = org.jetbrains.compose.resources.stringResource(Res.string.share_artist_title),
            url = shareUrl,
            onShareApp = {
                showShareSheet = false
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, shareUrl)
                }
                context.startActivity(android.content.Intent.createChooser(intent, page.title))
            },
            onCopyLink = { showShareSheet = false },
            onDismiss = { showShareSheet = false },
        )
    }
}

@Composable
fun MelodicArtistShelfScreen(
    shelf: HomeShelf,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onItemClick: (ShelfItem) -> Unit,
    isLoading: Boolean = false,
    initialSortOrder: Int = 0,
    onSortOrderChange: (Int) -> Unit = {},
    onPlayItems: (List<ShelfItem>, Int) -> Unit = { _, _ -> },
    onItemLongPress: (ShelfItem) -> Unit = {},
) {
    val isPopular = shelf.title == com.music.bitchord.data.YtMusicRepository.ARTIST_POPULAR_SHELF
    val isVideoShelf = shelf.layout == com.music.bitchord.data.model.ShelfLayout.VIDEO ||
        shelf.items.firstOrNull()?.isVideo == true
    val title = if (isPopular) stringResource(Res.string.artist_popular) else shelf.title

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortOrder by remember(shelf.title, initialSortOrder) { mutableStateOf(initialSortOrder) } // 0 = default/recent, 1 = A-Z, 2 = Z-A
    var sortSheetOpen by rememberSaveable { mutableStateOf(false) }
    var isListView by rememberSaveable(shelf.title) { mutableStateOf(isPopular || isVideoShelf) }

    val sortOptions = if (isPopular) {
        listOf(
            MelodicSortOption(0, stringResource(Res.string.sort_default)),
            MelodicSortOption(1, stringResource(Res.string.sort_title_ascending)),
            MelodicSortOption(2, stringResource(Res.string.sort_title_descending)),
        )
    } else {
        listOf(
            MelodicSortOption(0, stringResource(Res.string.sort_date_added_toggle)),
            MelodicSortOption(1, stringResource(Res.string.sort_title_ascending)),
            MelodicSortOption(2, stringResource(Res.string.sort_title_descending)),
        )
    }

    val displayedItems = remember(shelf.items, searchQuery, sortOrder) {
        val q = searchQuery.trim()
        val filtered = if (q.isEmpty()) shelf.items else shelf.items.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }
        when (sortOrder) {
            1 -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            2 -> filtered.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
            else -> filtered
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MelodicBase)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(Res.string.search),
                        tint = Color.White,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { sortSheetOpen = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (!isVideoShelf) {
                    IconButton(
                        onClick = { isListView = !isListView },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = if (isListView) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = searchOpen,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF1C1C1F))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.search),
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 14.sp,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (displayedItems.isEmpty() && isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = contentPadding.calculateBottomPadding()),
                    contentAlignment = Alignment.Center,
                ) {
                    ThreeDotsLoadingIndicator(color = Color.White)
                }
            } else if (isVideoShelf || isListView) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 6.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    ),
                ) {
                    itemsIndexed(
                        items = displayedItems,
                        key = { index, item -> "artist-shelf-list-$index-${item.browseId ?: item.videoId ?: item.title}" },
                    ) { index, item ->
                        val subtitle = if (item.durationText != null) "${item.subtitle} • ${item.durationText}" else item.subtitle
                        val isVideoItem = isVideoShelf || item.isVideo
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isPopular || isVideoItem || (item.videoId != null && item.browseId == null)) {
                                        onPlayItems(displayedItems, index)
                                    } else {
                                        onItemClick(item)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = MelodicScale.trackRowVerticalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isVideoItem) {
                                Box(
                                    modifier = Modifier
                                        .width(if (VideoThumbnails.square) 72.dp else 128.dp)
                                        .aspectRatio(if (VideoThumbnails.square) 1f else 16f / 9f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF242428)),
                                ) {
                                    AsyncImage(
                                        model = item.thumbnailUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.5f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = MelodicArtistIcons.Play,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            } else {
                                Art(item.thumbnailUrl, MelodicScale.trackArtworkSize, MelodicScale.trackArtworkShape)
                            }
                            Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = MelodicScale.songTitleSize,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = if (isVideoItem) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        color = MelodicScale.songSubtitleColor,
                                        fontSize = MelodicScale.songSubtitleSize,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(onClick = { onItemLongPress(item) }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    if (isLoading && displayedItems.isNotEmpty()) {
                        item(key = "artist-shelf-loading-more") {
                            Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                                ThreeDotsLoadingIndicator(dotSize = 7.dp, spacing = 5.dp)
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    gridItemsIndexed(
                        items = displayedItems,
                        key = { index, item -> "artist-shelf-grid-$index-${item.browseId ?: item.videoId ?: item.title}" },
                    ) { index, item ->
                        val shape = RoundedCornerShape(12.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isPopular || (item.videoId != null && item.browseId == null)) {
                                        onPlayItems(displayedItems, index)
                                    } else {
                                        onItemClick(item)
                                    }
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(shape)
                                    .background(Color(0xFF1C1C1F))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), shape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!item.thumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = item.thumbnailUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier.size(44.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.title,
                                color = Color.White,
                                fontSize = MelodicScale.cardTitleSize,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.subtitle.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = item.subtitle,
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = MelodicScale.cardSubtitleSize,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (isLoading && displayedItems.isNotEmpty()) {
                        item(key = "artist-shelf-grid-loading-more") {
                            Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                                ThreeDotsLoadingIndicator(dotSize = 7.dp, spacing = 5.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (sortSheetOpen) {
        MelodicSortBottomSheet(
            title = stringResource(Res.string.sort_by),
            options = sortOptions,
            selected = sortOrder,
            onSelect = { selected ->
                sortOrder = selected
                onSortOrderChange(selected)
            },
            onDismiss = { sortSheetOpen = false },
        )
    }
}

@Composable
private fun ShelfBlock(
    shelf: HomeShelf,
    label: String,
    onClick: (ShelfItem) -> Unit,
    onMore: (HomeShelf) -> Unit,
    video: Boolean = false,
    circular: Boolean = false,
    showMore: Boolean = true,
) {
    val canShowMore = showMore && !shelf.moreBrowseId.isNullOrBlank()
    Column(Modifier.padding(top = 18.dp)) {
        SectionHeading(label, if (canShowMore) stringResource(Res.string.artist_more) else null) {
            if (canShowMore) onMore(shelf)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            shelf.items.forEach { item ->
                Column(
                    Modifier.width(if (video) 244.dp else if (circular) 160.dp else 168.dp)
                        .clickable { onClick(item) },
                    horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    if (video) {
                        Box(Modifier.fillMaxWidth().height(138.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF242428))) {
                            AsyncImage(
                                model = item.thumbnailUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier.align(Alignment.TopStart).padding(10.dp).size(28.dp)
                                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.48f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(MelodicArtistIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        Art(item.thumbnailUrl, if (circular) 148.dp else 168.dp, if (circular) CircleShape else RoundedCornerShape(14.dp))
                    }
                    Text(
                        item.title,
                        color = Color.White,
                        fontSize = if (video) MelodicScale.songTitleSize else MelodicScale.cardTitleSize,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (video) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (circular) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
                        modifier = Modifier.fillMaxWidth().padding(top = if (video) 9.dp else 7.dp),
                    )
                    if (!circular) Text(item.subtitle, color = MelodicScale.songSubtitleColor, fontSize = if (video) MelodicScale.songSubtitleSize else MelodicScale.cardSubtitleSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, more: String?, onMore: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = MelodicScale.sectionTitleSize, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (more != null) MelodicSectionMorePill(label = more, onClick = onMore)
    }
}

@Composable
private fun Art(url: String?, size: androidx.compose.ui.unit.Dp, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(9.dp)) {
    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(shape).background(Color(0xFF242428)))
}

@Composable
private fun RoundControl(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, color: Color, size: androidx.compose.ui.unit.Dp = 46.dp, iconTint: Color = Color.White, onClick: () -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = description, tint = iconTint, modifier = Modifier.size(when {
            size == 38.dp -> 20.dp
            description == "Play" || description == "Shuffle" -> 24.dp
            else -> 22.dp
        }))
    }
}

private object MelodicArtistIcons {
    private val stroke = SolidColor(Color.White)

    private fun lineIcon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { pathData ->
                addPath(
                    pathData = addPathNodes(pathData),
                    fill = null,
                    stroke = stroke,
                    strokeLineWidth = 1.5f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Play by lazy {
        lineIcon(
            "melodic_artist_play",
            "M18.8906 12.846C18.5371 14.189 16.8667 15.138 13.5257 17.0361C10.296 18.8709 8.6812 19.7884 7.37983 19.4196C6.8418 19.2671 6.35159 18.9776 5.95624 18.5787C5 17.6139 5 15.7426 5 12C5 8.2574 5 6.3861 5.95624 5.42132C6.35159 5.02245 6.8418 4.73288 7.37983 4.58042C8.6812 4.21165 10.296 5.12907 13.5257 6.96393C16.8667 8.86197 18.5371 9.811 18.8906 11.154C19.0365 11.7084 19.0365 12.2916 18.8906 12.846Z",
        )
    }

    val Shuffle by lazy {
        lineIcon(
            "melodic_artist_shuffle",
            "M19.5576 4L20.4551 4.97574C20.8561 5.41165 21.0566 5.62961 20.9861 5.81481C20.9155 6 20.632 6 20.0649 6C18.7956 6 17.2771 5.79493 16.1111 6.4733C15.3903 6.89272 14.8883 7.62517 14.0392 9M3 18H4.58082C6.50873 18 7.47269 18 8.2862 17.5267C9.00708 17.1073 9.50904 16.3748 10.3582 15",
            "M19.5576 20L20.4551 19.0243C20.8561 18.5883 21.0566 18.3704 20.9861 18.1852C20.9155 18 20.632 18 20.0649 18C18.7956 18 17.2771 18.2051 16.1111 17.5267C15.2976 17.0534 14.7629 16.1815 13.6935 14.4376L10.7038 9.5624C9.63441 7.81853 9.0997 6.9466 8.2862 6.4733C7.47269 6 6.50873 6 4.58082 6H3",
        )
    }
}
