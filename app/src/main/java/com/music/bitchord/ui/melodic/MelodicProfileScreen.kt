package com.music.bitchord.ui.melodic

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.ui.icons.SfIcons

private val ProfileCardShape = RoundedCornerShape(24.dp)
private val PlaylistThumbShape = RoundedCornerShape(16.dp)

/**
 * Tidal / Deezer-inspired listener profile screen exclusive to [AppVisualTheme.MELODIC_DARK].
 */
@Composable
fun MelodicProfileScreen(
    account: Account?,
    playlists: List<ShelfItem>,
    likedSongsCount: Int,
    albumsCount: Int,
    artistsCount: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenPlaylistDetail: (ShelfItem) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenArtists: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val cardColor = if (palette.isLight) palette.cardBg else Color(0xFF18181A)
    val borderColor = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
        // Top bar: circular back button on the left.
        Box(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.cardBg)
                .border(1.dp, borderColor, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.back),
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.height(22.dp))

        // Profile header: large circular YouTube Music avatar + name + handle/email.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(1.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val avatarUrl = account?.thumbnailUrl?.takeIf { it.isNotBlank() }
                if (avatarUrl != null) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = SfIcons.Person,
                        contentDescription = null,
                        tint = palette.textPrimary.copy(alpha = 0.78f),
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account?.name?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.youtube_music_account),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val handle = account?.email?.takeIf { it.isNotBlank() }
                if (handle != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = handle,
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        // Playlists section header with count + chevron.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenPlaylists)
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.library_category_playlists),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (playlists.isNotEmpty()) {
                Text(
                    text = "${playlists.size}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        if (playlists.isEmpty()) {
            Text(
                text = stringResource(R.string.melodic_profile_playlists_empty),
                fontSize = 13.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = playlists.take(15),
                    key = { it.browseId ?: "${it.title}:${it.subtitle}" },
                ) { playlist ->
                    Column(
                        modifier = Modifier
                            .width(140.dp)
                            .clickable { onOpenPlaylistDetail(playlist) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(140.dp)
                                .clip(PlaylistThumbShape)
                                .background(cardColor)
                                .border(1.dp, borderColor, PlaylistThumbShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!playlist.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = playlist.thumbnailUrl,
                                    contentDescription = playlist.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = playlist.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (playlist.subtitle.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = playlist.subtitle,
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(26.dp))

        // Quick library shortcuts: Liked Songs, Albums, Artists.
        Surface(
            shape = ProfileCardShape,
            color = cardColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(ProfileCardShape),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                ProfileShortcutRow(
                    palette = palette,
                    icon = Icons.Rounded.Favorite,
                    title = stringResource(R.string.auto_liked),
                    count = likedSongsCount.takeIf { it > 0 },
                    onClick = onOpenLikedSongs,
                )
                HorizontalDivider(color = borderColor, thickness = 1.dp)
                ProfileShortcutRow(
                    palette = palette,
                    icon = Icons.Rounded.Album,
                    title = stringResource(R.string.library_category_albums),
                    count = albumsCount.takeIf { it > 0 },
                    onClick = onOpenAlbums,
                )
                HorizontalDivider(color = borderColor, thickness = 1.dp)
                ProfileShortcutRow(
                    palette = palette,
                    icon = Icons.Rounded.Person,
                    title = stringResource(R.string.library_category_artists),
                    count = artistsCount.takeIf { it > 0 },
                    onClick = onOpenArtists,
                )
            }
        }
    }
}

@Composable
private fun ProfileShortcutRow(
    palette: MelodicSettingsPalette,
    icon: ImageVector,
    title: String,
    count: Int?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.iconCircleBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Text(
                text = "$count",
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}
