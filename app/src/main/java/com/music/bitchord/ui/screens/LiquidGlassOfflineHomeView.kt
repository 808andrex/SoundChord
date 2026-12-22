package com.music.bitchord.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.OfflinePlaylist
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.Downloads
import com.music.bitchord.download.SavedCollection
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_logo
import com.music.bitchord.ui.icons.SfIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI

private val GlassOfflineBg = Color(0xFF000000)
private val GlassHeroBorder = Color.White.copy(alpha = 0.16f)
private val GlassPillBg = Color(0xFF1C1C1E).copy(alpha = 0.74f)
private val GlassPillBorder = Color.White.copy(alpha = 0.14f)
private val GlassTileBg = Color(0xFF22242A).copy(alpha = 0.84f)
private val GlassSecondaryText = Color(0xFF9A9AA2)

/**
 * Liquid Glass Offline Home screen shown when [AppSettings.offlineMode] is enabled
 * or the device has no active internet connection while using [AppVisualTheme.LIQUID_GLASS].
 */
@Composable
fun LiquidGlassOfflineHomeView(
    bottomContentPadding: Dp,
    onPlayBackup: (List<Song>) -> Unit,
    onOpenSavedCollection: (SavedCollection) -> Unit,
    onOpenOfflinePlaylist: (OfflinePlaylist) -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenSmb: () -> Unit,
    onOpenWebDav: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val offlineMode by AppSettings.offlineMode.collectAsStateWithLifecycle()
    val savedDownloads by Downloads.saved.collectAsStateWithLifecycle()
    val savedCollectionsMap by Downloads.collections.collectAsStateWithLifecycle()
    val offlinePlaylists by OfflinePlaylists.playlists.collectAsStateWithLifecycle()
    val cacheContentsTick by AudioCache.contentsChanged.collectAsStateWithLifecycle()
    val smbHost by AppSettings.smbHost.collectAsStateWithLifecycle()
    val webdavUrl by AppSettings.webdavUrl.collectAsStateWithLifecycle()

    var backupSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var smbReachable by remember { mutableStateOf(false) }
    var webdavReachable by remember { mutableStateOf(false) }

    LaunchedEffect(savedDownloads, cacheContentsTick) {
        backupSongs = withContext(Dispatchers.IO) {
            val downloaded = runCatching { LocalMediaRepository.getDownloadedSongs(context) }
                .getOrDefault(emptyList())
            val cached = runCatching { AudioCache.cachedSongs() }
                .getOrDefault(emptyList())
                .filter { it.complete }
                .map { it.song }
            val local = runCatching { LocalMediaRepository.getLocalMusic(context) }
                .getOrDefault(emptyList())

            val seen = HashSet<String>()
            buildList {
                for (song in downloaded + cached + local) {
                    val key = song.localUri ?: song.videoId
                    if (seen.add(key)) add(song)
                }
            }
        }
    }

    LaunchedEffect(smbHost, webdavUrl, offlineMode) {
        withContext(Dispatchers.IO) {
            smbReachable = smbHost.isNotBlank() && isGlassTcpReachable(smbHost, 445)
            webdavReachable = !offlineMode && webdavUrl.isNotBlank() && isGlassWebDavReachable(webdavUrl)
        }
    }

    val downloadedReleases = remember(savedDownloads, savedCollectionsMap) {
        Downloads.savedReleases(savedDownloads)
    }
    val nonEmptyOfflinePlaylists = remember(offlinePlaylists) {
        offlinePlaylists.filter { it.songs.isNotEmpty() }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GlassOfflineBg)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(
            bottom = bottomContentPadding + 32.dp,
        ),
    ) {
        item(key = "glass_offline_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(Res.drawable.ic_logo),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(width = 36.dp, height = 26.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        item(key = "glass_offline_hero") {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                GlassOfflineHeroCard(
                    songCount = backupSongs.size,
                    onPlay = { if (backupSongs.isNotEmpty()) onPlayBackup(backupSongs) },
                )
            }
            Spacer(Modifier.height(26.dp))
        }

        item(key = "glass_while_offline_header") {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = stringResource(R.string.while_offline_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.while_offline_subtitle),
                    color = GlassSecondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        item(key = "glass_while_offline_carousel") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = downloadedReleases,
                    key = { "glass_release_${it.id}" },
                ) { collection ->
                    GlassOfflineArtworkCard(
                        title = collection.title,
                        subtitle = stringResource(
                            if (collection.playlist) R.string.offline_playlist_label else R.string.offline_album_label,
                        ),
                        artworkUrl = collection.thumbnailUrl,
                        fallbackIcon = SfIcons.LibraryMusic,
                        onClick = { onOpenSavedCollection(collection) },
                    )
                }

                items(
                    items = nonEmptyOfflinePlaylists,
                    key = { "glass_offline_pl_${it.id}" },
                ) { playlist ->
                    GlassOfflineArtworkCard(
                        title = playlist.title,
                        subtitle = stringResource(R.string.offline_playlist_label),
                        artworkUrl = playlist.songs.firstOrNull()?.thumbnailUrl,
                        fallbackIcon = SfIcons.LibraryMusic,
                        onClick = { onOpenOfflinePlaylist(playlist) },
                    )
                }

                item(key = "glass_local_music_card") {
                    GlassOfflineFrostedCard(
                        title = stringResource(R.string.local_music),
                        subtitle = stringResource(R.string.melodic_storage_legend_downloads_local),
                        icon = Icons.Rounded.Folder,
                        onClick = onOpenLocalMusic,
                    )
                }

                if (smbReachable) {
                    item(key = "glass_smb_card") {
                        GlassOfflineFrostedCard(
                            title = stringResource(R.string.smb),
                            subtitle = stringResource(R.string.offline_lan_available),
                            icon = Icons.Rounded.Folder,
                            onClick = onOpenSmb,
                        )
                    }
                }

                if (webdavReachable) {
                    item(key = "glass_webdav_card") {
                        GlassOfflineFrostedCard(
                            title = stringResource(R.string.webdav),
                            subtitle = stringResource(R.string.offline_lan_available),
                            icon = Icons.Rounded.Cloud,
                            onClick = onOpenWebDav,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassOfflineHeroCard(
    songCount: Int,
    onPlay: () -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    val enabled = songCount > 0
    val heroBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF14563F),
            Color(0xFF0B2F25),
            Color(0xFF071C17),
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(heroBrush)
            .border(1.dp, GlassHeroBorder, shape)
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(R.string.offline_mode_badge),
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                )
            }
            Spacer(Modifier.weight(1f))
            Image(
                painter = painterResource(Res.drawable.ic_logo),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier
                    .size(width = 28.dp, height = 20.dp)
                    .graphicsLayer { alpha = 0.65f },
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.offline_backup_title),
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (enabled) {
                stringResource(R.string.offline_backup_tracks_count_detail, songCount)
            } else {
                stringResource(R.string.offline_backup_empty)
            },
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.offline_backup_subtitle),
            color = Color.White.copy(alpha = 0.80f),
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier
                .alpha(if (enabled) 1f else 0.45f)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(enabled = enabled, onClick = onPlay)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.play),
                color = Color.Black,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun GlassOfflineArtworkCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    fallbackIcon: ImageVector,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(GlassTileBg)
                .border(1.dp, GlassPillBorder, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = GlassSecondaryText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GlassOfflineFrostedCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(GlassTileBg)
                .border(1.dp, GlassPillBorder, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = GlassSecondaryText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun isGlassTcpReachable(host: String, port: Int): Boolean = runCatching {
    Socket().use { socket ->
        socket.connect(InetSocketAddress(host, port), 800)
        true
    }
}.getOrDefault(false)

private fun isGlassWebDavReachable(rawUrl: String): Boolean = runCatching {
    val uri = URI(rawUrl)
    val host = uri.host ?: return false
    val port = when {
        uri.port > 0 -> uri.port
        uri.scheme.equals("https", ignoreCase = true) -> 443
        else -> 80
    }
    isGlassTcpReachable(host, port)
}.getOrDefault(false)
