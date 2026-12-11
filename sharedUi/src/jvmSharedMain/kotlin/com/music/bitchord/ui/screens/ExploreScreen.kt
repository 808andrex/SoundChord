package com.music.bitchord.ui.screens

import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import java.text.Normalizer
import java.util.Locale
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.ui.components.feedSkeleton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: UiState<List<MoodGenreSection>>,
    listState: LazyListState,
    onCategoryClick: (MoodGenre) -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /** The big "Explore" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
) {
    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val columns = moodColumns(maxWidth)
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (showTitle) {
                    item {
                        Text(
                            text = stringResource(Res.string.explore),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            // 14dp under the title, the same gap Library leaves
                            // above its first card (8dp title + 6dp Replay row).
                            modifier = Modifier.padding(
                                start = PAGE_GUTTER,
                                end = PAGE_GUTTER,
                                top = 8.dp,
                                bottom = 14.dp,
                            ),
                        )
                    }
                }
                when (state) {
                    UiState.Loading -> item { ExploreSkeletonRows(columns) }
                    is UiState.Error -> item {
                        MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                    }
                    is UiState.Success -> {
                        // Moods and genres read as one grid; the server's
                        // grouping only decides the order.
                        val rows = state.data.flatMap(MoodGenreSection::items)
                            .distinctBy { it.browseId to it.params }
                            .chunked(columns)
                        items(rows, key = { row -> row.first().let { "${it.browseId}|${it.params}" } }) { row ->
                            MoodGenreRow(row = row, columns = columns, onCategoryClick = onCategoryClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodGenreRow(
    row: List<MoodGenre>,
    columns: Int,
    onCategoryClick: (MoodGenre) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(MOOD_SPACING),
        modifier = Modifier
            .padding(horizontal = PAGE_GUTTER)
            .padding(bottom = MOOD_SPACING),
    ) {
        row.forEach { item ->
            MoodGenreCard(
                item = item,
                onClick = { onCategoryClick(item) },
                modifier = Modifier.weight(1f),
            )
        }
        // Short rows keep their cards the size of a full row's.
        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun MoodGenreCard(
    item: MoodGenre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MoodGenreSleeve(
        item = item,
        modifier = modifier
            .aspectRatio(MOOD_CARD_ASPECT)
            .clip(MOOD_CARD_SHAPE)
            .clickable(onClick = onClick),
    )
}

/**
 * A solid stripe down the left and the category's cover filling the rest,
 * redrawn as a duotone of the stripe's colour so every card reads as one
 * tinted sleeve rather than a photo pasted onto a swatch.
 *
 * Only the artwork: the caller sizes, clips and makes it clickable, which is
 * how the TV app wraps the same sleeve in its own focus treatment.
 */
