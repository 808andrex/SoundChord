package com.music.bitchord.ui.melodic

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import coil3.SingletonImageLoader
import com.music.bitchord.R
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.DownloadQuality
import com.music.bitchord.data.settings.RemoteFeatureFlags
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.download.DownloadStore
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.audio.LosslessOutput
import com.music.bitchord.ui.components.CleanConfirmationAlert
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val SoundChordGreen = Color(0xFF86EF7F)
private val OthersGrey = Color(0xFF6E6E73)
private val CacheOrange = Color(0xFFF5B26B)
private val AppDataBlue = Color(0xFF6878F0)
private val StorageDangerRed = Color(0xFFF07A70)
private val StorageTrackDark = Color(0xFF3A3A3C)
private val StorageTrackLight = Color(0xFFD1D1D6)

private val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val SliderHeight = 32.dp

/** Discrete song cache limit steps in MB (-1 = Unlimited), matching AppSettings bounds. */
private val CacheLimitStepsMb = listOf(512, 1024, 2048, 4096, 6144, 8192, 10240, -1)
private const val CACHE_WARNING_MB = 2048

@Immutable
private data class StorageUsageSnapshot(
    val deviceTotalBytes: Long,
    val deviceFreeBytes: Long,
    val cacheBytes: Long,
    val downloadsAndLocalBytes: Long,
    val appAndDbBytes: Long,
) {
    val soundChordTotalBytes: Long get() = cacheBytes + downloadsAndLocalBytes + appAndDbBytes
    val othersUsedBytes: Long get() = (deviceTotalBytes - deviceFreeBytes - soundChordTotalBytes).coerceAtLeast(0L)
}

private class BarPart(val color: Color, val bytes: Long)

/**
 * Storage settings screen for SoundChord, styled after Mochy Music's storage view
 * and backed by SoundChord's real [AudioCache], [SingletonImageLoader], and [AppSettings].
 */
