package com.music.bitchord.ui.melodic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.collect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.NerdStats
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.AudioOutputDevice
import com.music.bitchord.ui.player.AudioOutputKind
import com.music.bitchord.ui.player.BluetoothForm
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.bitchord.ui.player.rememberAudioOutputs
import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.stringResource

private val ConnectSheetBackground = Color(0xFF121214)
private val PipelineSheetBackground = Color(0xFF161618)
private val ConnectCardBackground = Color(0xFF1C1C1F)
private val ConnectSectionHeaderColor = Color(0xFF9E9EA4)
private val ConnectSubtitleColor = Color(0xFF9E9EA4)

/**
 * Connect / Audio Output bottom sheet for [com.music.bitchord.ui.theme.AppVisualTheme.MELODIC_DARK]
 * (Ticket #142).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicConnectBottomSheet(
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onOpenPipeline: () -> Unit = {},
    stackProgress: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val outputs = rememberAudioOutputs()
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    val volumeLevel by PlayerPlatform.host.volume.level.collectAsStateWithLifecycle()
    val outputFormat by PlayerPlatform.host.outputFormat.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()

    LaunchedEffect(outputs, cast.connectedName) {
        PlayerPlatform.host.volume.refresh()
    }

    DisposableEffect(cast.supported) {
        val stop = PlayerPlatform.host.discoverCastDevices(true)
        onDispose(stop)
    }

    val casting = cast.connectedName != null
    val activeDevice = outputs.firstOrNull { it.isActive }
    val phoneDevice = outputs.firstOrNull { it.kind == AudioOutputKind.PHONE }
    val externalDevices = outputs.filter { it.kind != AudioOutputKind.PHONE }
    val isAutomaticActive = !casting && activeDevice == null

    val activeDisplayName = when {
        casting -> cast.connectedName.orEmpty()
        activeDevice != null && activeDevice.kind != AudioOutputKind.PHONE ->
            activeDevice.name.ifBlank { PlayerPlatform.host.deviceModel.ifBlank { "Este teléfono" } }
        else -> PlayerPlatform.host.deviceModel.ifBlank { "Este teléfono" }
    }
    val activeIcon = when {
        casting -> MelodicConnectIcons.Chromecast
        activeDevice?.kind == AudioOutputKind.BLUETOOTH -> when (activeDevice.form) {
            BluetoothForm.BUDS -> MelodicConnectIcons.Airpods
            BluetoothForm.HEADPHONES -> MelodicConnectIcons.Headphones
            else -> MelodicConnectIcons.Bluetooth
        }
        activeDevice?.kind == AudioOutputKind.WIRED || activeDevice?.kind == AudioOutputKind.USB ->
            MelodicConnectIcons.Headphones
        else -> MelodicConnectIcons.VolumeHigh
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier.graphicsLayer {
            val scale = lerp(0.93f, 1f, 1f - stackProgress)
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0.5f, 1f)
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = ConnectSheetBackground,
        scrimColor = Color.Black.copy(alpha = lerp(0.32f, 0.38f, stackProgress.coerceIn(0f, 1f))),
        dragHandle = {
            Box(
                Modifier.padding(top = 12.dp, bottom = 10.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.35f)),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            // Section 1: Cambiar reproducción (ONLY ONE volume card)
            Text(
                text = "Cambiar reproducción",
                color = ConnectSectionHeaderColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(ConnectCardBackground)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = activeIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = activeDisplayName,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MelodicVolumeSlider(
                    level = volumeLevel,
                    onLevelChange = { PlayerPlatform.host.volume.set(it) },
                )
            }

            Spacer(Modifier.height(20.dp))

            // Section 2: Reproducir en
            Text(
                text = "Reproducir en",
                color = ConnectSectionHeaderColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MelodicRouteCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Automático",
                    subtitle = "Donde Android lo envíe",
                    selected = isAutomaticActive,
                    onClick = {
                        haptics.play(Haptic.Select)
                        PlayerPlatform.host.selectAudioOutput(null)
                    },
                )
                MelodicRouteCard(
                    icon = MelodicConnectIcons.Phone,
                    title = "Este teléfono",
                    subtitle = if (isPlaying) "Altavoz · reproduciendo" else "Altavoz",
                    selected = !casting && phoneDevice?.isActive == true,
                    onClick = {
                        haptics.play(Haptic.Select)
                        PlayerPlatform.host.selectAudioOutput(phoneDevice?.id)
                    },
                )
                externalDevices.forEach { device ->
                    MelodicRouteCard(
                        icon = iconForOutput(device),
                        title = device.name.ifBlank { "Dispositivo conectado" },
                        subtitle = subtitleForOutput(device, isPlaying),
                        selected = !casting && device.isActive,
                        onClick = {
                            haptics.play(Haptic.Select)
                            PlayerPlatform.host.selectAudioOutput(device.id)
                        },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Section 3: Otros dispositivos en tu red
            Text(
                text = "Otros dispositivos en tu red",
                color = ConnectSectionHeaderColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                cast.devices.forEach { device ->
                    MelodicRouteCard(
                        icon = MelodicConnectIcons.Chromecast,
                        title = device.name,
                        subtitle = device.subtitle,
                        selected = device.connected,
                        loading = device.connecting,
                        onClick = {
                            if (!device.connected) {
                                haptics.play(Haptic.Select)
                                PlayerPlatform.host.connectCastDevice(device.id)
                            }
                        },
                    )
                }
                MelodicRouteCard(
                    icon = MelodicConnectIcons.Bluetooth,
                    title = "Vincular un nuevo dispositivo",
                    subtitle = "Abre los ajustes de Bluetooth",
                    selected = false,
                    onClick = {
                        haptics.play(Haptic.Tap)
                        PlayerPlatform.host.openBluetoothSettings()
                    },
                )
            }

            Spacer(Modifier.height(16.dp))

            // Audio processing pipeline entry
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ConnectCardBackground)
                    .clickable {
                        haptics.play(Haptic.Select)
                        onOpenPipeline()
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MelodicConnectIcons.AudioPipeline,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(Res.string.audio_pipeline),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = outputFormat.summary,
                        color = ConnectSubtitleColor,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = ConnectSubtitleColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicAudioPipelineBottomSheet(
    onDismiss: () -> Unit,
    onProgressChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val stats by NerdStats.current.collectAsStateWithLifecycle()
    val outputFormat by PlayerPlatform.host.outputFormat.collectAsStateWithLifecycle()
    val outputs = rememberAudioOutputs()
    val activeDevice = outputs.firstOrNull { it.isActive }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val frontProgress = if (viewportHeightPx > 0f) {
        runCatching { ((viewportHeightPx - sheetState.requireOffset()) / (viewportHeightPx * 0.5f)).coerceIn(0f, 1f) }
            .getOrDefault(0f)
    } else 0f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = PipelineSheetBackground,
        scrimColor = Color.Black.copy(alpha = 0.38f * frontProgress),
        dragHandle = {
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Cerrar flujo de procesamiento de audio",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 8.dp).size(28.dp),
            )
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight()) {
            val heightPx = with(density) { maxHeight.toPx() }
            SideEffect { viewportHeightPx = heightPx }
            LaunchedEffect(sheetState, heightPx) {
                snapshotFlow {
                    val offset = runCatching { sheetState.requireOffset() }.getOrNull()
                    val partialAnchor = heightPx * 0.5f
                    val travel = (heightPx - partialAnchor).coerceAtLeast(1f)
                    if (offset == null || !offset.isFinite() || !heightPx.isFinite()) 0f
                    else if (sheetState.currentValue == SheetValue.Hidden && sheetState.targetValue == SheetValue.Hidden) 0f
                    else ((heightPx - offset) / travel).coerceIn(0f, 1f)
                }.collect(onProgressChange)
            }
            Column(
                Modifier.fillMaxSize().background(PipelineSheetBackground)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
            Text(
                text = stringResource(Res.string.audio_pipeline),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(Res.string.audio_pipeline_description),
                color = ConnectSubtitleColor,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )

            val sampleRateLabel = stats?.sampleRateHz?.let { "${it / 1000} kHz" } ?: "—"
            val formatLabel = stats?.mimeType ?: "—"
            MelodicPipelineCard(
                title = stringResource(Res.string.song_information),
                rows = listOf(
                    stringResource(Res.string.audio_source) to (stats?.sourceName ?: "—"),
                    stringResource(Res.string.audio_format) to formatLabel,
                    stringResource(Res.string.sample_rate) to sampleRateLabel,
                    stringResource(Res.string.bit_rate) to (stats?.bitrateKbps?.let { "$it kbps" } ?: "—"),
                    stringResource(Res.string.channels) to (stats?.channels?.let { if (it == 2) stringResource(Res.string.stereo) else stringResource(Res.string.channel_count, it) } ?: "—"),
                ),
            )
            MelodicPipelineConnector()
            MelodicPipelineCard(
                title = stringResource(Res.string.decoder),
                rows = listOf(
                    stringResource(Res.string.audio_format) to formatLabel,
                    stringResource(Res.string.bit_depth_label) to (stats?.bitDepth?.let { "$it-bit" } ?: "—"),
                    stringResource(Res.string.output_frequency) to sampleRateLabel,
                ),
            )
            MelodicPipelineConnector()
            MelodicPipelineCard(
                title = stringResource(Res.string.resampler),
                rows = listOf(
                    stringResource(Res.string.io_rate) to (
                        stats?.sampleRateHz?.let { "${it / 1000} kHz → ${it / 1000} kHz" } ?: "—"
                    ),
                    stringResource(Res.string.type) to stringResource(Res.string.pipeline_none),
                ),
            )
            MelodicPipelineConnector()
            MelodicPipelineCard(
                title = stringResource(Res.string.dsp),
                rows = listOf(
                    stringResource(Res.string.pcm_format) to outputFormat.summary,
                    stringResource(Res.string.sample_rate) to sampleRateLabel,
                    stringResource(Res.string.gain) to stringResource(Res.string.disabled),
                ),
            )
            MelodicPipelineConnector()
            MelodicPipelineCard(
                title = stringResource(Res.string.audio_output_stage),
                rows = listOf(
                    stringResource(Res.string.device) to (activeDevice?.name?.ifBlank { null } ?: PlayerPlatform.host.deviceModel.ifBlank { stringResource(Res.string.this_phone) }),
                    stringResource(Res.string.audio_track) to outputFormat.summary,
                ),
            )
            Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun MelodicPipelineConnector() {
    Box(
        Modifier.fillMaxWidth().height(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.width(1.5.dp).height(12.dp).background(Color.White.copy(alpha = 0.14f)),
        )
    }
}

@Composable
private fun MelodicPipelineCard(
    title: String,
    rows: List<Pair<String, String>>,
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ConnectCardBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        rows.forEach { (label, value) ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = ConnectSubtitleColor,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(0.45f),
                )
                Text(
                    text = value,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.55f),
                )
            }
        }
    }
}

@Composable
private fun MelodicVolumeSlider(
    level: Float,
    onLevelChange: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var holdingRelease by remember { mutableStateOf(false) }
    var dragLevel by remember { mutableFloatStateOf(level) }
    LaunchedEffect(level, holdingRelease) {
        if (holdingRelease) {
            if (kotlin.math.abs(level - dragLevel) < 0.02f) {
                holdingRelease = false
            } else {
                kotlinx.coroutines.delay(350)
                holdingRelease = false
            }
        }
    }
    val shownLevel = if (dragging || holdingRelease) dragLevel else level
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (shownLevel <= 0.01f) MelodicConnectIcons.VolumeMute else MelodicConnectIcons.VolumeLow,
            contentDescription = null,
            tint = ConnectSubtitleColor,
            modifier = Modifier.size(20.dp),
        )
        Box(
            Modifier.weight(1f)
                .height(28.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val next = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        dragLevel = next
                        holdingRelease = true
                        onLevelChange(next)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            holdingRelease = false
                            dragLevel = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                            onLevelChange(dragLevel)
                        },
                        onDragEnd = {
                            dragging = false
                            holdingRelease = true
                        },
                        onDragCancel = {
                            dragging = false
                            holdingRelease = true
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragLevel = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                            onLevelChange(dragLevel)
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = radius,
                )
                val fillW = (size.width * shownLevel.coerceIn(0f, 1f))
                if (fillW > 0f) {
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset.Zero,
                        size = Size(fillW, size.height),
                        cornerRadius = radius,
                    )
                }
            }
        }
        Icon(
            imageVector = MelodicConnectIcons.VolumeHigh,
            contentDescription = null,
            tint = ConnectSubtitleColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun MelodicRouteCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ConnectCardBackground)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = ConnectSubtitleColor,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp),
            )
        } else if (selected) {
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private fun iconForOutput(device: AudioOutputDevice): ImageVector = when (device.kind) {
    AudioOutputKind.PHONE -> MelodicConnectIcons.Phone
    AudioOutputKind.WIRED, AudioOutputKind.USB -> MelodicConnectIcons.Headphones
    AudioOutputKind.BLUETOOTH -> when (device.form) {
        BluetoothForm.BUDS -> MelodicConnectIcons.Airpods
        BluetoothForm.HEADPHONES -> MelodicConnectIcons.Headphones
        else -> MelodicConnectIcons.Bluetooth
    }
    AudioOutputKind.HDMI, AudioOutputKind.OTHER -> MelodicConnectIcons.Chromecast
}

private fun subtitleForOutput(device: AudioOutputDevice, isPlaying: Boolean): String {
    val base = when (device.kind) {
        AudioOutputKind.PHONE -> "Altavoz"
        AudioOutputKind.WIRED -> "Auriculares con cable"
        AudioOutputKind.USB -> "Audio USB"
        AudioOutputKind.BLUETOOTH -> "Bluetooth"
        AudioOutputKind.HDMI -> "HDMI"
        AudioOutputKind.OTHER -> "Salida de audio"
    }
    return if (device.isActive && isPlaying) "$base · reproduciendo" else base
}

/** Exact 24dp line icons for Melodic Connect bottom sheet. */
private object MelodicConnectIcons {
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