@Composable
fun MoodGenreSleeve(
    item: MoodGenre,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val tone = remember(item.stripeColor, item.title) { moodTone(item) }
    Box(modifier = modifier.background(tone.stripe)) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(1f - MOOD_STRIPE_FRACTION)
                .background(tone.placeholder),
        ) {
            item.thumbnailUrl?.let { artwork ->
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = tone.duotone,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        // Pale stripes (Energize's cream, Feel good's mint) would swallow
        // white type; a soft shade under the title keeps it legible.
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .24f), .62f to Color.Transparent)),
        )
        Text(
            text = item.title,
            style = titleStyle.copy(
                shadow = Shadow(Color.Black.copy(alpha = .35f), offset = Offset(0f, 1f), blurRadius = 6f),
            ),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

private class MoodTone(val stripe: Color, val placeholder: Color, val duotone: ColorFilter)

private fun moodTone(item: MoodGenre): MoodTone {
    val base = item.stripeColor?.let { Color(it.toInt()) } ?: fallbackMoodColor(item.title)
    // YouTube's palette is already pastel; a touch of black keeps it from
    // glowing against the black page.
    val stripe = lerp(base, Color.Black, .08f)
    val shadow = lerp(base, Color.Black, .68f)
    val highlight = lerp(base, Color.White, .32f)
    return MoodTone(
        stripe = stripe,
        placeholder = lerp(shadow, highlight, .45f),
        duotone = duotone(shadow, highlight),
    )
}

/**
 * Maps each pixel's luminance onto the ramp [shadow] to [highlight]. Offsets
 * are in 0..255, which Compose honours on Skia too (it rescales them).
 */
private fun duotone(shadow: Color, highlight: Color): ColorFilter {
    fun channel(from: Float, to: Float): FloatArray {
        val span = to - from
        return floatArrayOf(span * .299f, span * .587f, span * .114f, 0f, from * 255f)
    }
    return ColorFilter.colorMatrix(
        ColorMatrix(
            channel(shadow.red, highlight.red) +
                channel(shadow.green, highlight.green) +
                channel(shadow.blue, highlight.blue) +
                floatArrayOf(0f, 0f, 0f, 1f, 0f),
        ),
    )
}

/** For a button that came without YouTube's colour: muted, never neon. */
private fun fallbackMoodColor(title: String): Color = when ((title.hashCode() and Int.MAX_VALUE) % 8) {
    0 -> Color(0xFFCC6A55)
    1 -> Color(0xFFC07A92)
    2 -> Color(0xFF9C8AC0)
    3 -> Color(0xFF8090C8)
    4 -> Color(0xFFD0A060)
    5 -> Color(0xFF6A88B0)
    6 -> Color(0xFF7AAED0)
    else -> Color(0xFF86B890)
}

/** Gap between mood cards, in both directions. */
private val MOOD_SPACING = 12.dp

private val MOOD_CARD_SHAPE = RoundedCornerShape(18.dp)

/** Width over height; a two-column phone row lands at about 100dp tall. */
const val MOOD_CARD_ASPECT = 1.72f

/** How much of the card the solid stripe covers before the artwork starts. */
private const val MOOD_STRIPE_FRACTION = .28f

/**
 * The narrowest a mood card is let get before the row drops a column.
 *
 * Pitched so every phone still gets its two (the widest, 448dp, has room for
 * 1.8 of these), while a tablet or a window lays out as many as fit rather
 * than two cards each half a screen wide.
 */
private val MOOD_MIN_CARD_WIDTH = 220.dp

private const val MOOD_MAX_COLUMNS = 6

private fun moodColumns(available: Dp): Int {
    val row = available - PAGE_GUTTER * 2
    return ((row + MOOD_SPACING) / (MOOD_MIN_CARD_WIDTH + MOOD_SPACING)).toInt().coerceIn(2, MOOD_MAX_COLUMNS)
}

@Composable
private fun ExploreSkeletonRows(columns: Int) {
    Column(Modifier.padding(horizontal = PAGE_GUTTER)) {
        repeat(6) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MOOD_SPACING),
                modifier = Modifier.padding(bottom = MOOD_SPACING),
            ) {
                repeat(columns) {
                    ShimmerBox(Modifier.weight(1f).aspectRatio(MOOD_CARD_ASPECT), MOOD_CARD_SHAPE)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodGenrePlaylistsScreen(
    title: String,
    state: UiState<List<HomeShelf>>,
    listState: LazyListState,
    onItemClick: (ShelfItem) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    stripeColor: Long? = null,
    onBack: (() -> Unit)? = null,
) {
    val isMelodicDark = LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.MELODIC_DARK
    val shelves = (state as? UiState.Success)?.data
    val editorialDescription = remember(shelves) {
        shelves?.firstNotNullOfOrNull { shelf ->
            shelf.subtitle.trim().takeIf { it.isNotEmpty() }
        }
    }
    val headerArt = remember(shelves) {
        shelves?.asSequence()
            ?.flatMap { it.items.asSequence() }
            ?.mapNotNull(ShelfItem::thumbnailUrl)
            ?.firstOrNull()
    }
    val categoryTint = remember(stripeColor) { melodicMoodCategoryTint(stripeColor) }
    val categoryBarColor = remember(categoryTint) {
        categoryTint.copy(alpha = 0.40f).compositeOver(Color(0xFF141416))
    }
    val categoryGlowColor = remember(categoryTint) {
        categoryTint.copy(alpha = 0.48f).compositeOver(Color(0xFF141416))
    }

    if (isMelodicDark) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val showCollapsedBar by remember(listState) {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140
            }
        }
        val barProgress by animateFloatAsState(
            targetValue = if (showCollapsedBar) 1f else 0f,
            animationSpec = tween(durationMillis = 200),
            label = "melodic-genre-top-bar",
        )
        val headerGlowAlpha by remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 0f
                else (1f - (listState.firstVisibleItemScrollOffset / 520f)).coerceIn(0f, 1f)
            }
        }
        Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
            MelodicGenreFixedBackdrop(
                artworkUrl = headerArt,
                glowColor = categoryGlowColor,
                height = statusTop + 300.dp,
                alphaProvider = { headerGlowAlpha },
                modifier = Modifier.align(Alignment.TopCenter),
            )
            LazyColumn(
                state = listState,
                overscrollEffect = null,
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = PAGE_GUTTER,
                                end = PAGE_GUTTER,
                                top = statusTop + 56.dp + 8.dp,
                                bottom = 16.dp,
                            ),
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val desc = editorialDescription ?: melodicGenreDescription(title)
                        if (desc.isNotBlank()) {
                            Text(
                                text = desc,
                                color = Color(0xFFA0A0A6),
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
                when (state) {
                    UiState.Loading -> feedSkeleton()
                    is UiState.Error -> item {
                        MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                    }
                    is UiState.Success -> items(state.data, key = { it.title }) { shelf ->
                        Shelf(shelf = shelf, onItemClick = onItemClick)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(categoryBarColor.copy(alpha = barProgress))
                    .statusBarsPadding()
                    .height(56.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = Color(0xFFF2F2F5),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    } else {
                        Spacer(Modifier.width(48.dp))
                    }
                    Text(
                        text = title,
                        color = Color(0xFFF2F2F5).copy(alpha = barProgress),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(48.dp))
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column(Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (editorialDescription != null) {
                    Text(
                        text = editorialDescription,
                        color = Color(0xFFA0A0A6),
                        fontSize = 13.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        when (state) {
            UiState.Loading -> feedSkeleton()
            is UiState.Error -> item {
                MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
            }
            is UiState.Success -> items(state.data, key = { it.title }) { shelf ->
                Shelf(shelf = shelf, onItemClick = onItemClick)
            }
        }
    }
}

private fun melodicMoodCategoryTint(stripeColor: Long?): Color {
    val argb = stripeColor?.toInt() ?: return Color(0xFF3A3A44)
    val red = (argb shr 16) and 0xFF
    val green = (argb shr 8) and 0xFF
    val blue = argb and 0xFF
    if (red == 0 && green == 0 && blue == 0) return Color(0xFF3A3A44)
    fun lift(channel: Int) = (channel + (170 - channel) * 0.45f).toInt().coerceIn(40, 220)
    return Color(lift(red), lift(green), lift(blue))
}

@Composable
private fun MelodicGenreFixedBackdrop(
    artworkUrl: String?,
    glowColor: Color,
    height: Dp,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .graphicsLayer { alpha = alphaProvider() },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to glowColor,
                        0.68f to glowColor.copy(alpha = 0.35f),
                        1f to Color.Black,
                    ),
                ),
        )
        if (artworkUrl != null) {
            AsyncImage(
                model = artworkUrl.artworkAt(512),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = 0.32f
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            renderEffect = android.graphics.RenderEffect
                                .createBlurEffect(60f, 60f, android.graphics.Shader.TileMode.CLAMP)
                                .asComposeRenderEffect()
                        }
                    },
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black,
                        ),
                    ),
            )
        }
    }
}