@OptIn(UnstableApi::class)
@Composable
fun MelodicStorageScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onEditSource: (SourceConfig) -> Unit = {},
    onExplainOutdatedAddon: (SourceConfig) -> Unit = {},
    onConfirmJioSaavn: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = rememberMelodicSettingsPalette()

    val showCacheFolder by AppSettings.showCacheFolder.collectAsStateWithLifecycle()
    val cacheLimitBytes by AppSettings.audioCacheLimitBytes.collectAsStateWithLifecycle()
    val audioCacheVersion by AudioCache.contentsChanged.collectAsStateWithLifecycle()

    val downloadQuality by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val wifiOnlyDownloads by AppSettings.wifiOnlyDownloads.collectAsStateWithLifecycle()
    val metered by AppSettings.meteredConnection.collectAsStateWithLifecycle()
    val exportDownloads by AppSettings.exportDownloads.collectAsStateWithLifecycle()
    val syncDownloadedPlaylists by AppSettings.syncDownloadedPlaylists.collectAsStateWithLifecycle()
    val downloadLikedSongs by AppSettings.downloadLikedSongs.collectAsStateWithLifecycle()
    val seenNewFeatures by AppSettings.seenNewFeatures.collectAsStateWithLifecycle()
    val downloadLikedSongsIsNew = AppSettings.FEATURE_DOWNLOAD_LIKED_SONGS !in seenNewFeatures

    val localMusicFolderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val filterNonMusicAudio by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    val configs by SourceRegistry.configs.collectAsStateWithLifecycle()
    val losslessOutput by LosslessOutput.state.collectAsStateWithLifecycle()
    val monochromeConfig by RemoteFeatureFlags.monochromeConfig.collectAsStateWithLifecycle()
    val addons = remember(configs) { configs.filter { it.kind.isUserAdded } }
    val fixed = remember(configs, monochromeConfig.enabled) {
        configs.filterNot { it.kind.isUserAdded }
            .filter { it.kind != SourceKind.MONOCHROME || monochromeConfig.enabled }
            .sortedBy { it.kind.rank }
    }
    var addonQualitySheetConfig by remember { mutableStateOf<SourceConfig?>(null) }
    var showMonochromeMirrorSheet by remember { mutableStateOf(false) }
    val monochromeCustomUrl by AppSettings.monochromeCustomUrl.collectAsStateWithLifecycle()

    if (showMonochromeMirrorSheet) {
        MelodicMonochromeMirrorSheet(
            initialUrl = monochromeCustomUrl,
            onSave = { url ->
                AppSettings.setMonochromeCustomUrl(url)
                showMonochromeMirrorSheet = false
            },
            onDismiss = { showMonochromeMirrorSheet = false },
        )
    }

    addonQualitySheetConfig?.let { sheetConfig ->
        val liveConfig = configs.firstOrNull { it.id == sheetConfig.id } ?: sheetConfig
        MelodicAddonQualitySheet(
            config = liveConfig,
            onSelect = { option ->
                SourceRegistry.config(liveConfig.id)?.let {
                    SourceRegistry.update(it.copy(pickedQuality = option.value))
                }
                addonQualitySheetConfig = null
            },
            onOpenSettings = {
                addonQualitySheetConfig = null
                if (liveConfig.kind == SourceKind.MONOCHROME) {
                    showMonochromeMirrorSheet = true
                } else {
                    onEditSource(liveConfig)
                }
            },
            onDismiss = { addonQualitySheetConfig = null },
        )
    }

    var refreshTick by remember { mutableIntStateOf(0) }
    var busyClearing by remember { mutableStateOf(false) }
    var confirmClearSongCache by remember { mutableStateOf(false) }
    var showDownloadQualityDialog by remember { mutableStateOf(false) }
    var usage by remember { mutableStateOf<StorageUsageSnapshot?>(null) }

    val localMusicFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { folder ->
        if (folder == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        AppSettings.setLocalMusicFolderUri(folder.toString())
    }

    LaunchedEffect(refreshTick, audioCacheVersion) {
        usage = withContext(Dispatchers.IO) { measureStorageUsage(context) }
    }

    val cacheUnlimited = cacheLimitBytes > AppSettings.MAX_CACHE_LIMIT_BYTES
    val cacheLimitMb = if (cacheUnlimited) {
        -1
    } else {
        (cacheLimitBytes / (1024L * 1024L)).toInt().coerceAtLeast(512)
    }
    val cacheLimitLabel = formatCacheStepLabel(cacheLimitMb)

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
            text = stringResource(R.string.storage),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        // Card 1: General device vs SoundChord usage
        OverallStorageCard(usage = usage, palette = palette)

        Spacer(Modifier.height(22.dp))

        // Section headline
        val headlineText = usage?.let { snapshot ->
            stringResource(
                R.string.melodic_storage_headline,
                percentOf(snapshot.soundChordTotalBytes, snapshot.deviceTotalBytes),
                formatSize(snapshot.soundChordTotalBytes),
            )
        } ?: stringResource(R.string.melodic_storage_measuring)
        Text(
            text = headlineText,
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        Spacer(Modifier.height(14.dp))

        // Card 2: SoundChord breakdown
        BreakdownStorageCard(usage = usage, palette = palette)

        Spacer(Modifier.height(26.dp))

        // Section: Free up space
        Text(
            text = stringResource(R.string.melodic_storage_free_up_space),
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        Spacer(Modifier.height(14.dp))

        // Song cache limit slider card
        CacheLimitCard(
            limitMb = cacheLimitMb,
            limitLabel = cacheLimitLabel,
            subtitle = when {
                cacheUnlimited -> stringResource(R.string.song_cache_unlimited_subtitle)
                cacheLimitMb > CACHE_WARNING_MB -> stringResource(R.string.song_cache_large_subtitle, cacheLimitLabel)
                else -> stringResource(R.string.song_cache_limit_subtitle)
            },
            onLimitChange = { stepMb ->
                val targetBytes = if (stepMb < 0) {
                    AppSettings.UNLIMITED_CACHE_LIMIT_BYTES
                } else {
                    stepMb.toLong() * 1024L * 1024L
                }
                AppSettings.setAudioCacheLimitBytes(targetBytes)
            },
            palette = palette,
        )

        Spacer(Modifier.height(10.dp))

        // Show cached songs folder switch card
        StorageCardColumn(palette = palette) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettings.setShowCacheFolder(!showCacheFolder) },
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
                        imageVector = SfIcons.Cached,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.show_cache_folder),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.show_cache_folder_subtitle),
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                IosSwitch(
                    checked = showCacheFolder,
                    onCheckedChange = AppSettings::setShowCacheFolder,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Clear song cache pill button
        StorageActionButton(
            label = stringResource(R.string.clear_song_cache),
            detail = stringResource(R.string.clear_song_cache_subtitle),
            danger = true,
            enabled = !busyClearing,
            palette = palette,
            onClick = { confirmClearSongCache = true },
        )

        Spacer(Modifier.height(10.dp))

        // Clear image cache pill button
        StorageActionButton(
            label = stringResource(R.string.clear_image_cache),
            detail = stringResource(R.string.clear_image_cache_subtitle),
            danger = false,
            enabled = !busyClearing,
            palette = palette,
            onClick = {
                if (busyClearing) return@StorageActionButton
                busyClearing = true
                scope.launch {
                    val loader = SingletonImageLoader.get(context)
                    loader.memoryCache?.clear()
                    withContext(Dispatchers.IO) {
                        loader.diskCache?.clear()
                    }
                    Toast.makeText(
                        context,
                        context.getString(R.string.image_cache_cleared),
                        Toast.LENGTH_SHORT,
                    ).show()
                    refreshTick++
                    busyClearing = false
                }
            },
        )

        Spacer(Modifier.height(26.dp))

        // Section: Downloads
        Text(
            text = stringResource(R.string.settings_group_downloads),
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        Spacer(Modifier.height(14.dp))

        StorageCardColumn(palette = palette) {
            StorageActionRow(
                icon = SfIcons.Download,
                title = stringResource(R.string.download_quality),
                subtitle = stringResource(R.string.download_quality_subtitle, downloadQuality.perTrack),
                value = downloadQuality.localizedQualityLabel(),
                palette = palette,
                onClick = { showDownloadQualityDialog = true },
            )
            StorageRowDivider(palette)
            StorageSwitchRow(
                title = stringResource(R.string.download_wifi_only),
                checked = wifiOnlyDownloads,
                onCheckedChange = AppSettings::setWifiOnlyDownloads,
                badge = stringResource(R.string.blocking).takeIf { wifiOnlyDownloads && metered == true },
                palette = palette,
            )
            StorageRowDivider(palette)
            StorageSwitchRow(
                title = stringResource(R.string.export_compatible_downloads),
                subtitle = "Music/SoundChord".takeIf { exportDownloads },
                checked = exportDownloads,
                onCheckedChange = AppSettings::setExportDownloads,
                palette = palette,
            )
            StorageRowDivider(palette)
            StorageSwitchRow(
                title = stringResource(R.string.sync_downloaded_playlists),
                subtitle = stringResource(R.string.sync_downloaded_playlists_subtitle),
                checked = syncDownloadedPlaylists,
                onCheckedChange = AppSettings::setSyncDownloadedPlaylists,
                palette = palette,
            )
            StorageRowDivider(palette)
            StorageSwitchRow(
                title = stringResource(R.string.download_liked_songs),
                subtitle = stringResource(R.string.download_liked_songs_subtitle),
                checked = downloadLikedSongs,
                badge = stringResource(R.string.settings_badge_new).takeIf { downloadLikedSongsIsNew },
                onCheckedChange = { enabled ->
                    AppSettings.markFeatureSeen(AppSettings.FEATURE_DOWNLOAD_LIKED_SONGS)
                    AppSettings.setDownloadLikedSongs(enabled)
                },
                palette = palette,
            )
        }

        Spacer(Modifier.height(22.dp))

        MelodicSourceOrderSection(
            addons = addons,
            fixed = fixed,
            health = emptyMap(),
            ceiling = AudioQuality.LOSSLESS,
            losslessOutput = losslessOutput,
            palette = palette,
            title = stringResource(R.string.melodic_storage_download_order),
            subtitle = stringResource(R.string.melodic_storage_download_order_sub),
            isDownloadOrder = true,
            downloadQuality = downloadQuality,
            onAddAddon = { onEditSource(SourceConfig(kind = SourceKind.ADDON)) },
            onReorderAddons = { reordered -> SourceRegistry.reorderAddons(reordered.map(SourceConfig::id)) },
            onEditSource = onEditSource,
            onChooseSourceQuality = { addonQualitySheetConfig = it },
            onExplainOutdatedAddon = onExplainOutdatedAddon,
            onToggleSource = { config, enabled ->
                if (config.kind == SourceKind.JIOSAAVN && enabled && !config.enabled) {
                    onConfirmJioSaavn()
                } else {
                    SourceRegistry.setEnabled(config.id, enabled)
                }
            },
        )

        Spacer(Modifier.height(26.dp))

        // Section: Local music
        Text(
            text = stringResource(R.string.settings_group_local_music),
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        Spacer(Modifier.height(14.dp))

        StorageCardColumn(palette = palette) {
            StorageActionRow(
                icon = SfIcons.Folder,
                title = stringResource(R.string.local_music_folder),
                subtitle = LocalMediaRepository.selectedFolderLabel(localMusicFolderUri)
                    ?: stringResource(R.string.all_audio_folders),
                palette = palette,
                onClick = { localMusicFolderPicker.launch(null) },
            )
            if (localMusicFolderUri.isNotBlank()) {
                StorageRowDivider(palette)
                StorageActionRow(
                    icon = SfIcons.LibraryMusic,
                    title = stringResource(R.string.use_all_audio_folders),
                    subtitle = stringResource(R.string.use_all_audio_folders_subtitle),
                    palette = palette,
                    onClick = { AppSettings.setLocalMusicFolderUri("") },
                )
            }
            StorageRowDivider(palette)
            StorageSwitchRow(
                icon = SfIcons.FilterAlt,
                title = stringResource(R.string.filter_non_music_audio),
                subtitle = stringResource(R.string.filter_non_music_audio_subtitle),
                checked = filterNonMusicAudio,
                onCheckedChange = AppSettings::setFilterNonMusicAudio,
                palette = palette,
            )
        }
    }

    if (showDownloadQualityDialog) {
        DownloadQualityPickerDialog(
            selected = downloadQuality,
            palette = palette,
            onSelect = { quality ->
                AppSettings.setDownloadQuality(quality)
                showDownloadQualityDialog = false
            },
            onDismiss = { showDownloadQualityDialog = false },
        )
    }

    if (confirmClearSongCache) {
        CleanConfirmationAlert(
            title = stringResource(R.string.clear_song_cache_title),
            description = stringResource(R.string.clear_song_cache_warning),
            confirmLabel = stringResource(R.string.clear),
            onConfirm = {
                confirmClearSongCache = false
                busyClearing = true
                AudioCache.clear {
                    Toast.makeText(
                        context,
                        context.getString(R.string.song_cache_cleared),
                        Toast.LENGTH_SHORT,
                    ).show()
                    refreshTick++
                    busyClearing = false
                }
            },
            onDismiss = { confirmClearSongCache = false },
            destructive = true,
        )
    }
}

@Composable
private fun OverallStorageCard(
    usage: StorageUsageSnapshot?,
    palette: MelodicSettingsPalette,
) {
    StorageCardColumn(palette = palette) {
        Text(
            text = stringResource(R.string.melodic_storage_general),
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))
        UsageBar(
            parts = listOf(
                BarPart(SoundChordGreen, usage?.soundChordTotalBytes ?: 0L),
                BarPart(OthersGrey, usage?.othersUsedBytes ?: 0L),
            ),
            total = usage?.deviceTotalBytes ?: 0L,
            trackColor = if (palette.isLight) StorageTrackLight else StorageTrackDark,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            LegendSwatch(SoundChordGreen)
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.melodic_storage_legend_soundchord),
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(16.dp))
            LegendSwatch(OthersGrey)
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.melodic_storage_legend_other),
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (usage != null) {
                Text(
                    text = stringResource(R.string.melodic_storage_free, formatSize(usage.deviceFreeBytes)),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun BreakdownStorageCard(
    usage: StorageUsageSnapshot?,
    palette: MelodicSettingsPalette,
) {
    StorageCardColumn(palette = palette) {
        Text(
            text = stringResource(R.string.melodic_storage_app_usage),
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))
        UsageBar(
            parts = listOf(
                BarPart(CacheOrange, usage?.cacheBytes ?: 0L),
                BarPart(SoundChordGreen, usage?.downloadsAndLocalBytes ?: 0L),
                BarPart(AppDataBlue, usage?.appAndDbBytes ?: 0L),
            ),
            total = usage?.soundChordTotalBytes ?: 0L,
            trackColor = if (palette.isLight) StorageTrackLight else StorageTrackDark,
        )
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LegendRow(
                color = CacheOrange,
                label = stringResource(R.string.melodic_storage_legend_cache),
                size = usage?.let { formatSize(it.cacheBytes) },
                palette = palette,
            )
            LegendRow(
                color = SoundChordGreen,
                label = stringResource(R.string.melodic_storage_legend_downloads_local),
                size = usage?.let { formatSize(it.downloadsAndLocalBytes) },
                palette = palette,
            )
            LegendRow(
                color = AppDataBlue,
                label = stringResource(R.string.melodic_storage_legend_database_data),
                size = usage?.let { formatSize(it.appAndDbBytes) },
                palette = palette,
            )
        }
    }
}