    val VolumeHigh: ImageVector by lazy {
        lineIcon(
            "melodic_volume_high",
            "M14 14.8135V9.18646C14 6.04126 14 4.46866 13.0747 4.0773C12.1494 3.68593 11.0603 4.79793 8.88232 7.02192C7.75439 8.17365 7.11085 8.42869 5.50604 8.42869C4.10257 8.42869 3.40084 8.42869 2.89675 8.77262C1.85035 9.48655 2.00852 10.882 2.00852 12C2.00852 13.118 1.85035 14.5134 2.89675 15.2274C3.40084 15.5713 4.10257 15.5713 5.50604 15.5713C7.11085 15.5713 7.75439 15.8264 8.88232 16.9781C11.0603 19.2021 12.1494 20.3141 13.0747 19.9227C14 19.5313 14 17.9587 14 14.8135Z",
            "M17 9C17.6254 9.81968 18 10.8634 18 12C18 13.1366 17.6254 14.1803 17 15",
            "M20 7C21.2508 8.36613 22 10.1057 22 12C22 13.8943 21.2508 15.6339 20 17",
        )
    }

    val VolumeLow: ImageVector by lazy {
        lineIcon(
            "melodic_volume_low",
            "M19 9C19.6254 9.81968 20 10.8634 20 12C20 13.1366 19.6254 14.1803 19 15",
            "M16 14.8135V9.18646C16 6.04126 16 4.46866 15.0747 4.0773C14.1494 3.68593 13.0604 4.79793 10.8823 7.02192C9.7544 8.17365 9.11086 8.42869 7.50605 8.42869C6.10259 8.42869 5.40086 8.42869 4.89677 8.77262C3.85036 9.48655 4.00854 10.882 4.00854 12C4.00854 13.118 3.85036 14.5134 4.89677 15.2274C5.40086 15.5713 6.10259 15.5713 7.50605 15.5713C9.11086 15.5713 9.7544 15.8264 10.8823 16.9781C13.0604 19.2021 14.1494 20.3141 15.0747 19.9227C16 19.5313 16 17.9587 16 14.8135Z",
        )
    }

