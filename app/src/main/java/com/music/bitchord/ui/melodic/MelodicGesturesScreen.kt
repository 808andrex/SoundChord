package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.SwipeAction
import com.music.bitchord.ui.components.IosSwitch
import kotlinx.coroutines.delay

private val GestureBg = Color(0xFF0D0D0D)
private val GestureCardBg = Color(0xFF1A1A1A)
private val GestureRowBg = Color(0xFF232327)
private val GestureBorder = Color.White.copy(alpha = 0.08f)

/**
 * Gesture settings screen modeled after Mochy-Music's `Gesto` page.
 * Works identically across both Melodic Dark and Liquid Glass.
 */
@Composable
fun MelodicGesturesScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val swipeRight by AppSettings.swipeRightAction.collectAsStateWithLifecycle()
    val swipeLeft by AppSettings.swipeLeftAction.collectAsStateWithLifecycle()
    val palette = rememberMelodicSettingsPalette()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.cardBg)
                .border(1.dp, palette.border, CircleShape)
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

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.melodic_gestures_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        MelodicSwipeGestureCard(
            title = stringResource(R.string.melodic_gestures_swipe_right),
            subtitle = stringResource(R.string.melodic_gestures_swipe_right_desc),
            toRight = true,
            selected = swipeRight,
            onSelect = AppSettings::setSwipeRightAction,
        )

        Spacer(Modifier.height(14.dp))

        MelodicSwipeGestureCard(
            title = stringResource(R.string.melodic_gestures_swipe_left),
            subtitle = stringResource(R.string.melodic_gestures_swipe_left_desc),
            toRight = false,
            selected = swipeLeft,
            onSelect = AppSettings::setSwipeLeftAction,
        )

        Spacer(Modifier.height(14.dp))

        MelodicPlayerGesturesCard()
    }
}

@Composable
private fun MelodicSwipeGestureCard(
    title: String,
    subtitle: String,
    toRight: Boolean,
    selected: SwipeAction,
    onSelect: (SwipeAction) -> Unit,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val haptic = LocalHapticFeedback.current
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val palette = rememberMelodicSettingsPalette()
    val chevronRotation by animateFloatAsState(
        targetValue = if (pickerOpen) 180f else 0f,
        animationSpec = tween(240),
        label = "swipeActionChevron",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(vertical = 20.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = palette.textSecondary,
            )
        }

        Spacer(Modifier.height(18.dp))

        MelodicSwipePreview(
            action = selected,
            toRight = toRight,
        )

        Spacer(Modifier.height(18.dp))

        // Dropdown trigger pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.rowBg)
                .clickable { pickerOpen = !pickerOpen }
                .padding(horizontal = 14.dp),
        ) {
            MelodicSwipeActionBadge(action = selected)
            Spacer(Modifier.width(12.dp))
            Crossfade(
                targetState = selected,
                animationSpec = tween(180),
                modifier = Modifier.weight(1f),
                label = "swipeActionLabel",
            ) { shown ->
                Text(
                    text = shown.label(),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }

        AnimatedVisibility(
            visible = pickerOpen,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(140)),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 12.dp),
            ) {
                SwipeAction.entries.forEach { option ->
                    val active = option == selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (active) palette.pillSelectedBg
                                else palette.pillUnselectedBg,
                            )
                            .clickable {
                                if (!active) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(option)
                                }
                                pickerOpen = false
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        MelodicSwipeActionBadge(action = option)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = option.label(),
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = palette.textPrimary.copy(alpha = if (active) 1f else 0.78f),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f),
                        )
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicSwipePreview(
    action: SwipeAction,
    toRight: Boolean,
) {
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    var rowWidthPx by remember { mutableStateOf(0f) }
    val travelPx = remember(rowWidthPx, density) {
        if (rowWidthPx <= 0f) with(density) { 120.dp.toPx() }
        else (rowWidthPx * 0.42f).coerceIn(with(density) { 105.dp.toPx() }, with(density) { 155.dp.toPx() })
    }

    LaunchedEffect(action, toRight) {
        progress.snapTo(0f)
        if (action == SwipeAction.NONE) return@LaunchedEffect
        delay(280)
        while (true) {
            progress.animateTo(1f, tween(durationMillis = 750, easing = FastOutSlowInEasing))
            delay(1100)
            progress.animateTo(0f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
            delay(650)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clipToBounds()
            .onSizeChanged { rowWidthPx = it.width.toFloat() },
    ) {
        // Revealed pill behind the sliding row
        if (action != SwipeAction.NONE) {
            val pillTint = action.color()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (toRight) Arrangement.Start else Arrangement.End,
                modifier = Modifier
                    .fillMaxSize()
                    .background(pillTint.copy(alpha = 0.22f * progress.value))
                    .padding(horizontal = 18.dp),
            ) {
                if (toRight) {
                    MelodicPreviewPill(action = action, alpha = progress.value)
                } else {
                    MelodicPreviewPill(action = action, alpha = progress.value)
                }
            }
        }

        // Sample song row sliding horizontally
        val previewPalette = rememberMelodicSettingsPalette()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val dir = if (toRight) 1f else -1f
                    translationX = dir * travelPx * progress.value
                }
                .background(previewPalette.cardBg)
                .padding(horizontal = 18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(previewPalette.rowBg),
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(previewPalette.textPrimary.copy(alpha = 0.72f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.38f)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(previewPalette.textPrimary.copy(alpha = 0.28f)),
                )
            }
        }
    }
}