@Composable
private fun CacheLimitCard(
    limitMb: Int,
    limitLabel: String,
    subtitle: String,
    onLimitChange: (Int) -> Unit,
    palette: MelodicSettingsPalette,
) {
    StorageCardColumn(palette = palette) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(palette.iconCircleBg),
            ) {
                Icon(
                    imageVector = SfIcons.Storage,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.song_cache_limit),
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = limitLabel,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(12.dp))
        StepSlider(
            steps = CacheLimitStepsMb,
            value = limitMb,
            onValueChange = onLimitChange,
            palette = palette,
        )
        Row(Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)) {
            Text(
                text = "512 MB",
                color = palette.textMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.song_cache_unlimited),
                color = palette.textMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            color = palette.textSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun StorageCardColumn(
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        content = content,
    )
}

@Composable
private fun UsageBar(
    parts: List<BarPart>,
    total: Long,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val grow = remember { Animatable(0f) }
    val ready = total > 0
    LaunchedEffect(ready) {
        if (ready) grow.animateTo(1f, tween(900, easing = EmphasizedEasing))
    }
    val fractions = parts.map { part ->
        animateFloatAsState(
            targetValue = if (total > 0) (part.bytes.toFloat() / total).coerceIn(0f, 1f) else 0f,
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 120f),
            label = "usageBarPart",
        )
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(trackColor)
            .drawBehind {
                val minSliver = 3.dp.toPx()
                var x = 0f
                parts.forEachIndexed { i, part ->
                    if (part.bytes <= 0L) return@forEachIndexed
                    val width = (fractions[i].value * size.width).coerceAtLeast(minSliver) * grow.value
                    drawRect(
                        color = part.color,
                        topLeft = Offset(x, 0f),
                        size = Size(width.coerceAtMost(size.width - x), size.height),
                    )
                    x += width
                }
            },
    )
}

