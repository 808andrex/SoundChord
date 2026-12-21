package com.music.bitchord.ui.melodic

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.DownloadQuality
import com.music.bitchord.data.settings.permits
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceHealth
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.playback.audio.LosslessOutput
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons
import kotlin.math.roundToInt

private val BoardSurfaceDark = Color(0xFF111113)
private val BoardSurfaceLight = Color(0xFFE9E9EE)
private val BoardDotDark = Color.White.copy(alpha = 0.065f)
private val BoardDotLight = Color.Black.copy(alpha = 0.07f)
private val ProviderCardSurfaceDark = Color(0xFF1D1D20)
private val ProviderCardSurfaceLight = Color(0xFFFFFFFF)
private val ProviderCardLiftedDark = Color(0xFF27272B)
private val ProviderCardLiftedLight = Color(0xFFF5F5F8)
private val StepCircleBgDark = Color(0xFF28282C)
private val PlusButtonBgDark = Color(0xFF232327)

@Composable
internal fun MelodicSourceOrderSection(
    addons: List<SourceConfig>,
    fixed: List<SourceConfig>,
    health: Map<String, SourceHealth>,
    ceiling: AudioQuality,
    losslessOutput: LosslessOutput.State,
    palette: MelodicSettingsPalette,
    onAddAddon: () -> Unit,
    onReorderAddons: (List<SourceConfig>) -> Unit,
    onEditSource: (SourceConfig) -> Unit,
    onChooseSourceQuality: (SourceConfig) -> Unit,
    onExplainOutdatedAddon: (SourceConfig) -> Unit,
    onToggleSource: (SourceConfig, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.melodic_audio_quality_streaming_order),
    subtitle: String = stringResource(R.string.melodic_audio_quality_streaming_order_sub),
    isDownloadOrder: Boolean = false,
    downloadQuality: DownloadQuality = DownloadQuality.LOSSLESS,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 2.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.textSecondary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (palette.isLight) palette.iconCircleBg else PlusButtonBgDark)
                    .clickable(onClick = onAddAddon),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add_addon),
                    tint = palette.textPrimary.copy(alpha = 0.90f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        MelodicSourceOrderBoard(
            addons = addons,
            fixed = fixed,
            health = health,
            ceiling = ceiling,
            losslessOutput = losslessOutput,
            palette = palette,
            isDownloadOrder = isDownloadOrder,
            downloadQuality = downloadQuality,
            onReorderAddons = onReorderAddons,
            onEditSource = onEditSource,
            onChooseSourceQuality = onChooseSourceQuality,
            onExplainOutdatedAddon = onExplainOutdatedAddon,
            onToggleSource = onToggleSource,
        )

        val waiting = (addons + fixed).any { it.enabled && it.awaitsLosslessOutput }
        if (waiting && losslessOutput.bluetoothCodecUnknown) {
            Spacer(Modifier.height(10.dp))
            MelodicBluetoothCodecPermissionBanner(palette = palette)
        }
    }
}