@Composable
private fun MelodicPreviewPill(
    action: SwipeAction,
    alpha: Float,
) {
    val color = action.color()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
            .clip(CircleShape)
            .background(color)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Icon(
            imageVector = action.icon(),
            contentDescription = null,
            tint = Color.Black,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = action.label(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.Black,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MelodicSwipeActionBadge(action: SwipeAction) {
    val tint = action.color()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.22f)),
    ) {
        Icon(
            imageVector = action.icon(),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun MelodicPlayerGesturesCard() {
    val swipeDownAnywhere by AppSettings.playerSwipeDownAnywhereToDismiss.collectAsStateWithLifecycle()
    val dragToOpen by AppSettings.playerDragToOpen.collectAsStateWithLifecycle()
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 20.dp),
    ) {
        Text(
            text = stringResource(R.string.melodic_gestures_player),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.melodic_gestures_player_desc),
            fontSize = 13.sp,
            color = palette.textSecondary,
        )

        Spacer(Modifier.height(16.dp))

        MelodicGestureToggleRow(
            title = stringResource(R.string.melodic_gestures_swipe_down_anywhere),
            checked = swipeDownAnywhere,
            onCheckedChange = AppSettings::setPlayerSwipeDownAnywhereToDismiss,
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            thickness = 0.75.dp,
            color = palette.border,
        )

        MelodicGestureToggleRow(
            title = stringResource(R.string.melodic_gestures_drag_to_open),
            checked = dragToOpen,
            onCheckedChange = AppSettings::setPlayerDragToOpen,
        )
    }
}

@Composable
private fun MelodicGestureToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

private fun SwipeAction.color(): Color = when (this) {
    SwipeAction.NONE -> Color(0xFF8E8E93)
    SwipeAction.ADD_TO_LIBRARY -> Color(0xFFBF5AF2)
    SwipeAction.PLAY_NEXT -> Color(0xFF0A84FF)
    SwipeAction.ADD_TO_QUEUE -> Color(0xFF30D158)
}

private fun SwipeAction.icon(): ImageVector = when (this) {
    SwipeAction.NONE -> Icons.Rounded.Block
    SwipeAction.ADD_TO_LIBRARY -> Icons.Rounded.Favorite
    SwipeAction.PLAY_NEXT -> Icons.AutoMirrored.Rounded.PlaylistPlay
    SwipeAction.ADD_TO_QUEUE -> Icons.AutoMirrored.Rounded.PlaylistAdd
}

@Composable
private fun SwipeAction.label(): String = stringResource(
    when (this) {
        SwipeAction.NONE -> R.string.melodic_gestures_action_none
        SwipeAction.ADD_TO_LIBRARY -> R.string.melodic_gestures_action_add_to_library
        SwipeAction.PLAY_NEXT -> R.string.melodic_gestures_action_play_next
        SwipeAction.ADD_TO_QUEUE -> R.string.melodic_gestures_action_add_to_queue
    },
)