private val MelodicGenreDescriptions: Map<String, String> = mapOf(
    "chill" to "Low-tempo, low-pressure listening — downtempo electronica, soft indie, quiet soul and lo-fi beats. The idea grew out of 90s club chill-out rooms, where DJs kept a second, slower room running beside the dancefloor, and it has been shorthand for unhurried music ever since.",
    "commute" to "Music built for the trip in between: steady tempos, strong hooks and songs that survive traffic noise and a pair of cheap earbuds. Leans on pop, hip-hop and familiar catalogue rather than anything that needs close attention.",
    "energize" to "High-tempo, high-drive tracks for when you need lifting — dance, pop-punk, big-room electronic and up-tempo hip-hop. Chosen for momentum: fast tempos, bright production and choruses that arrive early.",
    "feel good" to "Warm, major-key, unironically happy music, drawn from soul, funk, disco and bright pop across every decade. Less about a genre than about a guarantee — nothing here is going to bring the mood down.",
    "focus" to "Music engineered to stay in the background: ambient, modern classical, instrumental hip-hop and minimal electronica. Largely wordless on purpose, since lyrics compete with reading and writing for the same part of your attention.",
    "gaming" to "Long-session listening for play — electronic, synthwave, metal, phonk and orchestral game scores. Built to hold up over hours without either dropping the intensity or demanding you follow it.",
    "party" to "Dancefloor music: house, hip-hop, Latin, Afrobeats and pop that everyone already knows the words to. Sequenced for a room rather than for headphones — familiar, loud and relentless.",
    "romance" to "Slow songs about wanting someone, from classic soul and quiet storm through to contemporary R&B and singer-songwriter ballads. The lineage runs from 50s doo-wop and Motown straight into modern bedroom pop.",
    "sad" to "Music for sitting with it rather than shaking it off — ballads, breakup songs, slowcore, torch songs and melancholy indie. Minor keys, slow tempos and lyrics that do not resolve.",
    "sleep" to "Quiet, slow and mostly beatless: ambient drones, piano, soft strings and nature-adjacent textures. Descends from Brian Eno's Music for Airports (1978) and the idea that music can be as ignorable as it is interesting.",
    "workout" to "Tempo-driven music for training — typically 120–150 BPM, where most people's running cadence sits. Hip-hop, EDM, hard rock and drill, picked for a steady pulse and a constant push.",
    "african" to "The music of a continent, not a single sound: Afrobeats from Lagos and Accra, amapiano from South Africa, highlife, soukous, and Afrobeat proper — the horn-driven, politically charged style Fela Kuti built in 1970s Nigeria.",
    "arabic" to "From the orchestral tarab of Umm Kulthum and Abdel Halim Hafez to modern Khaleeji pop and Egyptian mahraganat. Built on maqam — a modal system with intervals smaller than the Western semitone, which is why it can sound unplaceable at first.",
    "blues" to "Born in the Mississippi Delta around 1900 out of work songs, field hollers and spirituals. Its twelve-bar form, blue notes and call-and-response are the direct foundation of jazz, R&B, rock and roll and almost everything after.",
    "bollywood & indian" to "Film music as the mainstream: playback singers, huge arrangements and songs written for the screen, alongside classical Hindustani and Carnatic traditions, bhangra, and independent Indian pop.",
    "country" to "American vernacular music out of the rural South, tracing to 1920s string bands and the 1927 Bristol sessions that recorded Jimmie Rodgers and the Carter Family. Narrative lyrics, plain language, and a straight line from honky-tonk to today's stadium country.",
    "dance & electronic" to "Music made from machines for rooms full of people — Chicago house and Detroit techno in the 80s, then rave, trance, garage, dubstep and everything the festival circuit has produced since.",
    "decades" to "The catalogue by era. Each decade collects what actually charted and what outlasted it — useful both as nostalgia and as a way of hearing how quickly the mainstream moves.",
    "family" to "Music for listening together with children in the room: soundtracks, sing-alongs and pop chosen for being genuinely all-ages rather than merely inoffensive.",
    "folk & acoustic" to "Songs carried by voice and unamplified instruments, from traditional ballads through the 60s revival — Dylan, Baez, Nick Drake — to contemporary singer-songwriters. Words first, arrangement second.",
    "hip hop" to "From block parties in the 1970s Bronx, where DJ Kool Herc looped the breaks off funk records, into the dominant popular music on earth. Four elements — MCing, DJing, breaking and graffiti — of which the first two became the record industry.",
    "indie & alternative" to "What sat outside the majors, then became its own mainstream: post-punk, college rock, 90s alternative, and the 2000s indie wave. Defined originally by who released it, and later by a sound.",
    "j-pop" to "Japanese popular music as a self-contained ecosystem — idol groups, anime and drama tie-ins, city pop's 80s revival, and a domestic market big enough that it has never needed to sound like anywhere else.",
    "jazz" to "New Orleans, early 1900s: blues and ragtime meeting brass-band instrumentation. Improvisation is the point, and the tradition runs through swing, bebop, modal, free and fusion without ever settling.",
    "k-pop" to "South Korean pop built on an intensive training and A&R system, fusing Western pop, hip-hop and R&B with heavy choreography and visual production. A global export industry since roughly 2010.",
    "latin" to "Reggaeton, salsa, bachata, cumbia, regional Mexican and Latin pop — Caribbean, South American and Mexican traditions that now sit permanently in the global charts.",
    "metal" to "Heavier, louder and faster than the blues rock it came from: Black Sabbath in 1970 downtuning into something genuinely menacing, then splintering into thrash, death, black, doom and metalcore.",
    "pop" to "Whatever the mainstream currently is. Defined by intent rather than instruments — written for maximum reach, built on hooks, and constantly absorbing whatever is working in other genres.",
    "r&b & soul" to "Rhythm and blues out of the 1940s, then soul as gospel technique applied to secular songs — Motown, Stax, Philadelphia. Contemporary R&B keeps the vocal tradition over slower, more electronic production.",
    "reggae" to "Jamaica, late 1960s: ska and rocksteady slowed down, the emphasis moved to the offbeat, the bass pushed to the front. Also the birthplace of dub, and through it, of remix culture itself.",
    "rock" to "The electric guitar as the centre of popular music, from 50s rock and roll through the British Invasion, hard rock, punk, and alternative. Broad enough to be almost meaningless and specific enough to be unmistakable.",
    "soundtracks & musicals" to "Music written to serve something else — film scores, stage musicals and game soundtracks. Composed to picture and to plot, which is why it works differently on its own.",
)