@Composable
private fun LegendSwatch(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color),
    )
}

@Composable
private fun LegendRow(
    color: Color,
    label: String,
    size: String?,
    palette: MelodicSettingsPalette,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        LegendSwatch(color)
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (size != null) {
            Spacer(Modifier.width(8.dp))
            AnimatedContent(
                targetState = size,
                transitionSpec = {
                    (slideInVertically { it / 2 } + fadeIn()).togetherWith(slideOutVertically { -it / 2 } + fadeOut())
                },
                label = "legendSize",
            ) { shown ->
                Text(
                    text = shown,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun StepSlider(
    steps: List<Int>,
    value: Int,
    onValueChange: (Int) -> Unit,
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val index = steps.indexOf(value).takeIf { it >= 0 }
        ?: steps.indices.minBy { i ->
            if (steps[i] < 0 || value < 0) Int.MAX_VALUE else abs(steps[i] - value)
        }
    val last = (steps.size - 1).toFloat()
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    val settled by animateFloatAsState(
        targetValue = index / last,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "sliderFill",
    )
    val held by animateFloatAsState(
        targetValue = if (dragFraction >= 0f) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "sliderHeld",
    )
    val currentIndex by rememberUpdatedState(index)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val density = LocalDensity.current
    val pillPx = with(density) { SliderHeight.toPx() }
    val trackColor = if (palette.isLight) StorageTrackLight else StorageTrackDark
    val fillColor = if (palette.isLight) Color(0xFF111113) else Color.White
    val gripColor = if (palette.isLight) Color.White.copy(alpha = 0.7f) else palette.cardBg.copy(alpha = 0.65f)
    val dotColor = if (palette.isLight) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.35f)

    fun fractionAt(x: Float, width: Int): Float =
        if (width <= pillPx) 0f else ((x - pillPx / 2f) / (width - pillPx)).coerceIn(0f, 1f)

    fun pick(fraction: Float) {
        val i = (fraction * last).roundToInt().coerceIn(0, steps.lastIndex)
        if (i != currentIndex) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnChange(steps[i])
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(SliderHeight + 8.dp)
            .pointerInput(steps) {
                detectTapGestures { pick(fractionAt(it.x, size.width)) }
            }
            .pointerInput(steps) {
                detectHorizontalDragGestures(
                    onDragStart = { dragFraction = fractionAt(it.x, size.width) },
                    onDragEnd = { dragFraction = -1f },
                    onDragCancel = { dragFraction = -1f },
                ) { change, _ ->
                    dragFraction = fractionAt(change.position.x, size.width)
                    pick(dragFraction)
                }
            }
            .drawBehind {
                val height = pillPx + 6.dp.toPx() * held
                val top = (size.height - height) / 2f
                val centerY = size.height / 2f
                val round = CornerRadius(height / 2f)
                val fraction = if (dragFraction >= 0f) dragFraction else settled
                val fill = pillPx + fraction * (size.width - pillPx)
                val gripX = fill - pillPx / 2f
                drawRoundRect(trackColor, Offset(0f, top), Size(size.width, height), round)
                drawRoundRect(fillColor, Offset(0f, top), Size(fill, height), round)
                for (i in steps.indices) {
                    val x = pillPx / 2f + i / last * (size.width - pillPx)
                    if (x > gripX + pillPx * 0.5f) {
                        drawCircle(dotColor, radius = 2.dp.toPx(), center = Offset(x, centerY))
                    }
                }
                val gripWidth = 3.dp.toPx()
                val gripHeight = height * 0.42f
                drawRoundRect(
                    color = gripColor,
                    topLeft = Offset(gripX - gripWidth / 2f, centerY - gripHeight / 2f),
                    size = Size(gripWidth, gripHeight),
                    cornerRadius = CornerRadius(gripWidth / 2f),
                )
            },
    )
}

@Composable
private fun StorageActionButton(
    label: String,
    onClick: () -> Unit,
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
    detail: String? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(CircleShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            color = if (danger) StorageDangerRed else palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        if (!detail.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = detail,
                color = palette.textSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun formatCacheStepLabel(mb: Int): String = when {
    mb < 0 -> stringResource(R.string.song_cache_unlimited)
    mb < 1024 -> "$mb MB"
    else -> {
        val gb = mb / 1024f
        if (gb == gb.toInt().toFloat()) "${gb.toInt()} GB" else "%.1f GB".format(Locale.ROOT, gb)
    }
}

private fun percentOf(part: Long, total: Long): String {
    if (total <= 0L) return "0%"
    val p = part * 100.0 / total
    return when {
        p <= 0.0 -> "0%"
        p < 0.1 -> "<0.1%"
        p < 10.0 -> String.format(Locale.ROOT, "%.1f%%", p)
        else -> "${p.toInt()}%"
    }
}

private fun formatSize(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.coerceAtLeast(0L).toDouble()
    var unit = 0
    while (value >= 1000 && unit < units.lastIndex) {
        value /= 1000
        unit++
    }
    val number = if (value >= 10 || unit == 0) value.roundToInt().toString() else String.format(Locale.ROOT, "%.1f", value)
    return "$number ${units[unit]}"
}

private fun measureStorageUsage(context: Context): StorageUsageSnapshot {
    val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    val deviceTotal = stat?.totalBytes ?: 0L
    val deviceFree = stat?.availableBytes ?: 0L

    val audioCacheDir = File(context.noBackupFilesDir, "audio_cache")
    val audioCacheBytes = sizeOfDir(audioCacheDir)
    val imageCacheDirBytes = sizeOfDir(File(context.cacheDir, "image_cache"))
    val coilDiskBytes = runCatching { SingletonImageLoader.get(context).diskCache?.size ?: 0L }.getOrDefault(0L)
    val cacheDirBytes = sizeOfDir(context.cacheDir)
    val codeCacheBytes = sizeOfDir(context.codeCacheDir)
    // image_cache lives inside cacheDir; take the max in case Coil reports slightly differently
    val totalCacheBytes = audioCacheBytes + (cacheDirBytes - imageCacheDirBytes + maxOf(imageCacheDirBytes, coilDiskBytes)).coerceAtLeast(0L) + codeCacheBytes

    val downloadsAndLocalBytes = measureDownloadedAndLocalMusicBytes(context)

    val dataDirBytes = sizeOfDir(context.dataDir)
    val apkBytes = runCatching {
        val info = context.applicationInfo
        (listOfNotNull(info.sourceDir) + info.splitSourceDirs.orEmpty()).sumOf { File(it).length() }
    }.getOrDefault(0L)
    val appAndDbBytes = (dataDirBytes - audioCacheBytes - cacheDirBytes - codeCacheBytes).coerceAtLeast(0L) + apkBytes

    return StorageUsageSnapshot(
        deviceTotalBytes = deviceTotal,
        deviceFreeBytes = deviceFree,
        cacheBytes = totalCacheBytes,
        downloadsAndLocalBytes = downloadsAndLocalBytes,
        appAndDbBytes = appAndDbBytes,
    )
}

private fun measureDownloadedAndLocalMusicBytes(context: Context): Long {
    var total = 0L
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(MediaStore.Audio.Media.SIZE)
            val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            val selectionArgs = arrayOf("%${DownloadStore.FOLDER}%")
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                while (cursor.moveToNext()) {
                    total += cursor.getLong(sizeCol).coerceAtLeast(0L)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val folder = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                DownloadStore.FOLDER,
            )
            total += sizeOfDir(folder)
        }
    }
    return total
}

private fun sizeOfDir(file: File?): Long {
    if (file == null || !file.exists()) return 0L
    return runCatching {
        file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }.getOrDefault(0L)
}

@Composable
private fun StorageRowDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 2.dp),
        thickness = 0.75.dp,
        color = palette.border,
    )
}

@Composable
private fun StorageActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String?,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    value: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun StorageSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: MelodicSettingsPalette,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    subtitle: String? = null,
    badge: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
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
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!badge.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = badge,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun DownloadQualityPickerDialog(
    selected: DownloadQuality,
    palette: MelodicSettingsPalette,
    onSelect: (DownloadQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(shape)
                .background(palette.cardBg)
                .border(0.75.dp, palette.border, shape)
                .padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.download_quality),
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))
            val options = DownloadQuality.entries.reversed()
            options.forEachIndexed { index, quality ->
                val isSelected = quality == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(quality) }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = quality.localizedQualityLabel(),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.quality_per_track, quality.detail, quality.perTrack),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    if (isSelected) {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (index < options.lastIndex) {
                    StorageRowDivider(palette)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.download_quality_dialog_subtitle),
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun DownloadQuality.localizedQualityLabel(): String = stringResource(
    when (this) {
        DownloadQuality.STANDARD -> R.string.standard
        DownloadQuality.HIGH -> R.string.high
        DownloadQuality.LOSSLESS -> R.string.lossless
    },
)
