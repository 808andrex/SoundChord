package com.music.bitchord.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.PlaylistCoverChoice
import com.music.bitchord.data.PlaylistCoverEngine
import com.music.bitchord.data.PlaylistCoverGenerator
import com.music.bitchord.data.PlaylistCoverStyle
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

private const val PreviewPixels = 480
private const val TitleSettleMs = 250L

/**
 * Horizontal cover picker carousel for creating and editing playlists (Ticket #54).
 *
 * Page 0 lets the user pick a custom gallery image (showing any existing image).
 * Pages 1–4 preview the four editorial styles ([PlaylistCoverStyle]) rendered live
 * from the typed title and the playlist's top song artwork (or a deterministic seed).
 *
 * When [keepAllowed] is true (editing an existing playlist), [onChoice] emits `null`
 * until the user scrolls the carousel or picks a photo, preventing accidental overwrites.
 */
@Composable
internal fun PlaylistCoverCarousel(
    title: String,
    seed: String,
    artworkUrl: String?,
    startPage: Int,
    existingImage: String?,
    keepAllowed: Boolean,
    onChoice: (PlaylistCoverChoice?) -> Unit,
    onPickedPhoto: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val styles = PlaylistCoverStyle.entries
    val imagePage = 0
    val pageCount = styles.size + 1
    val initialPage = startPage.coerceIn(0, pageCount - 1)

    val scope = rememberCoroutineScope()
    var picked by remember(seed) { mutableStateOf<Uri?>(null) }
    val currentOnPickedPhoto by rememberUpdatedState(onPickedPhoto)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            picked = uri
            currentOnPickedPhoto?.invoke()
        }
    }
    val pickImage: () -> Unit = {
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val pagerState = rememberPagerState(initialPage = initialPage) { pageCount }
    LaunchedEffect(picked) {
        if (picked != null) pagerState.animateScrollToPage(imagePage)
    }

    var touched by remember(seed, keepAllowed) { mutableStateOf(!keepAllowed) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.first { it }
        touched = true
    }

    val currentOnChoice by rememberUpdatedState(onChoice)
    LaunchedEffect(pagerState) {
        snapshotFlow { Triple(pagerState.settledPage, picked, touched) }.collect { (page, uri, hasTouched) ->
            currentOnChoice(
                when {
                    !hasTouched && uri == null -> null
                    page != imagePage -> PlaylistCoverChoice.Generated(styles[page - 1])
                    uri != null -> PlaylistCoverChoice.Picked(uri)
                    else -> null
                }
            )
        }
    }

    val covers by rememberStyleCovers(title = title, seed = seed, artworkUrl = artworkUrl)
    val dotColor = MaterialTheme.colorScheme.onBackground

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val card = (maxWidth * 0.56f).coerceIn(148.dp, 224.dp)
            HorizontalPager(
                state = pagerState,
                pageSize = PageSize.Fixed(card),
                pageSpacing = 14.dp,
                contentPadding = PaddingValues(horizontal = ((maxWidth - card) / 2).coerceAtLeast(0.dp)),
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                CoverCard(
                    page = page,
                    size = card,
                    pagerState = pagerState,
                    cover = styles.getOrNull(page - 1)?.let { covers[it] },
                    pickedImage = picked,
                    existingImage = existingImage,
                    onClick = {
                        when {
                            pagerState.currentPage != page ->
                                scope.launch { pagerState.animateScrollToPage(page) }
                            page == imagePage -> pickImage()
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pageCount) { index ->
                val alpha by animateFloatAsState(
                    targetValue = if (index == pagerState.currentPage) 1f else 0.28f,
                    animationSpec = tween(200),
                    label = "coverDot",
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = alpha)),
                )
            }
        }
    }
}

@Composable
private fun CoverCard(
    page: Int,
    size: Dp,
    pagerState: PagerState,
    cover: ImageBitmap?,
    pickedImage: Uri?,
    existingImage: String?,
    onClick: () -> Unit,
) {
    val isImageCard = page == 0
    val visualConfig = LocalSoundChordVisualConfig.current
    val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
    val cardShape = remember { RoundedCornerShape(26.dp) }

    val baseSurfaceModifier = if (isImageCard && isLiquidGlass) {
        Modifier.liquidGlassControlSurface(
            shape = cardShape,
            preset = OpticalLensPreset.MENU_PANEL,
            useLightOnDarkVeil = visualConfig.darkTheme,
            darkFillAlpha = 0.42f,
            lightFillAlpha = 0.70f,
            editorialFallbackColor = MaterialTheme.colorScheme.surfaceVariant,
            editorialBorderColor = Color.Transparent,
        )
    } else {
        Modifier
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    }

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                val distance = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                    .absoluteValue
                    .coerceIn(0f, 1f)
                val scale = 1f - 0.08f * distance
                scaleX = scale
                scaleY = scale
                alpha = 1f - 0.4f * distance
            }
            .then(baseSurfaceModifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        if (!isImageCard) {
            if (cover != null) {
                Image(
                    bitmap = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            val model = pickedImage ?: existingImage
            if (model != null) {
                AsyncImage(
                    model = model,
                    contentDescription = stringResource(R.string.playlist_cover_change),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(size * 0.30f)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = if (model != null) 0.48f else 0.58f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = stringResource(R.string.playlist_cover_add),
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.14f),
                )
            }
        }
    }
}

@Composable
private fun rememberStyleCovers(
    title: String,
    seed: String,
    artworkUrl: String?,
): State<Map<PlaylistCoverStyle, ImageBitmap>> {
    val context = LocalContext.current.applicationContext

    var settledTitle by remember { mutableStateOf(title) }
    LaunchedEffect(title) {
        delay(TitleSettleMs)
        settledTitle = title
    }

    val artwork = produceState<Bitmap?>(initialValue = null, artworkUrl) {
        value = PlaylistCoverEngine.loadArtwork(context, artworkUrl)
    }

    return produceState(
        initialValue = emptyMap<PlaylistCoverStyle, ImageBitmap>(),
        settledTitle,
        seed,
        artwork.value,
    ) {
        val loaded = artwork.value
        value = withContext(Dispatchers.Default) {
            val palette = PlaylistCoverEngine.paletteFor(loaded, seed)
            PlaylistCoverStyle.entries.associateWith { style ->
                PlaylistCoverGenerator.render(style, settledTitle, palette, loaded, PreviewPixels).asImageBitmap()
            }
        }
    }
}