private val MelodicGenreAliases: Map<String, String> = mapOf(
    "r&b y soul" to "r&b & soul",
    "r&b" to "r&b & soul",
    "dance y electronica" to "dance & electronic",
    "electronica" to "dance & electronic",
    "hip-hop" to "hip hop",
    "urbano" to "latin",
    "pop latino" to "latin",
    "latino" to "latin",
    "rock en espanol" to "rock",
    "indie y alternativo" to "indie & alternative",
    "folk y acustica" to "folk & acoustic",
    "bandas sonoras y musicales" to "soundtracks & musicals",
    "decadas" to "decades",
    "familia" to "family",
    "fiesta" to "party",
    "entrenamiento" to "workout",
    "concentracion" to "focus",
    "dormir" to "sleep",
    "para sentirte bien" to "feel good",
    "energia" to "energize",
    "triste" to "sad",
    "en el camino" to "commute",
    "videojuegos" to "gaming",
)

private fun melodicGenreDescription(title: String): String {
    if (title.isBlank()) return ""
    val key = Normalizer.normalize(title.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace("&amp;", "&")
        .replace("-", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    val resolvedKey = MelodicGenreAliases[key] ?: key
    MelodicGenreDescriptions[resolvedKey]?.let { return it }
    MelodicGenreDescriptions.entries
        .firstOrNull { (candidate, _) -> resolvedKey.startsWith(candidate) || candidate.startsWith(resolvedKey) }
        ?.let { return it.value }
    return "Featured playlists, albums and artists in $title."
}