@Composable
private fun MelodicSourceOrderBoard(
    addons: List<SourceConfig>,
    fixed: List<SourceConfig>,
    health: Map<String, SourceHealth>,
    ceiling: AudioQuality,
    losslessOutput: LosslessOutput.State,
    palette: MelodicSettingsPalette,
    isDownloadOrder: Boolean,
    downloadQuality: DownloadQuality,
    onReorderAddons: (List<SourceConfig>) -> Unit,
    onEditSource: (SourceConfig) -> Unit,
    onChooseSourceQuality: (SourceConfig) -> Unit,
    onExplainOutdatedAddon: (SourceConfig) -> Unit,
    onToggleSource: (SourceConfig, Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fontExtra = 18.dp * (density.fontScale - 1f).coerceAtLeast(0f)
    val badgeSize = 26.dp
    val badgeToCardGap = 10.dp
    val badgeRowHeight = badgeSize + badgeToCardGap
    val cardHeight = 84.dp + fontExtra
    val stepGap = 14.dp
    val slotHeight = badgeRowHeight + cardHeight + stepGap
    val slotPx = with(density) { slotHeight.toPx() }
    val badgeRowPx = with(density) { badgeRowHeight.toPx() }
    val badgeCenterX = with(density) { (badgeSize / 2).toPx() }
    val badgeRadiusPx = with(density) { (badgeSize / 2).toPx() }

    var addonItems by remember { mutableStateOf(addons) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var beforeOrder by remember { mutableStateOf<List<String>?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(addons) {
        if (draggingId == null) addonItems = addons
    }

    val currentAddons by rememberUpdatedState(addonItems)
    val currentOnReorder by rememberUpdatedState(onReorderAddons)

    fun startDrag(id: String) {
        if (currentAddons.size <= 1) return
        draggingId = id
        beforeOrder = currentAddons.map { it.id }
        dragOffset = 0f
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun dragBy(id: String, dy: Float) {
        if (draggingId != id) return
        dragOffset += dy
        val list = currentAddons
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return
        val to = (from + (dragOffset / slotPx).roundToInt()).coerceIn(0, list.size - 1)
        if (to != from) {
            addonItems = list.toMutableList().apply { add(to, removeAt(from)) }
            dragOffset -= (to - from) * slotPx
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun endDrag() {
        val was = beforeOrder
        draggingId = null
        beforeOrder = null
        dragOffset = 0f
        val nowList = currentAddons
        val now = nowList.map { it.id }
        if (was != null && now != was) currentOnReorder(nowList)
    }

    val allItems = addonItems + fixed
    val totalHeight = (slotHeight * allItems.size - stepGap).coerceAtLeast(badgeRowHeight + cardHeight)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .boardDots(isLight = palette.isLight)
            .padding(16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
                .drawBehind {
                    val lineEnd = (allItems.size - 1) * slotPx + badgeRowPx + 10.dp.toPx()
                    drawLine(
                        color = palette.textPrimary.copy(alpha = 0.14f),
                        start = Offset(badgeCenterX, badgeRadiusPx),
                        end = Offset(badgeCenterX, lineEnd.coerceAtMost(size.height)),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                },
        ) {
            allItems.indices.forEach { slotIndex ->
                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, (slotIndex * slotPx).roundToInt()) }
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(if (palette.isLight) palette.iconCircleBg else StepCircleBgDark),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = slotIndex + 1,
                        transitionSpec = {
                            val up = targetState < initialState
                            (slideInVertically(tween(200)) { if (up) it else -it } + fadeIn(tween(200))) togetherWith
                                (slideOutVertically(tween(200)) { if (up) -it else it } + fadeOut(tween(150)))
                        },
                        label = "stepNum",
                    ) { n ->
                        Text(
                            text = "$n",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                        )
                    }
                }
            }

            allItems.forEachIndexed { index, config ->
                key(config.id) {
                    val canDrag = config.kind.isUserAdded && addonItems.size > 1
                    val isDragged = draggingId == config.id
                    val targetY = index * slotPx + badgeRowPx
                    val yAnim = remember { Animatable(targetY) }
                    val heldY = remember { floatArrayOf(targetY) }
                    var wasDragged by remember { mutableStateOf(false) }

                    LaunchedEffect(isDragged, targetY) {
                        if (!isDragged) {
                            if (wasDragged) yAnim.snapTo(heldY[0])
                            yAnim.animateTo(targetY, spring(dampingRatio = 0.82f, stiffness = 520f))
                        }
                        wasDragged = isDragged
                    }

                    val lift by animateFloatAsState(
                        targetValue = if (isDragged) 1f else 0f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
                        label = "cardLift",
                    )

                    val skippedByQuality = !isDownloadOrder && config.enabled && !ceiling.permits(config.kind)
                    val blockedForDownloads = isDownloadOrder && !config.allowDownloads
                    val awaitingOutput = if (config.enabled && config.awaitsLosslessOutput) losslessOutput else null
                    val tags = remember(config, health[config.id], skippedByQuality, blockedForDownloads, awaitingOutput, isDownloadOrder, downloadQuality) {
                        sourceFormatTags(
                            config = config,
                            skippedByQuality = skippedByQuality,
                            blockedForDownloads = blockedForDownloads,
                            awaitingOutput = awaitingOutput,
                            isDownloadOrder = isDownloadOrder,
                            downloadQuality = downloadQuality,
                        )
                    }

                    val gearAction: (() -> Unit)? = when {
                        config.kind.needsServer || config.kind == SourceKind.MONOCHROME -> ({ onChooseSourceQuality(config) })
                        else -> null
                    }

                    val dragModifier = if (canDrag) {
                        Modifier.pointerInput(config.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startDrag(config.id) },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragBy(config.id, amount.y)
                                },
                                onDragEnd = ::endDrag,
                                onDragCancel = ::endDrag,
                            )
                        }
                    } else {
                        Modifier
                    }

                    SourceOrderCard(
                        config = config,
                        tags = tags,
                        dimmed = !config.enabled || skippedByQuality || blockedForDownloads || awaitingOutput != null,
                        height = cardHeight,
                        lifted = lift,
                        palette = palette,
                        onCardClick = if (config.kind.needsServer) ({ onEditSource(config) }) else null,
                        onGearClick = gearAction,
                        onToggle = if (config.kind == SourceKind.YOUTUBE) {
                            null
                        } else {
                            { enabled -> onToggleSource(config, enabled) }
                        },
                        modifier = Modifier
                            .zIndex(if (isDragged) 2f else 1f)
                            .offset {
                                if (isDragged) heldY[0] = targetY + dragOffset
                                IntOffset(0, (if (isDragged) heldY[0] else yAnim.value).roundToInt())
                            }
                            .then(dragModifier),
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceOrderCard(
    config: SourceConfig,
    tags: List<String>,
    dimmed: Boolean,
    height: Dp,
    lifted: Float,
    palette: MelodicSettingsPalette,
    onCardClick: (() -> Unit)?,
    onGearClick: (() -> Unit)?,
    onToggle: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val restingBg = if (palette.isLight) ProviderCardSurfaceLight else ProviderCardSurfaceDark
    val liftedBg = if (palette.isLight) ProviderCardLiftedLight else ProviderCardLiftedDark
    val cardBg by animateColorAsState(
        targetValue = if (lifted > 0.2f) liftedBg else restingBg,
        animationSpec = tween(160),
        label = "cardBg",
    )
    val contentAlpha = if (dimmed) 0.48f else 1f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = 1f + 0.025f * lifted
                scaleY = 1f + 0.025f * lifted
                shadowElevation = 22f * lifted
                shape = RoundedCornerShape(22.dp)
                clip = true
            }
            .background(cardBg)
            .then(
                if (palette.isLight) {
                    Modifier.border(1.dp, palette.border, RoundedCornerShape(22.dp))
                } else {
                    Modifier
                },
            )
            .clickable(enabled = onCardClick != null) { onCardClick?.invoke() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MelodicSourceIcon(
            config = config,
            size = 44.dp,
            cornerRadius = 12.dp,
            palette = palette,
            alpha = contentAlpha,
        )
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { alpha = contentAlpha },
        ) {
            Text(
                text = config.displayName,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tags.take(2).forEach { tag ->
                    FormatChip(label = tag, palette = palette)
                }
            }
        }
        if (onGearClick != null) {
            Spacer(Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onGearClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = config.displayName,
                    tint = palette.textPrimary.copy(alpha = 0.68f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (onToggle != null) {
            Spacer(Modifier.width(4.dp))
            IosSwitch(
                checked = config.enabled,
                onCheckedChange = onToggle,
            )
        }
    }
}

@Composable
internal fun MelodicSourceIcon(
    config: SourceConfig,
    size: Dp,
    cornerRadius: Dp,
    palette: MelodicSettingsPalette,
    alpha: Float = 1f,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(palette.iconCircleBg),
        contentAlignment = Alignment.Center,
    ) {
        when (config.kind) {
            SourceKind.YOUTUBE -> {
                Image(
                    painter = painterResource(R.drawable.ic_melodic_provider_youtube_music),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            SourceKind.MONOCHROME -> {
                Image(
                    painter = painterResource(R.drawable.ic_melodic_provider_monochrome),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            SourceKind.JIOSAAVN -> {
                Icon(
                    imageVector = SfIcons.GraphicEq,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(size * 0.48f),
                )
            }
            SourceKind.ADDON, SourceKind.CUSTOM_MODULE, SourceKind.MODULE -> {
                var imageFailed by remember(config.iconUrl) { mutableStateOf(false) }
                val iconUrl = config.iconUrl?.takeIf { it.isNotBlank() && !imageFailed }
                if (iconUrl != null) {
                    AsyncImage(
                        model = iconUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onError = { imageFailed = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = SfIcons.Extension,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(size * 0.48f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatChip(
    label: String,
    palette: MelodicSettingsPalette,
) {
    Box(
        modifier = Modifier
            .border(1.dp, palette.textPrimary.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
            fontSize = 8.5.sp,
            letterSpacing = 0.2.sp,
            color = palette.textPrimary.copy(alpha = 0.68f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MelodicBluetoothCodecPermissionBanner(
    palette: MelodicSettingsPalette,
) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val permission = "android.permission.BLUETOOTH_CONNECT"
    fun isGranted() =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(isGranted()) }
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        denied = !ok
        if (ok) LosslessOutput.refresh()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = isGranted()
        if (now && !granted) LosslessOutput.refresh()
        granted = now
        if (now) denied = false
    }
    LaunchedEffect(Unit) {
        if (!isGranted()) ask.launch(permission)
    }
    if (granted) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.cardBg)
            .border(1.dp, palette.border, RoundedCornerShape(20.dp))
            .clickable {
                if (denied) {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null)),
                    )
                } else {
                    ask.launch(permission)
                }
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(palette.iconCircleBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SfIcons.Bluetooth,
                contentDescription = null,
                tint = if (denied) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    if (denied) R.string.lossless_output_permission_denied else R.string.lossless_output_permission,
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (denied) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(
                    if (denied) R.string.lossless_output_permission_denied_detail else R.string.lossless_output_permission_detail,
                ),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = palette.textSecondary,
            )
        }
    }
}

private fun sourceFormatTags(
    config: SourceConfig,
    skippedByQuality: Boolean,
    blockedForDownloads: Boolean,
    awaitingOutput: LosslessOutput.State?,
    isDownloadOrder: Boolean,
    downloadQuality: DownloadQuality,
): List<String> {
    if (config.needsAddonUpdate) return listOf("OUTDATED")
    if (!config.enabled) return listOf("OFF")
    if (blockedForDownloads) return listOf("NO DL")
    if (skippedByQuality) return listOf("CAPPED")
    if (awaitingOutput != null) return listOf("LOSSLESS", "WAIT")
    return when (config.kind) {
        SourceKind.ADDON, SourceKind.CUSTOM_MODULE, SourceKind.MODULE -> {
            val label = config.activeQuality?.label?.trim()?.uppercase()
            if (label.isNullOrBlank()) {
                listOf("FLAC", "LOSSLESS")
            } else {
                val parts = label.split(" · ", " - ", " / ", " ").filter { it.isNotBlank() }
                if (parts.size >= 2 && parts[0].length <= 10 && parts[1].length <= 10) {
                    listOf(parts[0], parts[1])
                } else {
                    listOf(label.take(14))
                }
            }
        }
        SourceKind.MONOCHROME -> listOf("FLAC", "LOSSLESS")
        SourceKind.JIOSAAVN -> listOf("AAC", "320 KBPS")
        SourceKind.YOUTUBE -> if (isDownloadOrder) {
            when (downloadQuality) {
                DownloadQuality.STANDARD -> listOf("OPUS", "128 KBPS")
                DownloadQuality.HIGH, DownloadQuality.LOSSLESS -> listOf("OPUS", "160 KBPS")
            }
        } else {
            listOf("OPUS", "171 KBPS")
        }
    }
}

private fun Modifier.boardDots(isLight: Boolean): Modifier = drawWithCache {
    val step = 18.dp.toPx().roundToInt().coerceAtLeast(6)
    val bitmap = android.graphics.Bitmap.createBitmap(step, step, android.graphics.Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(bitmap).drawCircle(
        step / 2f,
        step / 2f,
        1.4.dp.toPx(),
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = (if (isLight) BoardDotLight else BoardDotDark).toArgb()
        },
    )
    val brush = ShaderBrush(
        android.graphics.BitmapShader(
            bitmap,
            android.graphics.Shader.TileMode.REPEAT,
            android.graphics.Shader.TileMode.REPEAT,
        ),
    )
    onDrawBehind {
        drawRect(if (isLight) BoardSurfaceLight else BoardSurfaceDark)
        drawRect(brush)
    }
}
