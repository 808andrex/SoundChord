package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.music.bitchord.R
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.components.LIBRARY_GRID_SPACING
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.ui.components.coverSharedElement
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.rememberCoverTap
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import org.jetbrains.compose.resources.painterResource

/**
 * Alternative Apple Music style Library screen (Ticket #23 / #102).
 *
 * Pure rendering layer backed by a pre-assembled [AppleMusicLibraryUiState]
 * produced off the main thread in `MainViewModel`:
 * - Single root [LazyColumn] (no nested scrollables or `LazyVerticalGrid`).
 * - Stable, unique keys on every category row and 2-column recently-added row.
 * - Bounded Coil [Size] requests on every artwork card with `aspectRatio(1f)`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppleMusicLibraryScreen(
    uiState: AppleMusicLibraryUiState,
    listState: LazyListState,
    onCategoryClick: (AppleMusicLibraryCategory) -> Unit,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            item(key = "am_library_title", contentType = "am_title") {
                Text(
                    text = stringResource(R.string.library),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(
                        start = PAGE_GUTTER,
                        end = PAGE_GUTTER,
                        top = 8.dp,
                        bottom = 12.dp,
                    ),
                )
            }

            items(
                items = uiState.categories,
                key = { entry -> "am_cat_${entry.category.name}" },
                contentType = { "am_category_row" },
            ) { entry ->
                AppleMusicCategoryRow(
                    entry = entry,
                    onClick = { onCategoryClick(entry.category) },
                )
            }

            item(key = "am_recently_added_header", contentType = "am_section_header") {
                Text(
                    text = stringResource(R.string.library_recently_added),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(
                        start = PAGE_GUTTER,
                        end = PAGE_GUTTER,
                        top = 24.dp,
                        bottom = 12.dp,
                    ),
                )
            }

            items(
                items = uiState.recentRows,
                key = { row -> row.key },
                contentType = { "am_recent_grid_row" },
            ) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
                ) {
                    key(row.first.key) {
                        RecentlyAddedSlotCard(
                            slot = row.first,
                            signedIn = uiState.signedIn,
                            onShelfItemClick = onShelfItemClick,
                            onShelfItemLongPress = onShelfItemLongPress,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    val second = row.second
                    if (second != null) {
                        key(second.key) {
                            RecentlyAddedSlotCard(
                                slot = second,
                                signedIn = uiState.signedIn,
                                onShelfItemClick = onShelfItemClick,
                                onShelfItemLongPress = onShelfItemLongPress,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            if (uiState.errorMessage != null) {
                item(key = "am_library_error", contentType = "am_message") {
                    MessageState(
                        message = uiState.errorMessage,
                        actionLabel = stringResource(R.string.retry),
                        onAction = onRetry,
                    )
                }
            } else if (!uiState.signedIn) {
                item(key = "am_library_signin", contentType = "am_message") {
                    MessageState(
                        message = stringResource(R.string.library_sign_in_description),
                        actionLabel = stringResource(R.string.sign_in),
                        onAction = onSignIn,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleMusicCategoryRow(
    entry: AppleMusicLibraryCategoryItem,
    onClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = PAGE_GUTTER),
        ) {
            if (entry.logo != null) {
                Icon(
                    painter = painterResource(entry.logo),
                    contentDescription = null,
                    tint = if (entry.category == AppleMusicLibraryCategory.SPOTIFY) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    },
                    modifier = Modifier.size(CATEGORY_ICON_SIZE),
                )
            } else if (entry.icon != null) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(CATEGORY_ICON_SIZE),
                )
            }
            Spacer(Modifier.width(CATEGORY_ICON_GAP))
            Text(
                text = stringResource(entry.titleRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = BitChordIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp),
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = PAGE_GUTTER + CATEGORY_ICON_SIZE + CATEGORY_ICON_GAP),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun RecentlyAddedSlotCard(
    slot: RecentlyAddedSlot,
    signedIn: Boolean,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (slot) {
        is RecentlyAddedSlot.LikedCard -> {
            LikedMusicGridCard(
                item = slot.item,
                customCoverUri = slot.customCoverUri,
                onClick = { onShelfItemClick(slot.item) },
                onLongPress = if (signedIn) {
                    { onShelfItemLongPress(slot.item) }
                } else {
                    null
                },
                modifier = modifier,
            )
        }
        is RecentlyAddedSlot.MediaCard -> {
            RecentlyAddedGridCard(
                item = slot.item,
                isPinned = slot.isPinned,
                onClick = { onShelfItemClick(slot.item) },
                onLongPress = { onShelfItemLongPress(slot.item) },
                modifier = modifier,
            )
        }
        is RecentlyAddedSlot.Skeleton -> {
            RecentlyAddedSkeletonCard(modifier = modifier)
        }
    }
}

@Composable
private fun LikedMusicGridCard(
    item: ShelfItem,
    customCoverUri: String?,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coverRequest = remember(context, customCoverUri) {
        customCoverUri?.takeIf { it.isNotBlank() }?.let { uri ->
            ImageRequest.Builder(context)
                .data(uri)
                .size(RECENT_CARD_COIL_SIZE)
                .memoryCacheKey("am_liked_$uri")
                .diskCacheKey("am_liked_$uri")
                .build()
        }
    }
    val cardToken = remember(item.browseId) { Any() }
    val openCard = rememberCoverTap(item.browseId, cardToken, onClick)

    Column(
        modifier = modifier.longPressMenuClickable(
            onClick = openCard,
            onLongClick = onLongPress,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CARD_SHAPE)
                .coverSharedElement(item.browseId, CARD_SHAPE, cardToken)
                .thumbnailBorder(CARD_SHAPE)
                .background(LIKED_CARD_GRADIENT),
            contentAlignment = Alignment.Center,
        ) {
            if (coverRequest != null) {
                AsyncImage(
                    model = coverRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = SfIcons.HeartFill,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(48.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title.ifBlank { stringResource(R.string.library_liked_music) },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = item.subtitle.ifBlank { stringResource(R.string.library_liked_music_subtitle) }
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentlyAddedGridCard(
    item: ShelfItem,
    isPinned: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val artRequest = remember(context, item.thumbnailUrl) {
        item.thumbnailUrl
            ?.takeIf { it.isNotBlank() }
            ?.artworkAt(RECENT_CARD_ART_PX)
            ?.let { resolvedUrl ->
                ImageRequest.Builder(context)
                    .data(resolvedUrl)
                    .size(RECENT_CARD_COIL_SIZE)
                    .memoryCacheKey(resolvedUrl)
                    .diskCacheKey(resolvedUrl)
                    .build()
            }
    }
    val cardToken = remember(item.browseId) { Any() }
    val openCard = rememberCoverTap(item.browseId, cardToken, onClick)

    Column(
        modifier = modifier.longPressMenuClickable(
            onClick = openCard,
            onLongClick = onLongPress,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CARD_SHAPE)
                .coverSharedElement(item.browseId, CARD_SHAPE, cardToken)
                .thumbnailBorder(CARD_SHAPE)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (artRequest != null) {
                AsyncImage(
                    model = artRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = SfIcons.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isPinned) {
                Icon(
                    imageVector = BitChordIcons.Pin,
                    contentDescription = stringResource(R.string.pinned),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (item.subtitle.isNotBlank()) {
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentlyAddedSkeletonCard(
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            shape = CARD_SHAPE,
        )
        Spacer(Modifier.height(8.dp))
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(14.dp),
            shape = RoundedCornerShape(6.dp),
        )
        Spacer(Modifier.height(6.dp))
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(12.dp),
            shape = RoundedCornerShape(6.dp),
        )
    }
}

private val CATEGORY_ICON_SIZE = 24.dp
private val CATEGORY_ICON_GAP = 16.dp
private val CARD_SHAPE = RoundedCornerShape(14.dp)
private const val RECENT_CARD_ART_PX = 544
private val RECENT_CARD_COIL_SIZE = Size(RECENT_CARD_ART_PX, RECENT_CARD_ART_PX)

private val LIKED_CARD_GRADIENT = Brush.linearGradient(
    colors = listOf(
        Color(0xFFFA243C),
        Color(0xFFD9266A),
        Color(0xFF6B2CF5),
    ),
)
