package com.music.bitchord.ui.melodic

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.music.bitchord.data.SongInfo
import com.music.bitchord.data.SongAboutRepository
import com.music.bitchord.data.MusixmatchMetadataRepository
import com.music.bitchord.data.SongInfoRepository
import com.music.bitchord.data.TrackExtendedMetadata
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.apple_music_icon
import com.music.bitchord.sharedui.resources.spotify_icon
import com.music.bitchord.sharedui.resources.tidal_icon
import com.music.bitchord.sharedui.resources.youtube_music_icon
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import java.net.URLEncoder

private val MochySheet = Color(0xFF161618)
private val MochyCard = Color(0xFF222225)
private val MochyMuted = Color(0xFF9A9A9A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MelodicShareMusicSheet(
    song: Song,
    artworkUrl: String?,
    lyrics: List<LyricLine>,
    onShareSong: () -> Unit,
    onShareLyrics: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(song.videoId) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MochySheet,
        dragHandle = { MelodicSheetHandle() },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Compartir música", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            ShareChoiceCard(
                title = "Solo música",
                subtitle = "La canción en una tarjeta",
                onClick = onShareSong,
            ) {
                ShareArtworkPreview(artworkUrl, song.title, SongAboutRepository.validArtistName(song.artist).orEmpty())
            }
            ShareChoiceCard(
                title = "Letras",
                subtitle = "Fluyen junto con la canción",
                enabled = lyrics.isNotEmpty(),
                onClick = onShareLyrics,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF3A373A)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    lyrics.asSequence().filter { it.text.isNotBlank() }.take(3).forEach { line ->
                        Text(line.text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (lyrics.none { it.text.isNotBlank() }) Text("Aún no hay letras", color = MochyMuted, fontSize = 10.sp)
                }
            }
            ShareChoiceCard(
                title = "Copiar enlace",
                subtitle = if (copied) "Enlace copiado" else "El enlace de YouTube Music",
                onClick = {
                    clipboard.setText(AnnotatedString("https://music.youtube.com/watch?v=${song.videoId}"))
                    copied = true
                },
            ) {
                Icon(Icons.Rounded.Link, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(40.dp))
            }
            Box(
                Modifier.fillMaxWidth().height(48.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text("No, volver", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ShareChoiceCard(
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(136.dp).clip(RoundedCornerShape(24.dp))
            .background(MochyCard).clickable(enabled = enabled, onClick = onClick)
            .padding(start = 18.dp, top = 18.dp, bottom = 0.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(118.dp).height(118.dp).clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)), contentAlignment = Alignment.Center) {
            preview()
        }
        Spacer(Modifier.width(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White.copy(alpha = if (enabled) 1f else 0.45f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = MochyMuted.copy(alpha = if (enabled) 1f else 0.55f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ShareArtworkPreview(artworkUrl: String?, title: String, artist: String) {
    Box(Modifier.fillMaxWidth().height(118.dp).background(Color(0xFF403B3E)), contentAlignment = Alignment.Center) {
        if (artworkUrl != null) {
            AsyncImage(artworkUrl, null, Modifier.fillMaxWidth().height(118.dp), contentScale = ContentScale.Crop)
        }
        Column(
            Modifier.fillMaxWidth(0.76f).clip(RoundedCornerShape(12.dp)).background(Color(0xFF282528)).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AsyncImage(artworkUrl, null, Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(7.dp)), contentScale = ContentScale.Crop)
            Text(title, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, color = Color.White.copy(alpha = 0.65f), fontSize = 7.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MelodicSongDetailsSheet(
    song: Song,
    artworkUrl: String?,
    artistName: String,
    artistId: String?,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenStreamInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val info by produceState<SongInfo?>(null, song.videoId) { value = SongInfoRepository.load(song) }
    val extendedMetadata by produceState<TrackExtendedMetadata?>(null, song.videoId) {
        value = MusixmatchMetadataRepository.load(song)
    }
    val albumDescription by produceState<String?>(null, song.albumId) {
        value = SongAboutRepository.description(song)
    }
    val artistImage by produceState<String?>(null, artistId) {
        value = SongAboutRepository.artistImage(artistId)
    }
    val validArtistFallback = remember(artistName, song.artist, song.artists) {
        SongAboutRepository.validArtistName(artistName)
            ?: song.artists.firstNotNullOfOrNull { SongAboutRepository.validArtistName(it.name) }
            ?: SongAboutRepository.validArtistName(song.artist)
    }
    val resolvedArtistName by produceState(validArtistFallback.orEmpty(), artistId, validArtistFallback) {
        value = SongAboutRepository.artistName(artistId, validArtistFallback) ?: validArtistFallback.orEmpty()
    }
    var showSongAbout by remember { mutableStateOf(false) }
    var frontProgress by remember { mutableFloatStateOf(0f) }
    val contextScrollState = rememberScrollState()
    val detailsSheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !showSongAbout },
    )
    val detailsScale = lerp(0.94f, 1f, 1f - frontProgress)
    val detailsScrimAlpha = 0.38f * frontProgress
    val albumName = info?.album ?: song.albumName ?: "álbum"
    val description = extendedMetadata?.description ?: albumDescription
    val descriptionProvider = if (!extendedMetadata?.description.isNullOrBlank()) {
        extendedMetadata?.descriptionProvider ?: "musixmatch"
    } else if (!albumDescription.isNullOrBlank()) {
        "YouTube Music"
    } else {
        null
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .pointerInput(showSongAbout) {
                if (showSongAbout) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                }
            }
            .graphicsLayer {
                scaleX = detailsScale
                scaleY = detailsScale
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
        sheetState = detailsSheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MochySheet,
        dragHandle = { MelodicSheetHandle() },
    ) {
        Box(
            Modifier.fillMaxWidth()
                .wrapContentHeight(align = Alignment.Bottom)
                .background(MochySheet),
        ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(contextScrollState)
                .padding(horizontal = 20.dp).padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AsyncImage(artworkUrl ?: song.thumbnailUrl, null, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(resolvedArtistName, color = Color(0xFFB3B3B3), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!description.isNullOrBlank()) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MochyCard).padding(16.dp)) {
                    Text(description.orEmpty(), color = Color.White, fontSize = 14.sp, maxLines = 5, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
                    Text("provided by ${descriptionProvider.orEmpty()}", color = MochyMuted, fontSize = 12.sp, modifier = Modifier.align(Alignment.End).padding(top = 10.dp))
                }
            }
            DetailActionRow(
                title = "Ver $resolvedArtistName",
                icon = {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
                        if (artistImage != null) AsyncImage(artistImage, null, Modifier.size(36.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                        else Icon(Icons.Rounded.Person, null, tint = Color.Black.copy(alpha = 0.65f), modifier = Modifier.size(21.dp))
                    }
                },
                onClick = { onOpenArtist(resolvedArtistName) },
            )
            if (!song.albumId.isNullOrBlank()) {
                DetailActionRow(
                    title = "Ver $albumName",
                    icon = {
                        AsyncImage(artworkUrl ?: song.thumbnailUrl, null, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                    },
                    onClick = { song.albumId?.let(onOpenAlbum) },
                )
            }
            DetailActionRow("Acerca de la canción", icon = { DetailIcon(Icons.Rounded.Info) }, onClick = { showSongAbout = true })
            DetailActionRow("Información de transmisión", icon = { DetailIcon(Icons.Rounded.GraphicEq) }, onClick = onOpenStreamInfo)
            Box(
                Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)).clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) { Text("Listo", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.navigationBarsPadding())
        }
            if (showSongAbout) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = detailsScrimAlpha)))
            }
        }
    }
    if (showSongAbout) {
        MelodicSongAboutSheet(
            song = song,
            artworkUrl = artworkUrl,
            info = info,
            metadata = extendedMetadata,
            artistName = resolvedArtistName,
            artistImage = artistImage,
            description = description,
            descriptionProvider = descriptionProvider,
            contextScrollState = contextScrollState,
            onOpenArtist = {
                onDismiss()
                onOpenArtist(resolvedArtistName)
            },
            onProgressChange = { progress ->
                frontProgress = progress
            },
            onDismiss = {
                showSongAbout = false
                frontProgress = 0f
            },
        )
    }
}

@Composable
private fun DetailActionRow(title: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MochyCard).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DetailIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.Black.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicSongAboutSheet(
    song: Song,
    artworkUrl: String?,
    info: SongInfo?,
    metadata: TrackExtendedMetadata?,
    artistName: String,
    artistImage: String?,
    description: String?,
    descriptionProvider: String?,
    contextScrollState: ScrollState,
    onOpenArtist: (String) -> Unit,
    onProgressChange: (closeProgress: Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var frontOffsetPx by remember { mutableFloatStateOf(0f) }
    var frontViewportHeightPx by remember { mutableFloatStateOf(0f) }
    val frontExpansionProgress = if (
        frontViewportHeightPx > 0f &&
        !(sheetState.currentValue == SheetValue.Hidden && sheetState.targetValue == SheetValue.Hidden)
    ) {
        ((frontViewportHeightPx * 0.5f - frontOffsetPx) / (frontViewportHeightPx * 0.5f)).coerceIn(0f, 1f)
    } else {
        0f
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MochySheet,
        scrimColor = Color.Black.copy(alpha = frontExpansionProgress),
        dragHandle = {
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Cerrar acerca de la canción",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 8.dp).size(28.dp),
            )
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight()) {
            val viewportHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
            SideEffect { frontViewportHeightPx = viewportHeightPx }
            LaunchedEffect(sheetState, viewportHeightPx) {
                snapshotFlow {
                    val offset = runCatching { sheetState.requireOffset() }.getOrNull()
                    val partialAnchorPx = viewportHeightPx * 0.5f
                    val travelPx = (viewportHeightPx - partialAnchorPx).coerceAtLeast(1f)
                    offset?.takeIf { it.isFinite() && viewportHeightPx.isFinite() }?.let { currentOffset ->
                        val stackProgress = if (sheetState.currentValue == SheetValue.Hidden && sheetState.targetValue == SheetValue.Hidden) {
                            0f
                        } else {
                            ((viewportHeightPx - currentOffset) / travelPx).coerceIn(0f, 1f)
                        }
                        currentOffset to stackProgress
                    }
                }.collect { state ->
                    state?.let { (offset, closeProgress) ->
                        frontOffsetPx = offset
                        onProgressChange(closeProgress)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().fillMaxHeight().background(MochySheet)) {
                MelodicSongAboutContent(
                    song = song,
                    artworkUrl = artworkUrl,
                    info = info,
                    metadata = metadata,
                    artistName = artistName,
                    artistImage = artistImage,
                    description = description,
                    descriptionProvider = descriptionProvider,
                    contextScrollState = contextScrollState,
                    onOpenArtist = { onOpenArtist(artistName) },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicSongAboutContent(
    song: Song,
    artworkUrl: String?,
    info: SongInfo?,
    metadata: TrackExtendedMetadata?,
    artistName: String,
    artistImage: String?,
    description: String?,
    descriptionProvider: String?,
    contextScrollState: ScrollState,
    onOpenArtist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val aboutScrollState = rememberScrollState()
    val mirrorScrollConnection = remember(aboutScrollState, contextScrollState) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y != 0f) contextScrollState.dispatchRawDelta(consumed.y)
                return Offset.Zero
            }
        }
    }
    val aboutRows = listOfNotNull(
        ("Género" to metadata?.genres?.takeIf { it.isNotEmpty() }?.joinToString(", ")).takeIf { it.second != null },
        ("Fecha de lanzamiento" to (metadata?.releaseDate ?: info?.releaseDate ?: info?.releaseYear)).takeIf { it.second != null },
        ("Álbum" to (info?.album ?: song.albumName)).takeIf { it.second != null },
        ("Artista" to artistName).takeIf { artistName.isNotBlank() },
        ("Escrito por" to metadata?.writers?.takeIf { it.isNotEmpty() }?.joinToString(", ")).takeIf { it.second != null },
        ("Producido por" to metadata?.producers?.takeIf { it.isNotEmpty() }?.joinToString(", ")).takeIf { it.second != null },
        ("Duración" to song.durationText).takeIf { !song.durationText.isNullOrBlank() },
    )
    val query = remember(song.title, artistName) { URLEncoder.encode("${song.title} $artistName", "UTF-8").replace("+", "%20") }
    val stores = listOf(
        Triple("Spotify", Res.drawable.spotify_icon, "https://open.spotify.com/search/$query"),
        Triple("YouTube Music", Res.drawable.youtube_music_icon, "https://music.youtube.com/search?q=$query"),
        Triple("Apple Music", Res.drawable.apple_music_icon, "https://music.apple.com/search?term=$query"),
        Triple("Tidal", Res.drawable.tidal_icon, "https://listen.tidal.com/search?q=$query"),
    )
    var expandedDescription by remember(description) { mutableStateOf(false) }
    var descriptionOverflow by remember(description) { mutableStateOf(description.orEmpty().length > 260) }
    Column(
        Modifier.fillMaxWidth().fillMaxHeight().background(MochySheet)
            .nestedScroll(mirrorScrollConnection).verticalScroll(aboutScrollState)
            .padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
            Text("Acerca de la canción", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                AsyncImage(artworkUrl ?: song.thumbnailUrl, null, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(artistName, color = MochyMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            androidx.compose.material3.HorizontalDivider(color = Color.White.copy(alpha = 0.14f), thickness = 0.5.dp)
            Text("Información general", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            aboutRows.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 6.dp).size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.52f)))
                    Spacer(Modifier.width(10.dp))
                    Text(label, color = MochyMuted, fontSize = 14.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(value.orEmpty(), color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                }
            }
            if (!description.isNullOrBlank()) {
                androidx.compose.material3.HorizontalDivider(Modifier.padding(top = 8.dp), color = Color.White.copy(alpha = 0.14f), thickness = 0.5.dp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Acerca de", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.clip(CircleShape).background(MochyCard).padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Text(descriptionProvider?.replaceFirstChar { it.uppercase() } ?: "Musixmatch", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Column(
                    Modifier.fillMaxWidth().animateContentSize(
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    ).clip(RoundedCornerShape(20.dp)).background(MochyCard).padding(16.dp),
                ) {
                    Text(
                        description.orEmpty(),
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        maxLines = if (expandedDescription) Int.MAX_VALUE else 5,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (it.hasVisualOverflow) descriptionOverflow = true },
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (descriptionOverflow) {
                            Text(
                                if (expandedDescription) "Ver menos" else "Ver más",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(CircleShape).clickable { expandedDescription = !expandedDescription }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                        Text(
                            "provided by ${descriptionProvider.orEmpty()}",
                            color = MochyMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(top = 8.dp), color = Color.White.copy(alpha = 0.14f), thickness = 0.5.dp)
            Text("Por", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Column(Modifier.clickable { onOpenArtist(artistName) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(MochyCard), contentAlignment = Alignment.Center) {
                    if (artistImage != null) AsyncImage(artistImage, null, Modifier.size(72.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    else Icon(Icons.Rounded.Person, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(36.dp))
                }
                Text(artistName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(top = 8.dp), color = Color.White.copy(alpha = 0.14f), thickness = 0.5.dp)
            Text("También disponible en", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                stores.forEach { (name, icon, url) ->
                    Column(Modifier.width(74.dp).clickable { runCatching { uriHandler.openUri(url) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(icon),
                            contentDescription = name,
                            modifier = Modifier.size(68.dp),
                            contentScale = ContentScale.Fit,
                        )
                        Text(name, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().height(46.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)).clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text("Listo", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.navigationBarsPadding())
        }
}

@Composable
private fun MelodicSheetHandle() {
    Box(Modifier.padding(top = 12.dp, bottom = 18.dp).size(width = 40.dp, height = 4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.32f)))
}