    val VolumeMute: ImageVector by lazy {
        lineIcon(
            "melodic_volume_mute",
            "M14 14.8135V9.18646C14 6.04126 14 4.46866 13.0747 4.0773C12.1494 3.68593 11.0603 4.79793 8.88232 7.02192C7.75439 8.17365 7.11085 8.42869 5.50604 8.42869C4.10257 8.42869 3.40084 8.42869 2.89675 8.77262C1.85035 9.48655 2.00852 10.882 2.00852 12C2.00852 13.118 1.85035 14.5134 2.89675 15.2274C3.40084 15.5713 4.10257 15.5713 5.50604 15.5713C7.11085 15.5713 7.75439 15.8264 8.88232 16.9781C11.0603 19.2021 12.1494 20.3141 13.0747 19.9227C14 19.5313 14 17.9587 14 14.8135Z",
            "M18 10L22 14M18 14L22 10",
        )
    }

    val Headphones: ImageVector by lazy {
        lineIcon(
            "melodic_headphones",
            "M20.0849 17C20.5849 15.5 21 13.4368 21 12C21 7.02944 16.9706 3 12 3C7.02944 3 3 7.02944 3 12C3 13.4368 3.41512 15.5 3.91512 17",
            "M8.97651 19.6043L7.23857 14.6127C7.05341 14.1466 6.4617 13.9131 5.97493 14.0297C4.46441 14.5333 3.6462 16.1718 4.14742 17.6895L4.58543 19.0158C5.08664 20.5334 6.71747 21.3555 8.22799 20.8519C8.68896 20.6556 9.10449 20.0897 8.97651 19.6043Z",
            "M15.0235 19.6043L16.7614 14.6127C16.9466 14.1466 17.5383 13.9131 18.0251 14.0297C19.5356 14.5333 20.3538 16.1718 19.8526 17.6895L19.4146 19.0158C18.9134 20.5334 17.2825 21.3555 15.772 20.8519C15.311 20.6556 14.8955 20.0897 15.0235 19.6043Z",
        )
    }

