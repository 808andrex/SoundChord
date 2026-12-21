package com.music.bitchord.ui.melodic

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import android.view.WindowManager
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs

private val SheetBackground = Color(0xFF121214)
private val ActionCardBackground = Color(0xFF1C1C1F)
private val MenuEasing = CubicBezierEasing(0.57f, 0.53f, 0f, 1f)
private const val MenuAnimMillis = 440
private const val InitialDetentFraction = 0.67f
private const val FlingThresholdDp = 1000f
private const val FastDismissThresholdDp = 1800f
private const val DismissDragPastRestDp = 48f

/** Modal action sheet used only by the Melodic Dark visual style. */
@Composable
fun MelodicActionBottomSheet(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    liked: Boolean,
    showLikeButton: Boolean = true,
    onToggleLike: () -> Unit,
    featuredActions: List<MelodicFeaturedAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            val view = LocalView.current
            androidx.compose.runtime.SideEffect {
                val window = (view.parent as? DialogWindowProvider)?.window
                window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window?.setDimAmount(0f)
            }
            val density = LocalDensity.current
            val scope = rememberCoroutineScope()
            val fullHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val restingOffsetPx = remember(fullHeightPx) {
                (fullHeightPx - fullHeightPx * InitialDetentFraction).coerceIn(0f, fullHeightPx)
            }
            val flingThresholdPx = with(density) { FlingThresholdDp.dp.toPx() }
            val fastDismissThresholdPx = with(density) { FastDismissThresholdDp.dp.toPx() }
            val dismissDragPastRestPx = with(density) { DismissDragPastRestDp.dp.toPx() }

            val offsetAnim = remember { Animatable(fullHeightPx) }
            var dragVelocityY by remember { mutableFloatStateOf(0f) }

            fun settleWithVelocity(velocityY: Float) {
                val current = offsetAnim.value
                val target = when {
                    velocityY > flingThresholdPx ->
                        if (current > restingOffsetPx + dismissDragPastRestPx ||
                            (velocityY > fastDismissThresholdPx && current >= restingOffsetPx * 0.9f)
                        ) {
                            fullHeightPx
                        } else {
                            restingOffsetPx
                        }
                    velocityY < -flingThresholdPx -> 0f
                    else -> listOf(0f, restingOffsetPx, fullHeightPx).minBy { abs(it - current) }
                }
                val isDismiss = target >= fullHeightPx - 1f
                val duration = if (isDismiss) {
                    (((fullHeightPx - current).coerceAtLeast(0f) / fullHeightPx) * MenuAnimMillis)
                        .toInt().coerceIn(80, 260)
                } else {
                    MenuAnimMillis
                }
                scope.launch {
                    offsetAnim.animateTo(
                        targetValue = target,
                        animationSpec = tween(duration, easing = MenuEasing),
                    )
                    if (isDismiss) {
                        onDismiss()
                    }
                }
            }

            fun animateDismiss() {
                val current = offsetAnim.value
                val duration = (((fullHeightPx - current).coerceAtLeast(0f) / fullHeightPx) * MenuAnimMillis)
                    .toInt().coerceIn(80, 260)
                scope.launch {
                    offsetAnim.animateTo(
                        targetValue = fullHeightPx,
                        animationSpec = tween(duration, easing = MenuEasing),
                    )
                    onDismiss()
                }
            }

            LaunchedEffect(restingOffsetPx) {
                offsetAnim.animateTo(
                    targetValue = restingOffsetPx,
                    animationSpec = tween(MenuAnimMillis, easing = MenuEasing),
                )
            }

            BackHandler { animateDismiss() }

            val nestedScrollConnection = remember(fullHeightPx, restingOffsetPx) {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (available.y < 0f && offsetAnim.value > 0f) {
                            val take = (-available.y).coerceAtMost(offsetAnim.value)
                            scope.launch { offsetAnim.snapTo((offsetAnim.value - take).coerceAtLeast(0f)) }
                            return Offset(0f, -take)
                        }
                        return Offset.Zero
                    }

                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        if (available.y > 0f) {
                            scope.launch {
                                offsetAnim.snapTo((offsetAnim.value + available.y).coerceAtMost(fullHeightPx))
                            }
                            return available
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        if (offsetAnim.value > 0f) {
                            settleWithVelocity(available.y)
                            return available
                        }
                        return Velocity.Zero
                    }
                }
            }

            val scrimAlpha = (1f - (offsetAnim.value / fullHeightPx)).coerceIn(0f, 1f) * 0.56f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::animateDismiss,
                    ),
            )

            Column(
                modifier = modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxSize()
                    .graphicsLayer { translationY = offsetAnim.value }
                    .graphicsLayer {
                        val scale = if (stacked) 0.93f else 1f
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(SheetBackground)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .nestedScroll(nestedScrollConnection)
                    .navigationBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(fullHeightPx, restingOffsetPx) {
                            detectVerticalDragGestures(
                                onDragStart = { dragVelocityY = 0f },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragVelocityY = dragAmount * 60f
                                    scope.launch {
                                        offsetAnim.snapTo((offsetAnim.value + dragAmount).coerceIn(0f, fullHeightPx))
                                    }
                                },
                                onDragEnd = { settleWithVelocity(dragVelocityY) },
                                onDragCancel = { settleWithVelocity(0f) },
                            )
                        }
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 12.dp)
                            .size(width = 40.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.25f)),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                            Text(
                                title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                subtitle,
                                color = Color(0xFF9E9EA4),
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (showLikeButton) {
                            androidx.compose.material3.IconButton(onClick = onToggleLike) {
                                Icon(
                                    imageVector = if (liked) MelodicMenuIcons.HeartFilled else MelodicMenuIcons.HeartOutline,
                                    contentDescription = null,
                                    tint = if (liked) androidx.compose.material3.MaterialTheme.colorScheme.primary else Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                    if (featuredActions.isNotEmpty()) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            featuredActions.chunked(2).forEach { rowActions ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    rowActions.forEach { action ->
                                        Column(
                                            Modifier.weight(1f).height(94.dp).clip(RoundedCornerShape(18.dp))
                                                .background(ActionCardBackground)
                                                .clickable(onClick = action.onClick),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Icon(
                                                action.icon,
                                                null,
                                                tint = Color.White,
                                                modifier = Modifier.padding(start = 24.dp, top = 22.dp).size(24.dp),
                                            )
                                            Text(
                                                action.label,
                                                color = Color.White,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(start = 16.dp, end = 12.dp, bottom = 16.dp),
                                            )
                                        }
                                    }
                                    if (rowActions.size == 1) {
                                        Box(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 14.dp, bottom = 24.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
            }
            if (stacked) {
                Box(
                    Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.38f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                )
            }
        }
    }
}

data class MelodicFeaturedAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** Exact 24dp line icons used exclusively in Melodic Dark's 3-dots song action sheet. */
internal object MelodicMenuIcons {
    private val stroke = SolidColor(Color.White)

    private fun lineIcon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = null,
                    stroke = stroke,
                    strokeLineWidth = 1.5f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Download: ImageVector by lazy {
        lineIcon(
            "melodic_menu_download",
            "M22 12C22 17.5228 17.5228 22 12 22C6.47715 22 2 17.5228 2 12C2 6.47715 6.47715 2 12 2C17.5228 2 22 6.47715 22 12Z",
            "M16 12.5C16 12.5 13.054 16.4999 12 16.4999C10.9459 16.4999 8 12.4999 8 12.4999M12 15.9999V7.49994",
        )
    }

    val Share: ImageVector by lazy {
        lineIcon(
            "melodic_menu_share",
            "M8 7C8 7 10.1958 4.28386 11.4044 3.23889C11.5987 3.0709 11.8169 2.99152 12.0337 3.00072C12.2282 3.00897 12.4215 3.08844 12.5958 3.23912C13.8041 4.28428 16 7 16 7M12.0337 4L12.0337 15",
            "M8 11C6.59987 11 5.8998 11 5.36502 11.2725C4.89462 11.5122 4.51217 11.8946 4.27248 12.365C4 12.8998 4 13.5999 4 15V16C4 18.357 4 19.5355 4.73223 20.2678C5.46447 21 6.64298 21 9 21H15C17.357 21 18.5355 21 19.2678 20.2678C20 19.5355 20 18.357 20 16V15C20 13.5999 20 12.8998 19.7275 12.365C19.4878 11.8946 19.1054 11.5122 18.635 11.2725C18.1002 11 17.4001 11 16 11",
        )
    }

    val HeartOutline: ImageVector by lazy {
        lineIcon(
            "melodic_album_heart_outline",
            "M2 8.69444C2 13.0348 7.58942 17.858 10.4107 19.9677C11.3601 20.6776 12.6399 20.6776 13.5893 19.9677C16.4106 17.858 22 13.0348 22 8.69444C22 5.82563 19.8947 3.5 17 3.5C15.5 3.5 14 4 12 6C10 4 8.5 3.5 7 3.5C4.10526 3.5 2 5.82563 2 8.69444Z",
        )
    }

    val HeartFilled: ImageVector by lazy {
        ImageVector.Builder("melodic_album_heart_filled", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M2 8.69444C2 13.0348 7.58942 17.858 10.4107 19.9677C11.3601 20.6776 12.6399 20.6776 13.5893 19.9677C16.4106 17.858 22 13.0348 22 8.69444C22 5.82563 19.8947 3.5 17 3.5C15.5 3.5 14 4 12 6C10 4 8.5 3.5 7 3.5C4.10526 3.5 2 5.82563 2 8.69444Z"),
                fill = SolidColor(Color.White),
                stroke = stroke,
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val Trash: ImageVector by lazy {
        lineIcon(
            "melodic_menu_trash",
            "M18.8516 16.3743L19.5 6H4.5L5.14839 16.3743C5.315 19.0401 5.39831 20.373 6.26426 21.1865C7.13021 22 8.46571 22 11.1367 22H12.8633C15.5343 22 16.8698 22 17.7357 21.1865C18.6017 20.373 18.685 19.0401 18.8516 16.3743Z",
            "M16 6H21M16 6L15.3778 4.34082C15.0007 3.33524 14.8122 2.83245 14.4402 2.50292C14.3213 2.39765 14.1904 2.3069 14.0501 2.2326C13.6109 2 13.074 2 12 2C10.926 2 10.3891 2 9.9499 2.2326C9.8096 2.3069 9.67865 2.39765 9.55982 2.50292C9.18783 2.83245 8.99928 3.33524 8.62219 4.34082L8 6M16 6H8M3 6H8",
        )
    }

    val Info: ImageVector by lazy {
        lineIcon(
            "melodic_menu_info",
            "M2 12A10 10 0 1 0 22 12A10 10 0 1 0 2 12",
            "M12 16V12",
            "M12.125 8.25H12M12.25 8.25C12.25 8.11193 12.1381 8 12 8C11.8619 8 11.75 8.11193 11.75 8.25C11.75 8.38807 11.8619 8.5 12 8.5C12.1381 8.5 12.25 8.38807 12.25 8.25Z",
        )
    }

    val Connect: ImageVector by lazy {
        lineIcon(
            "melodic_menu_connect",
            "M3.5 10C3.5 6.22876 3.5 4.34315 4.7448 3.17157C5.98959 2 7.99306 2 12 2C16.0069 2 18.0104 2 19.2552 3.17157C20.5 4.34315 20.5 6.22876 20.5 10V14C20.5 17.7712 20.5 19.6569 19.2552 20.8284C18.0104 22 16.0069 22 12 22C7.99306 22 5.98959 22 4.7448 20.8284C3.5 19.6569 3.5 17.7712 3.5 14V10Z",
            "M12 11A3.5 3.5 0 1 0 12 18A3.5 3.5 0 1 0 12 11Z",
            "M10 6H14",
        )
    }

    val Artist: ImageVector by lazy {
        ImageVector.Builder("melodic_menu_artist", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M19.7836 10.5355C17.831 12.4882 14.6651 12.4882 12.7125 10.5355C10.7599 8.58291 10.7599 5.41709 12.7125 3.46447C14.6651 1.51184 17.831 1.51184 19.7836 3.46447C21.7362 5.41709 21.7362 8.58291 19.7836 10.5355Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Miter,
            )
            addPath(
                pathData = addPathNodes("M11.2538 8L4.83517 15.3889C4.75179 15.4848 4.7101 15.5328 4.67652 15.5761C4.08338 16.3395 4.12122 17.4179 4.76642 18.1379C4.80295 18.1786 4.8479 18.2236 4.9378 18.3135C5.02765 18.4033 5.0726 18.4483 5.11335 18.4848C5.83313 19.1298 6.91119 19.1679 7.67463 18.5751C7.71785 18.5416 7.76584 18.4999 7.86182 18.4166L15.2538 12"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M4.80431 18.5L4.71852 18.5858C3.26547 20.0388 2.53894 20.7654 2.79464 21.3827C3.05034 22 4.07781 22 6.13274 22H13.3043"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val AddToPlaylist: ImageVector by lazy {
        lineIcon(
            "melodic_menu_add_to_playlist",
            "M3 5H17",
            "M3 12H11",
            "M15 12.0009H21M17.995 15.0059L17.995 9.00586",
            "M3 19H17",
        )
    }

    val PlayNext: ImageVector by lazy {
        lineIcon(
            "melodic_menu_play_next",
            "M3 6H9",
            "M16 9C16 9 13 6.79053 13 5.99998C13 5.20942 16 3 16 3M14 6L15 6C17.8284 5.99999 19.2426 5.99998 20.1213 6.87866C21 7.75734 21 9.17156 21 12V21",
            "M3 13H16",
            "M3 20H16",
        )
    }

    val AddToQueue: ImageVector by lazy {
        lineIcon(
            "melodic_menu_add_to_queue",
            "M2 3L20 3",
            "M2 10L15 10",
            "M2 17L9 17",
            "M18.25 19C18.25 20.6569 16.8509 22 15.125 22C13.3991 22 12 20.6569 12 19C12 17.3431 13.3991 16 15.125 16C16.8509 16 18.25 17.3431 18.25 19ZM18.25 19V10C18.6667 10.6 19 13.12 22 13.6",
        )
    }

    val Timer: ImageVector by lazy {
        lineIcon(
            "melodic_menu_timer",
            "M8.37574 3C8.16183 3.07993 7.95146 3.16712 7.74492 3.26126M20.7177 16.3011C20.8199 16.0799 20.9141 15.8542 21 15.6245M18.4988 19.3647C18.6705 19.2044 18.8365 19.0381 18.9963 18.866M15.2689 21.3723C15.463 21.2991 15.6541 21.22 15.8421 21.1351M12.156 21.9939C11.9251 22.0019 11.6926 22.0019 11.4616 21.9939M7.78731 21.1404C7.96811 21.2217 8.15183 21.2978 8.33825 21.3683M4.67255 18.9208C4.80924 19.0657 4.95029 19.2064 5.0955 19.3428M2.6327 15.6645C2.70758 15.8622 2.78867 16.0569 2.87572 16.2483M2.00497 12.5053C1.99848 12.2972 1.9985 12.0878 2.00497 11.8794M2.62545 8.73714C2.69901 8.54165 2.77864 8.34913 2.8641 8.1598M4.65602 5.47923C4.80068 5.32514 4.95025 5.17573 5.1045 5.03124",
            "M13.5 12C13.5 12.8284 12.8284 13.5 12 13.5C11.1716 13.5 10.5 12.8284 10.5 12C10.5 11.1716 11.1716 10.5 12 10.5M13.5 12C13.5 11.1716 12.8284 10.5 12 10.5M13.5 12H16M12 10.5V6",
            "M22 12C22 6.47715 17.5228 2 12 2",
        )
    }

    val Play: ImageVector by lazy {
        lineIcon(
            "melodic_menu_play",
            "M18.8906 12.846C18.5371 14.189 16.8667 15.138 13.5257 17.0361C10.296 18.8709 8.6812 19.7884 7.37983 19.4196C6.8418 19.2671 6.35159 18.9776 5.95624 18.5787C5 17.6139 5 15.7426 5 12C5 8.2574 5 6.3861 5.95624 5.42132C6.35159 5.02245 6.8418 4.73288 7.37983 4.58042C8.6812 4.21165 10.296 5.12907 13.5257 6.96393C16.8667 8.86197 18.5371 9.811 18.8906 11.154C19.0365 11.7084 19.0365 12.2916 18.8906 12.846Z",
        )
    }

    val Shuffle: ImageVector by lazy {
        lineIcon(
            "melodic_menu_shuffle",
            "M19.5576 4L20.4551 4.97574C20.8561 5.41165 21.0566 5.62961 20.9861 5.81481C20.9155 6 20.632 6 20.0649 6C18.7956 6 17.2771 5.79493 16.1111 6.4733C15.3903 6.89272 14.8883 7.62517 14.0392 9M3 18H4.58082C6.50873 18 7.47269 18 8.2862 17.5267C9.00708 17.1073 9.50904 16.3748 10.3582 15",
            "M19.5576 20L20.4551 19.0243C20.8561 18.5883 21.0566 18.3704 20.9861 18.1852C20.9155 18 20.632 18 20.0649 18C18.7956 18 17.2771 18.2051 16.1111 17.5267C15.2976 17.0534 14.7629 16.1815 13.6935 14.4376L10.7038 9.5624C9.63441 7.81853 9.0997 6.9466 8.2862 6.4733C7.47269 6 6.50873 6 4.58082 6H3",
        )
    }

    val Pin: ImageVector by lazy {
        lineIcon(
            "melodic_menu_pin",
            "M3 21L8 16",
            "M13.2585 18.8714C9.51516 18.0215 5.97844 14.4848 5.12853 10.7415C4.99399 10.1489 4.92672 9.85266 5.12161 9.37197C5.3165 8.89129 5.55457 8.74255 6.03071 8.44509C7.10705 7.77265 8.27254 7.55888 9.48209 7.66586C11.1793 7.81598 12.0279 7.89104 12.4512 7.67048C12.8746 7.44991 13.1622 6.93417 13.7376 5.90269L14.4664 4.59604C14.9465 3.73528 15.1866 3.3049 15.7513 3.10202C16.316 2.89913 16.6558 3.02199 17.3355 3.26771C18.9249 3.84236 20.1576 5.07505 20.7323 6.66449C20.978 7.34417 21.1009 7.68401 20.898 8.2487C20.6951 8.8134 20.2647 9.05346 19.4039 9.53358L18.0672 10.2792C17.0376 10.8534 16.5229 11.1406 16.3024 11.568C16.0819 11.9955 16.162 12.8256 16.3221 14.4859C16.4399 15.7068 16.2369 16.88 15.5555 17.9697C15.2577 18.4458 15.1088 18.6839 14.6283 18.8786C14.1477 19.0733 13.8513 19.006 13.2585 18.8714Z",
        )
    }

    val Downloaded: ImageVector by lazy {
        lineIcon(
            "melodic_menu_downloaded",
            "M22 12C22 6.47715 17.5228 2 12 2C6.47715 2 2 6.47715 2 12C2 17.5228 6.47715 22 12 22C17.5228 22 22 17.5228 22 12Z",
            "M8 12.75C8 12.75 9.6 13.6625 10.4 15C10.4 15 12.8 9.75 16 8",
        )
    }

    val DeleteDownload: ImageVector by lazy {
        lineIcon(
            "melodic_menu_delete_download",
            "M18.8516 16.3743L19.5 6H4.5L5.14839 16.3743C5.315 19.0401 5.39831 20.373 6.26426 21.1865C7.13021 22 8.46571 22 11.1367 22H12.8633C15.5343 22 16.8698 22 17.7357 21.1865C18.6017 20.373 18.685 19.0401 18.8516 16.3743Z",
            "M16 6H21M16 6L15.3778 4.34082C15.0007 3.33524 14.8122 2.83245 14.4402 2.50292C14.3213 2.39765 14.1904 2.3069 14.0501 2.2326C13.6109 2 13.074 2 12 2C10.926 2 10.3891 2 9.9499 2.2326C9.8096 2.3069 9.67865 2.39765 9.55982 2.50292C9.18783 2.83245 8.99928 3.33524 8.62219 4.34082L8 6M16 6H8M3 6H8",
            "M15 13.5C15 13.5 12.5566 10.5 12 10.5C11.4433 10.5 9 13.5 9 13.5M12 11L12 17.5",
        )
    }
}

