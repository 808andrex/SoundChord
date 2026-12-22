package com.music.bitchord.ui.melodic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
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
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.Downloads
import com.music.bitchord.download.SavedCollection
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.ui.icons.SfIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI

private val OfflineBg = Color(0xFF0D0D0D)
private val OfflineCardBg = Color(0xFF1A1A1A)
private val OfflineTileBg = Color(0xFF242428)
private val OfflineBorder = Color.White.copy(alpha = 0.08f)
private val OfflineSecondary = Color(0xFF9A9AA2)

/**
 * Offline Home screen shown automatically whenever [AppSettings.offlineMode] is enabled
 * or the device has no active internet connection ([AppSettings.meteredConnection] == null).
 *
 * Uses the clean Melodic Dark visual language (#0D0D0D background, #1A1A1A cards, 24.dp corners)
 * with an "Offline backup" card on top and a "While you're offline" horizontal carousel below.
 */
@Composable
fun OfflineHomeView(
    listenerName: String?,
    accountAvatarUrl: String?,
    onProfileClick: () -> Unit,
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

            val seenIds = HashSet<String>()
            buildList {
                for (song in downloaded + cached + local) {
                    val key = song.localUri ?: song.videoId
                    if (seenIds.add(key)) add(song)
                }
            }
        }
    }

    LaunchedEffect(smbHost, webdavUrl, offlineMode) {
        withContext(Dispatchers.IO) {
            smbReachable = smbHost.isNotBlank() && isTcpReachable(smbHost, 445)
            webdavReachable = !offlineMode && webdavUrl.isNotBlank() && isWebDavReachable(webdavUrl)
        }
    }

    val downloadedReleases = remember(savedDownloads, savedCollectionsMap) {
        Downloads.savedReleases(savedDownloads)
    }
    val nonEmptyOfflinePlaylists = remember(offlinePlaylists) {
        offlinePlaylists.filter { it.songs.isNotEmpty() }
    }
    val collageUrls = remember(backupSongs) {
        backupSongs.mapNotNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }
            .distinct()
            .take(4)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(OfflineBg),
        contentPadding = PaddingValues(
            bottom = bottomContentPadding + 28.dp,
        ),
    ) {
        item(key = "offline_header") {
            MelodicTopHeader(
                listenerName = listenerName,
                avatarUrl = accountAvatarUrl,
                onProfileClick = onProfileClick,
            )
            Spacer(Modifier.height(8.dp))
        }

        item(key = "offline_backup_card") {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                OfflineBackupCard(
                    songCount = backupSongs.size,
                    collageUrls = collageUrls,
                    onPlay = { if (backupSongs.isNotEmpty()) onPlayBackup(backupSongs) },
                )
            }
            Spacer(Modifier.height(26.dp))
        }

        item(key = "while_offline_header") {
            Text(
                text = stringResource(R.string.while_offline_title),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(14.dp))
        }

        item(key = "while_offline_carousel") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = downloadedReleases,
                    key = { "release_${it.id}" },
                ) { collection ->
                    OfflineCarouselArtworkCard(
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
                    key = { "offline_pl_${it.id}" },
                ) { playlist ->
                    OfflineCarouselArtworkCard(
                        title = playlist.title,
                        subtitle = stringResource(R.string.offline_playlist_label),
                        artworkUrl = playlist.songs.firstOrNull()?.thumbnailUrl,
                        fallbackIcon = SfIcons.LibraryMusic,
                        onClick = { onOpenOfflinePlaylist(playlist) },
                    )
                }

                item(key = "local_music_card") {
                    OfflineCarouselIconCard(
                        title = stringResource(R.string.local_music),
                        subtitle = stringResource(R.string.melodic_storage_legend_downloads_local),
                        icon = Icons.Rounded.Folder,
                        accentBrush = Brush.linearGradient(
                            listOf(Color(0xFF2B2E38), Color(0xFF1A1C22)),
                        ),
                        onClick = onOpenLocalMusic,
                    )
                }

                if (smbReachable) {
                    item(key = "smb_lan_card") {
                        OfflineCarouselIconCard(
                            title = stringResource(R.string.smb),
                            subtitle = stringResource(R.string.offline_lan_available),
                            icon = Icons.Rounded.Folder,
                            accentBrush = Brush.linearGradient(
                                listOf(Color(0xFF1E3A5F), Color(0xFF14243A)),
                            ),
                            onClick = onOpenSmb,
                        )
                    }
                }

                if (webdavReachable) {
                    item(key = "webdav_lan_card") {
                        OfflineCarouselIconCard(
                            title = stringResource(R.string.webdav),
                            subtitle = stringResource(R.string.offline_lan_available),
                            icon = Icons.Rounded.Cloud,
                            accentBrush = Brush.linearGradient(
                                listOf(Color(0xFF2A3B4C), Color(0xFF16212C)),
                            ),
                            onClick = onOpenWebDav,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineBackupCard(
    songCount: Int,
    collageUrls: List<String>,
    onPlay: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val enabled = songCount > 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OfflineCardBg)
            .border(1.dp, OfflineBorder, shape)
            .padding(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OfflineBackupArtTile(collageUrls = collageUrls)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.offline_backup_title),
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (enabled) {
                        stringResource(R.string.offline_backup_tracks_count, songCount)
                    } else {
                        stringResource(R.string.offline_backup_empty)
                    },
                    color = OfflineSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.offline_backup_subtitle),
            color = Color.White.copy(alpha = 0.74f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .alpha(if (enabled) 1f else 0.45f)
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .clickable(enabled = enabled, onClick = onPlay)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.play),
                color = Color.Black,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun OfflineBackupArtTile(collageUrls: List<String>) {
    val tileShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(tileShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF2E2E36), Color(0xFF1A1A20)),
                ),
            )
            .border(1.dp, OfflineBorder, tileShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            collageUrls.size >= 4 -> {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(1f)) {
                        AsyncImage(
                            model = collageUrls[0],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                        AsyncImage(
                            model = collageUrls[1],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                    Row(Modifier.weight(1f)) {
                        AsyncImage(
                            model = collageUrls[2],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                        AsyncImage(
                            model = collageUrls[3],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                }
            }
            collageUrls.isNotEmpty() -> {
                AsyncImage(
                    model = collageUrls.first(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun OfflineCarouselArtworkCard(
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
                .background(OfflineTileBg)
                .border(1.dp, OfflineBorder, RoundedCornerShape(18.dp)),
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
            color = OfflineSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OfflineCarouselIconCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentBrush: Brush,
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
                .background(accentBrush)
                .border(1.dp, OfflineBorder, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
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
            color = OfflineSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun isTcpReachable(host: String, port: Int): Boolean = runCatching {
    Socket().use { socket ->
        socket.connect(InetSocketAddress(host, port), 800)
        true
    }
}.getOrDefault(false)

private fun isWebDavReachable(rawUrl: String): Boolean = runCatching {
    val uri = URI(rawUrl)
    val host = uri.host ?: return false
    val port = when {
        uri.port > 0 -> uri.port
        uri.scheme.equals("https", ignoreCase = true) -> 443
        else -> 80
    }
    isTcpReachable(host, port)
}.getOrDefault(false)