    val Airpods: ImageVector by lazy {
        lineIcon(
            "melodic_airpods",
            "M7.32988 10.8464C6.49701 11.1966 5.56172 11.2999 4.66667 11.112C3.0702 10.7768 2 9.71696 2 8.05582V6.12853C2 4.12164 3.52567 2.97998 5.55556 3.00027C7.81057 3.0228 10.5 4.76372 10.5 7.50659V19.4167C10.5 19.961 10.5 20.2332 10.3969 20.4423C10.1069 21.0304 9.48561 21 8.91667 21C8.34772 21 7.72646 21.0304 7.43646 20.4423C7.33333 20.2332 7.33333 19.961 7.33333 19.4167V11.1048C7.33333 11.0161 7.33224 10.93 7.32988 10.8464ZM7.32988 10.8464L7.33333 10.845M7.32988 10.8464C7.29694 9.68177 7 8.50004 6 8.50004",
            "M16.6701 10.8464C17.503 11.1965 18.4383 11.2999 19.3333 11.112C20.9298 10.7768 22 9.71694 22 8.0558V6.12851C22 4.12356 20.3874 2.98083 18.4444 3.00024C16.1894 3.02278 13.5 4.7637 13.5 7.50656V19.4167C13.5 19.961 13.5 20.2332 13.6031 20.4423C13.8931 21.0304 14.5144 21 15.0833 21C15.6523 21 16.2735 21.0304 16.5635 20.4423C16.6667 20.2332 16.6667 19.961 16.6667 19.4167V11.1048C16.6667 11.0161 16.6678 10.93 16.6701 10.8464ZM16.6701 10.8464L16.6667 10.845M16.6701 10.8464C16.7031 9.68175 17 8.50002 18 8.50002",
        )
    }

    val Chromecast: ImageVector by lazy {
        lineIcon(
            "melodic_chromecast",
            "M4 21C4 19.8954 3.10457 19 2 19M8 21C8 17.6863 5.31371 15 2 15M12 21C12 15.4772 7.52285 11 2 11",
            "M3 8.00027C3.0779 6.12787 3.32904 4.97985 4.1387 4.17164C5.31244 3 7.20153 3 10.9797 3H13.9853C17.7634 3 19.6525 3 20.8263 4.17164C22 5.34327 22 7.229 22 11.0004V12.0005C22 15.7719 22 17.6577 20.8263 18.8293C19.7612 19.8924 18.1071 19.9909 14.9871 20",
        )
    }

    val Phone: ImageVector by lazy {
        lineIcon(
            "melodic_phone",
            "M13.5 2H10.5C8.14298 2 6.96447 2 6.23223 2.73223C5.5 3.46447 5.5 4.64298 5.5 7V17C5.5 19.357 5.5 20.5355 6.23223 21.2678C6.96447 22 8.14298 22 10.5 22H13.5C15.857 22 17.0355 22 17.7678 21.2678C18.5 20.5355 18.5 19.357 18.5 17V7C18.5 4.64298 18.5 3.46447 17.7678 2.73223C17.0355 2 15.857 2 13.5 2Z",
            "M12.125 19H12M12.25 19C12.25 19.1381 12.1381 19.25 12 19.25C11.8619 19.25 11.75 19.1381 11.75 19C11.75 18.8619 11.8619 18.75 12 18.75C12.1381 18.75 12.25 18.8619 12.25 19Z",
        )
    }

    val Bluetooth: ImageVector by lazy {
        lineIcon(
            "melodic_bluetooth",
            "M12.4742 12L16.2428 9.05534C17.3189 8.21451 17.857 7.79409 17.9716 7.24865C18.0144 7.04517 18.0154 6.83493 17.9748 6.63101C17.8657 6.08438 17.332 5.65832 16.2645 4.8062C14.6552 3.52156 13.8505 2.87924 13.1738 3.01878C12.9267 3.06975 12.6962 3.18351 12.504 3.34942C11.9779 3.80362 11.9779 4.84315 11.9779 6.92221V11.6122M12.4742 12L11.9779 12.3877M12.4742 12L16.2428 14.9446C17.319 15.7855 17.857 16.2059 17.9716 16.7513C18.0144 16.9548 18.0155 17.165 17.9748 17.369C17.8658 17.9156 17.332 18.3417 16.2645 19.1938C14.6552 20.4784 13.8505 21.1208 13.1738 20.9812C12.9266 20.9302 12.6962 20.8165 12.504 20.6506C11.9779 20.1964 11.9779 19.1568 11.9779 17.0778V12.3877M12.4742 12L11.9779 11.6122M11.9779 12.3877L6.00452 17.055M11.9779 12.3877V11.6122M11.9779 11.6122L6.00452 6.94494",
            "M5.37952 12H5.25452M18.8795 12H18.7545M5.50452 12C5.50452 12.1381 5.39259 12.25 5.25452 12.25C5.11645 12.25 5.00452 12.1381 5.00452 12C5.00452 11.8619 5.11645 11.75 5.25452 11.75C5.39259 11.75 5.50452 11.8619 5.50452 12ZM19.0045 12C19.0045 12.1381 18.8926 12.25 18.7545 12.25C18.6164 12.25 18.5045 12.1381 18.5045 12C18.5045 11.8619 18.6164 11.75 18.7545 11.75C18.8926 11.75 19.0045 11.8619 19.0045 12Z",
        )
    }

    val AudioPipeline: ImageVector by lazy {
        lineIcon(
            "melodic_audio_pipeline",
            "M3 14V9.5C3 8.67157 3.67157 8 4.5 8C5.32843 8 6 8.67157 6 9.5V16.5C6 17.3284 6.67157 18 7.5 18C8.32843 18 9 17.3284 9 16.5V4.5C9 3.67157 9.67157 3 10.5 3C11.3284 3 12 3.67157 12 4.5V19.5C12 20.3284 12.6716 21 13.5 21C14.3284 21 15 20.3284 15 19.5V8.5C15 7.67157 15.6716 7 16.5 7C17.3284 7 18 7.67157 18 8.5V15.5C18 16.3284 18.6716 17 19.5 17C20.3284 17 21 16.3284 21 15.5V12",
        )
    }
}
