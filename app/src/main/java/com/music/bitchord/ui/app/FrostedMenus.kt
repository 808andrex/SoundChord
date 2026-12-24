package com.music.bitchord.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.download.DownloadTarget
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.data.settings.LibraryViewType
import com.music.bitchord.data.settings.LocalMusicSort
import com.music.bitchord.data.settings.SongSort
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.components.OpticalLensPreset
import com.music.bitchord.ui.components.glassJelly
import com.music.bitchord.ui.components.opticalGlassBackdropSurface
import com.music.bitchord.ui.components.optimizedHazeEffect
import com.music.bitchord.ui.screens.localizedLabel
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.zIndex
import androidx.media3.session.MediaController
import com.music.bitchord.DETAIL_TITLE_DROP
import com.music.bitchord.TAB_EXPLORE
import com.music.bitchord.TAB_HOME
import com.music.bitchord.TAB_LIBRARY
import com.music.bitchord.TAB_RADIO
import com.music.bitchord.TAB_SEARCH
import com.music.bitchord.TOP_FADE_RAMP
import com.music.bitchord.TOP_FADE_START
import com.soundchord.features.recognition.data.MusicRecognitionService
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.listentogether.ServerConnectionState
import com.music.bitchord.data.model.Account
import com.music.bitchord.ui.components.BrowseTarget
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.ui.SearchSource
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.components.QueueActionNotice
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.search_addons_hint
import com.music.bitchord.sharedui.resources.search_hint
import com.music.bitchord.sharedui.resources.search_library_hint
import com.music.bitchord.sharedui.resources.spotify_logo
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.components.BottomFadeScrim
import com.music.bitchord.ui.player.BottomPlayerBar
import com.music.bitchord.ui.components.BottomTab
import com.music.bitchord.ui.components.FloatingBarsTapGuard
import com.music.bitchord.ui.components.floatingtabbar.FloatingTabBarScrollConnection
import com.music.bitchord.ui.components.FrostedTopBar
import com.music.bitchord.ui.components.TopBarGlassCircleButton
import com.music.bitchord.ui.icons.SfIcons
import com.soundchord.features.recognition.RecognitionFab
import org.jetbrains.compose.resources.painterResource
import com.music.bitchord.ui.components.SearchField
import com.music.bitchord.ui.components.TopBarAccountButton
import com.music.bitchord.ui.components.TopBarDownloadButton
import com.music.bitchord.ui.components.TopFadeBlur
import com.music.bitchord.ui.components.menuAnchor
import com.music.bitchord.ui.navigation.AppNavigator
import com.music.bitchord.ui.navigation.AppRoute
import com.music.bitchord.ui.player.PlayerDock
import com.music.bitchord.ui.player.PlayerSheetMotion
import com.music.bitchord.ui.player.rememberBottomPlayerBarActions
import com.music.bitchord.ui.player.rememberBottomPlayerBarState
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.theme.FLOATING_DIALOG_CORNER
import com.music.bitchord.ui.theme.TINTED_BORDER_WIDTH
import com.music.bitchord.ui.screens.sortedForDetail
import com.soundchord.features.icons.SoundChordIcons

internal fun tween(durationMillis: Int) =
    androidx.compose.animation.core.tween<Float>(durationMillis)

@Composable
internal fun LibrarySort.localizedLabel(): String = when (this) {
    LibrarySort.DEFAULT -> stringResource(R.string.sort_default)
    LibrarySort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    LibrarySort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
}

@Composable
internal fun SongSort.localizedLabel(): String = when (this) {
    SongSort.DEFAULT -> stringResource(R.string.sort_default)
    SongSort.TRACK_NUMBER -> stringResource(R.string.sort_track_number)
    SongSort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    SongSort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
    SongSort.DATE_ADDED_ASC -> stringResource(R.string.sort_date_added_oldest)
    SongSort.DATE_ADDED_DESC -> stringResource(R.string.sort_date_added)
}

@Composable
internal fun FrostedLibrarySortMenu(
    hazeState: HazeState,
    selected: LibrarySort,
    onSelect: (LibrarySort) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss, modifier = modifier) {
        LibrarySort.entries.forEach { option ->
            FrostedMenuRow(
                label = option.localizedLabel(),
                checked = option == selected,
                onClick = { onSelect(option) },
            )
        }
    }
}

@Composable
internal fun FrostedRadioFavoritesSortMenu(
    hazeState: HazeState,
    selected: LibrarySort,
    onSelect: (LibrarySort) -> Unit,
    onDismiss: () -> Unit,
) {
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss) {
        listOf(LibrarySort.DEFAULT, LibrarySort.TITLE_ASC, LibrarySort.TITLE_DESC).forEach { option ->
            FrostedMenuRow(
                label = option.localizedLabel(),
                checked = option == selected,
                onClick = { onSelect(option) },
            )
        }
    }
}

/**
 * The track-list sort menu, styled after the account switcher: a full-screen
 * scrim to catch the dismissal tap, and the options on a frosted panel that
 * blurs the page behind it. Composed here in the main hierarchy rather than
 * as a popup window — which is exactly what lets the haze see the content it
 * is blurring.
 */
@Composable
internal fun FrostedSortMenu(
    hazeState: HazeState,
    selected: SongSort,
    offerTrackNumber: Boolean = false,
    onSelect: (SongSort) -> Unit,
    onFlipDateDirection: () -> Unit,
    onDismiss: () -> Unit,
) {
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss) {
        val dateActive = selected == SongSort.DATE_ADDED_ASC ||
            selected == SongSort.DATE_ADDED_DESC
        val arrowRotation by animateFloatAsState(
            targetValue = if (selected == SongSort.DATE_ADDED_ASC) 180f else 0f,
            animationSpec = tween(durationMillis = 200),
            label = "dateAddedArrow",
        )
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { onFlipDateDirection() }
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.sort_date_added_toggle),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            if (dateActive) {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.rotate(arrowRotation),
                )
            }
        }
        SongSort.entries
            .filter { it != SongSort.DATE_ADDED_ASC && it != SongSort.DATE_ADDED_DESC }
            .filter { offerTrackNumber || it != SongSort.TRACK_NUMBER }
            .forEach { option ->
                FrostedMenuRow(
                    label = option.localizedLabel(),
                    checked = option == selected,
                    onClick = { onSelect(option) },
                )
            }
    }
}

/**
 * A device folder's menu, off the same button: list or grid for its tabs, then
 * its sort orders — the Files app's arrangement, view first and order under it.
 */
@Composable
internal fun FrostedFolderMenu(
    hazeState: HazeState,
    sort: LocalMusicSort,
    viewType: LibraryViewType,
    onSort: (LocalMusicSort) -> Unit,
    onToggleViewType: () -> Unit,
    onDismiss: () -> Unit,
) {
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss) {
        val grid = viewType == LibraryViewType.GRID
        FrostedMenuRow(
            label = stringResource(if (grid) R.string.switch_to_list_view else R.string.switch_to_grid_view),
            checked = false,
            onClick = onToggleViewType,
            icon = if (grid) BitChordIcons.ListView else BitChordIcons.GridView,
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        LocalMusicSort.entries.forEach { option ->
            FrostedMenuRow(
                label = option.localizedLabel(),
                checked = option == sort,
                onClick = { onSort(option) },
            )
        }
    }
}

@Composable
internal fun FrostedServerLibraryMenu(
    hazeState: HazeState,
    gridView: Boolean,
    albumFilter: String,
    sortOrder: Int,
    onToggleViewType: () -> Unit,
    onSelectAlbumFilter: (String) -> Unit,
    onSelectSortOrder: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss, modifier = modifier) {
        FrostedMenuRow(
            label = stringResource(if (gridView) R.string.switch_to_list_view else R.string.switch_to_grid_view),
            checked = false,
            onClick = onToggleViewType,
            icon = if (gridView) BitChordIcons.ListView else BitChordIcons.GridView,
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        FrostedMenuRow(
            label = stringResource(R.string.melodic_server_albums_recent),
            checked = albumFilter == "recent",
            onClick = { onSelectAlbumFilter("recent") },
        )
        FrostedMenuRow(
            label = stringResource(R.string.melodic_server_albums_frequent),
            checked = albumFilter == "frequent",
            onClick = { onSelectAlbumFilter("frequent") },
        )
        FrostedMenuRow(
            label = stringResource(R.string.melodic_server_albums_newest),
            checked = albumFilter == "newest",
            onClick = { onSelectAlbumFilter("newest") },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        FrostedMenuRow(
            label = stringResource(R.string.sort_default),
            checked = sortOrder == 0,
            onClick = { onSelectSortOrder(0) },
        )
        FrostedMenuRow(
            label = stringResource(R.string.sort_title_ascending),
            checked = sortOrder == 1,
            onClick = { onSelectSortOrder(1) },
        )
        FrostedMenuRow(
            label = stringResource(R.string.sort_title_descending),
            checked = sortOrder == 2,
            onClick = { onSelectSortOrder(2) },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        FrostedMenuRow(
            label = stringResource(R.string.retry),
            checked = false,
            onClick = onRefresh,
            icon = Icons.Rounded.Refresh,
        )
        FrostedMenuRow(
            label = stringResource(R.string.melodic_server_title),
            checked = false,
            onClick = onOpenServerSettings,
            icon = Icons.Rounded.Settings,
        )
    }
}

/** Compact frosted Liquid Glass import menu for the Apple Music Library header. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun FrostedLibraryImportMenu(
    hazeState: HazeState,
    onImportSpotify: () -> Unit,
    onImportAppleMusic: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(if (visualConfig.isLiquidGlass) FLOATING_DIALOG_CORNER else 14.dp)
    val surface = MaterialTheme.colorScheme.surface
    val scrimColor = MaterialTheme.colorScheme.scrim
    val dark = surface.luminance() < 0.5f
    val material = HazeMaterials.thin(surface)
    val style = remember(material, dark) {
        HazeStyle(
            backgroundColor = material.backgroundColor,
            tints = material.tints + HazeTint(
                if (dark) Color.Black.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.45f),
            ),
            blurRadius = material.blurRadius,
            noiseFactor = material.noiseFactor,
            fallbackTint = material.fallbackTint,
        )
    }

    val pop = remember { Animatable(if (reduceMotion) 1f else 0.35f) }
    val fade = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            fade.animateTo(1f, tween(120))
            pop.snapTo(1f)
        } else {
            launch { fade.animateTo(1f, tween(160, easing = FastOutSlowInEasing)) }
            launch { pop.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f)) }
        }
    }

    val closeWith: (() -> Unit) -> Unit = { after ->
        if (!closing) {
            closing = true
            scope.launch {
                if (reduceMotion) {
                    fade.animateTo(0f, tween(100))
                } else {
                    launch { fade.animateTo(0f, tween(160, easing = FastOutLinearInEasing)) }
                    pop.animateTo(0.6f, tween(180, easing = FastOutSlowInEasing))
                }
                after()
            }
        }
    }

    BackHandler(enabled = !closing) { closeWith(onDismiss) }

    Box(
        modifier
            .fillMaxSize()
            .drawBehind { drawRect(scrimColor.copy(alpha = 0.36f * fade.value.coerceIn(0f, 1f))) }
            .clickable(onClick = { closeWith(onDismiss) }),
        contentAlignment = Alignment.TopEnd,
    ) {
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = shape,
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 56.dp, end = 20.dp)
                .width(IntrinsicSize.Max)
                .graphicsLayer {
                    val s = if (reduceMotion) 1f else pop.value.coerceAtLeast(0f)
                    scaleX = s
                    scaleY = s
                    alpha = fade.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.85f, 0f)
                }
                .clip(shape)
                .then(
                    if (visualConfig.isTintedGlass) {
                        Modifier
                            .background(visualConfig.tintedBarSurface)
                            .border(TINTED_BORDER_WIDTH, visualConfig.tintedBarBorder, shape)
                    } else if (!visualConfig.blurEnabled || reduceDynamicBlur) {
                        Modifier
                            .background(visualConfig.solidBarSurface)
                            .border(
                                width = 0.5.dp,
                                color = if (!visualConfig.blurEnabled) {
                                    visualConfig.solidBarBorder
                                } else if (dark) {
                                    Color.White.copy(alpha = 0.14f)
                                } else {
                                    Color.Black.copy(alpha = 0.10f)
                                },
                                shape = shape,
                            )
                    } else {
                        Modifier.opticalGlassBackdropSurface(
                            shape = shape,
                            preset = OpticalLensPreset.MENU_PANEL,
                            hazeState = hazeState,
                            castShadow = true,
                        )
                    },
                )
                .clickable(onClick = {}),
        ) {
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) {
                            closeWith {
                                onDismiss()
                                onImportSpotify()
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(SharedRes.drawable.spotify_logo),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.library_import_from_spotify),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) {
                            closeWith {
                                onDismiss()
                                onImportAppleMusic()
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = SfIcons.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.library_import_from_apple_music),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** The scrim and frosted panel both top-bar menus are drawn on. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun FrostedMenuPanel(
    hazeState: HazeState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val shape = if (visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS) {
        RoundedCornerShape(FLOATING_DIALOG_CORNER)
    } else {
        MaterialTheme.shapes.extraLarge
    }
    val scrimColor = MaterialTheme.colorScheme.scrim

    val pop = remember { Animatable(if (reduceMotion) 1f else 0.35f) }
    val fade = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            fade.animateTo(1f, tween(120))
            pop.snapTo(1f)
        } else {
            launch { fade.animateTo(1f, tween(160, easing = FastOutSlowInEasing)) }
            launch { pop.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f)) }
        }
    }

    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                if (reduceMotion) {
                    fade.animateTo(0f, tween(100))
                } else {
                    launch { fade.animateTo(0f, tween(180, easing = FastOutLinearInEasing)) }
                    pop.animateTo(0.6f, tween(200, easing = FastOutSlowInEasing))
                }
                onDismiss()
            }
        }
    }

    BackHandler(enabled = !closing, onBack = close)

    Box(
        modifier
            .fillMaxSize()
            .drawBehind { drawRect(scrimColor.copy(alpha = 0.42f * fade.value.coerceIn(0f, 1f))) }
            .clickable(onClick = close),
        contentAlignment = Alignment.TopEnd,
    ) {
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = shape,
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 56.dp, end = 20.dp)
                .width(IntrinsicSize.Max)
                .graphicsLayer {
                    val s = if (reduceMotion) 1f else pop.value.coerceAtLeast(0f)
                    scaleX = s
                    scaleY = s
                    alpha = fade.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .clip(shape)
                .then(
                    if (visualConfig.isTintedGlass) {
                        Modifier
                            .background(visualConfig.tintedBarSurface)
                            .border(TINTED_BORDER_WIDTH, visualConfig.tintedBarBorder, shape)
                    } else if (!visualConfig.blurEnabled || reduceDynamicBlur) {
                        Modifier
                            .background(visualConfig.solidBarSurface)
                            .border(0.5.dp, visualConfig.solidBarBorder, shape)
                    } else {
                        Modifier.opticalGlassBackdropSurface(
                            shape = shape,
                            preset = OpticalLensPreset.MENU_PANEL,
                            hazeState = hazeState,
                            castShadow = true,
                        )
                    },
                )
                .clickable(onClick = {}),
        ) {
            Column(Modifier.padding(vertical = 8.dp), content = content)
        }
    }
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun historyDialogSurface(hazeState: HazeState, reduceDynamicBlur: Boolean): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    val shape = if (visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS) {
        RoundedCornerShape(FLOATING_DIALOG_CORNER)
    } else {
        RoundedCornerShape(14.dp)
    }
    return Modifier
        .clip(shape)
        .then(
            if (visualConfig.isTintedGlass) {
                Modifier
                    .background(visualConfig.tintedBarSurface)
                    .border(TINTED_BORDER_WIDTH, visualConfig.tintedBarBorder, shape)
            } else if (!visualConfig.blurEnabled || reduceDynamicBlur) {
                Modifier
                    .background(visualConfig.solidBarSurface)
                    .border(0.5.dp, visualConfig.solidBarBorder, shape)
            } else {
                val opaqueSmoke = if (visualConfig.darkTheme) Color(0xFF16161C) else Color(0xFFF6F6FA)
                Modifier
                    .background(opaqueSmoke, shape)
                    .border(0.5.dp, visualConfig.solidBarBorder, shape)
            },
        )
}

/** One option on a frosted menu: its label, and a tick or [icon] at the end. */
@Composable
internal fun FrostedMenuRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (checked) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        } else if (icon != null) {
            Spacer(Modifier.width(16.dp))
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * [content] in a recompose scope of its own, so state read inside it
 * recomposes it alone rather than everything it is written in.
 */
@Composable
internal fun Isolated(content: @Composable () -> Unit) = content()

@OptIn(ExperimentalMaterial3Api::class)
@Immutable
internal data class BitChordChromeState(
    val detail: DetailPage?,
    val isLocalDetail: Boolean,
    val isReleaseDetail: Boolean,
    val detailPalette: ArtworkPalette,
    val glassActive: Boolean,
    val progressiveBlur: Boolean,
    val reduceDynamicBlur: Boolean,
    val hazeState: HazeState,
    val detailListStates: MutableMap<String, LazyListState>,
    val homeListState: LazyListState,
    val route: AppRoute?,
    val selectedTab: Int,
    val tabs: List<BottomTab>,
    val recognitionOpen: Boolean,
    val detailActiveShelf: HomeShelf?,
    val selectedMoodGenre: MoodGenre?,
    val replayScrolled: Boolean,
    val detailScrolled: Boolean,
    val scrolled: Boolean,
    val currentFeed: MainViewModel.Feed?,
    val refreshing: Set<Any?>,
    val currentPull: PullToRefreshState?,
    val radioSubpageBack: (() -> Unit)?,
    val searchFocusRequested: Boolean,
    val query: String,
    val searchSource: SearchSource,
    val partyServerStatus: ServerConnectionState,
    val updateNotice: AppUpdateChecker.UpdateInfo?,
    val signedIn: Boolean,
    val recognitionHistory: List<Any>,
    val radioHistory: List<Any>,
    val account: Account?,
    val detailSearching: Boolean,
    val recognitionFabVisible: Boolean,
    val playerSong: Song?,
    val isPlaying: Boolean,
    val playPauseBusy: Boolean,
    val playbackPosition: PlaybackPosition,
    val durationMs: Long,
    val controlsLocked: Boolean,
    val reducePlayerMotion: Boolean,
    val queueNotice: QueueActionNotice?,
    val navBarScroll: FloatingTabBarScrollConnection,
    val activeDock: PlayerDock?,
    val playerSheetMotion: PlayerSheetMotion,
    val librarySort: LibrarySort,
    val songSort: SongSort,
    val navigator: AppNavigator,
)

@Immutable
internal data class BitChordChromeActions(
    val onGoBack: () -> Unit,
    val onResetRecognition: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onSubmitSearch: () -> Unit,
    val onSearchFocusHandled: () -> Unit,
    val onShowUpdateDialog: () -> Unit,
    val onPushRoute: (AppRoute) -> Unit,
    val onLoadHistory: () -> Unit,
    val onSetLibrarySort: (LibrarySort) -> Unit,
    val onToggleDetailSearching: () -> Unit,
    val onOpenFolderMenu: () -> Unit,
    val onOpenSongSortMenu: () -> Unit,
    val onOpenBrowseMenu: (BrowseTarget) -> Unit,
    val onDownloadIdFor: (String?) -> String?,
    val onShareArtist: (DetailPage) -> Unit,
    val onShowRecognitionHistoryClearConfirmation: () -> Unit,
    val onShowRadioHistoryClearConfirmation: () -> Unit,
    val onAccountClick: () -> Unit,
    val onSwipeProfile: (Boolean) -> Boolean,
    val onRecognitionOpen: () -> Unit,
    val onTabSelected: (Int) -> Unit,
    val onTogglePlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onExpandPlayer: () -> Unit,
    val onShowHostOnlyNotice: () -> Unit,
    val onActiveTabTap: () -> Unit = {},
    val onToggleLike: (Song) -> Unit = {},
    val likeStatusOf: (Song) -> LikeStatus = { LikeStatus.INDIFFERENT },
    val onOpenSongMenu: (Song) -> Unit = {},
    val onShareSong: (Song) -> Unit = {},
    val onStartDownload: (List<Song>, DownloadTarget?) -> Unit = { _, _ -> },
    val onDeleteDownload: (Song) -> Unit = {},
    val onNewPlaylist: () -> Unit = {},
    val onShowSpotifyImport: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BitChordChrome(
    state: BitChordChromeState,
    actions: BitChordChromeActions,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    var librarySortMenuOpen by remember { mutableStateOf(false) }
    var libraryImportMenuOpen by remember { mutableStateOf(false) }
    val appleMusicLibraryLayout by AppSettings.appleMusicLibraryLayout.collectAsStateWithLifecycle()
    val showAppleMusicLibraryActions = appleMusicLibraryLayout &&
        !state.recognitionOpen &&
        state.route == null &&
        state.detail == null &&
        state.selectedTab == TAB_LIBRARY
    LaunchedEffect(showAppleMusicLibraryActions) {
        if (!showAppleMusicLibraryActions) libraryImportMenuOpen = false
    }
    val searchFieldFocus = remember { FocusRequester() }

    val isDetailVisible = state.detail != null &&
        (state.detail.type == BrowseType.ALBUM ||
            state.detail.type == BrowseType.PLAYLIST ||
            state.detail.type == BrowseType.ARTIST) &&
        !state.isLocalDetail
    val isLiquidGlassDetail = isDetailVisible && visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
    val chromePageColor = when {
        isLiquidGlassDetail -> state.detailPalette.wash
        isDetailVisible -> state.detailPalette.background
        else -> MaterialTheme.colorScheme.background
    }

    val detailListState = state.detail
        ?.takeIf { isDetailVisible }
        ?.let { state.detailListStates.getOrPut(it.browseId) { LazyListState() } }
    val artistListState = detailListState?.takeIf { state.detail?.type == BrowseType.ARTIST }
    val homeHeadingVisible = state.route == null && state.detail == null && state.selectedTab == TAB_HOME
    val headerListState = when {
        isLiquidGlassDetail -> detailListState
        artistListState != null -> artistListState
        homeHeadingVisible -> state.homeListState
        else -> null
    }
    val useDetailFade = isLiquidGlassDetail || artistListState != null
    val fadeStart = if (useDetailFade) TOP_FADE_START else 0f
    val fadeRamp = if (useDetailFade) TOP_FADE_RAMP else 1f
    val topFadeAlphaState = remember(headerListState, fadeStart, fadeRamp) {
        derivedStateOf {
            val list = headerListState ?: return@derivedStateOf 1f
            if (list.firstVisibleItemIndex > 0) return@derivedStateOf 1f
            val header = list.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == 0 }?.size?.toFloat()
                ?: return@derivedStateOf 0f
            ((list.firstVisibleItemScrollOffset - header * fadeStart) /
                (header * fadeRamp)).coerceIn(0f, 1f)
        }
    }
    val detailTitleDropPx = with(LocalDensity.current) { DETAIL_TITLE_DROP.toPx() }
    val detailTitleAlphaProvider: () -> Float = remember(detailListState, detailTitleDropPx, isLiquidGlassDetail) {
        {
            val list = detailListState
            if (!isLiquidGlassDetail || list == null) {
                0f
            } else if (list.firstVisibleItemIndex > 0) {
                1f
            } else {
                val start = detailTitleDropPx * 0.62f
                val span = (detailTitleDropPx * 0.38f).coerceAtLeast(1f)
                ((list.firstVisibleItemScrollOffset - start) / span).coerceIn(0f, 1f)
            }
        }
    }

    val isMelodicHomeTab = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        !state.recognitionOpen &&
        state.route == null &&
        state.detail == null &&
        state.selectedMoodGenre == null &&
        state.selectedTab == TAB_HOME
    val isMelodicSearchTab = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        !state.recognitionOpen &&
        state.route == null &&
        state.detail == null &&
        state.selectedMoodGenre == null &&
        state.selectedTab == TAB_SEARCH
    val isMelodicLibraryTab = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        !state.recognitionOpen &&
        state.route == null &&
        state.detail == null &&
        state.selectedMoodGenre == null &&
        state.selectedTab == com.music.bitchord.TAB_LIBRARY
    val isMelodicArtistPage = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        state.route == null && state.detail?.type == BrowseType.ARTIST
    val isMelodicAlbumPage = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        state.route == null && state.detail?.type == BrowseType.ALBUM && !state.isLocalDetail
    val isMelodicPlaylistPage = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        state.route == null && state.detail?.type == BrowseType.PLAYLIST
    val isMelodicSubpage = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        (state.route is AppRoute.MoodGenreDetail || state.route is AppRoute.LibraryShowAll || state.selectedMoodGenre != null || isMelodicArtistPage || isMelodicAlbumPage)
    val isMelodicGenreDetail = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        (state.route is AppRoute.MoodGenreDetail || state.selectedMoodGenre != null)
    val melodicSection = (state.route as? AppRoute.SettingsSection)?.category
    val isLiquidGlassServerLibrary = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS &&
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_SERVER_LIBRARY
    var serverMenuOpen by remember { mutableStateOf(false) }
    val serverSearchOpen by com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.searchOpen.collectAsStateWithLifecycle()
    val serverGridView by com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.gridView.collectAsStateWithLifecycle()
    val serverAlbumFilter by com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.albumFilter.collectAsStateWithLifecycle()
    val serverSortOrder by com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.sortOrder.collectAsStateWithLifecycle()
    LaunchedEffect(isLiquidGlassServerLibrary) {
        if (!isLiquidGlassServerLibrary) serverMenuOpen = false
    }
    val isUnifiedSettingsPage = state.route == AppRoute.Settings ||
        state.route == AppRoute.About ||
        state.route == AppRoute.DevSpace ||
        state.route == AppRoute.Licenses ||
        state.route == AppRoute.HomeContentSettings ||
        state.route == AppRoute.Equalizer ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.AUDIO_REPRODUCTION ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_AUDIO_FX ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_STAGE ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_MIXER ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_TRANSITION ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_DAC_OUTPUT ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_AUDIO_QUALITY ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_PLAYBACK ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.PLAYER_LYRICS ||
        (state.route as? AppRoute.SettingsChoice)?.choice == com.music.bitchord.ui.screens.SettingsChoiceKind.COVER_ANIMATION ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_PERSONALIZATION ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_GESTURES ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_STORAGE ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_INTEGRATIONS ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_YOUTUBE_MUSIC ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_SPOTIFY ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_LISTENBRAINZ ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_SERVER ||
        (melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_SERVER_LIBRARY && !isLiquidGlassServerLibrary) ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.MELODIC_BACKUP_REPLAY ||
        melodicSection == com.music.bitchord.ui.screens.SettingsCategory.LANGUAGE_PERFORMANCE ||
        state.route == AppRoute.DriveBackup ||
        state.route == AppRoute.DriveDevices ||
        state.route == AppRoute.Discord ||
        state.route == AppRoute.Spotify
    val isMelodicStandaloneSubpage = isUnifiedSettingsPage || (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        (state.route == AppRoute.ListenTogether || state.route == AppRoute.MelodicProfile || isMelodicGenreDetail || state.route is AppRoute.LibraryShowAll || state.route == AppRoute.History || state.route == AppRoute.Replay || state.route == AppRoute.ReplayYearDetail || isMelodicAlbumPage || isMelodicPlaylistPage))

    Box(modifier) {
        if (!isMelodicHomeTab && !isMelodicSearchTab && !isMelodicLibraryTab && !isMelodicStandaloneSubpage) {
            val useScrimOnlyTopFade = !visualConfig.blurEnabled ||
                state.reduceDynamicBlur ||
                !state.glassActive ||
                !state.progressiveBlur ||
                (visualConfig.isLiquidGlass && visualConfig.glassChromeEnabled)
            if (useScrimOnlyTopFade) {
                BottomFadeScrim(
                    pageColor = chromePageColor,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .rotate(180f)
                        .graphicsLayer { alpha = topFadeAlphaState.value },
                )
            } else {
                TopFadeBlur(
                    hazeState = state.hazeState,
                    pageColor = chromePageColor,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { alpha = topFadeAlphaState.value },
                )
            }

            FrostedTopBar(
            title = if (state.recognitionOpen) {
                stringResource(com.soundchord.features.R.string.recognition_title)
            } else when (val r = state.route) {
                AppRoute.Spotify -> stringResource(R.string.spotify)
                AppRoute.Downloads -> stringResource(R.string.downloads)
                AppRoute.Discord -> "Discord"
                AppRoute.History -> stringResource(R.string.history)
                AppRoute.RecognitionHistory -> stringResource(R.string.recognition_history_title)
                AppRoute.RadioHistory -> stringResource(com.soundchord.features.R.string.radio_history_title)
                AppRoute.RadioFavorites -> stringResource(com.soundchord.features.R.string.radio_favourites)
                is AppRoute.LibraryShowAll -> when (r.shelf.title) {
                    com.music.bitchord.data.YtMusicRepository.PLAYLISTS_SHELF -> stringResource(R.string.library_category_playlists)
                    com.music.bitchord.data.YtMusicRepository.ARTISTS_SHELF -> stringResource(R.string.library_category_artists)
                    com.music.bitchord.data.YtMusicRepository.ALBUMS_SHELF -> stringResource(R.string.library_category_albums)
                    com.music.bitchord.data.YtMusicRepository.PODCASTS_SHELF -> stringResource(R.string.library_category_podcasts)
                    else -> r.shelf.title
                }
                is AppRoute.ArtistShelf -> r.shelf.title
                is AppRoute.LibraryArtistAlbums -> r.artist.title
                AppRoute.Moods -> stringResource(R.string.find_your_mood)
                AppRoute.AccountScrobbling -> stringResource(R.string.account_scrobbling)
                AppRoute.Sources -> stringResource(R.string.sources)
                AppRoute.ListenTogether -> stringResource(R.string.listen_together)
                AppRoute.WearOs -> stringResource(R.string.wear_os_page_title)
                AppRoute.DriveBackup -> stringResource(R.string.drive_backup_title)
                AppRoute.DriveDevices -> stringResource(R.string.drive_devices_title)
                AppRoute.Equalizer -> stringResource(R.string.equalizer)
                AppRoute.Settings -> stringResource(R.string.settings)
                AppRoute.About -> stringResource(R.string.settings_category_about)
                AppRoute.DevSpace -> stringResource(R.string.dev_playground_title)
                AppRoute.Licenses -> stringResource(R.string.about_licenses)
                AppRoute.HomeContentSettings -> stringResource(R.string.home_content_settings_title)
                AppRoute.MelodicProfile -> ""
                is AppRoute.SettingsSection -> if (isLiquidGlassServerLibrary) "" else stringResource(r.category.title)
                is AppRoute.SettingsChoice -> stringResource(r.choice.title)
                AppRoute.EqualizerPresets -> stringResource(R.string.equalizer_preset)
                AppRoute.Replay -> stringResource(R.string.replay)
                AppRoute.ReplayYearDetail -> stringResource(R.string.replay)
                AppRoute.ExploreMoodsGenres -> stringResource(R.string.explore_moods_genres)
                is AppRoute.MoodGenreDetail -> r.mood.title
                AppRoute.ExploreCharts -> stringResource(R.string.explore_charts_rankings)
                null -> when {
                    state.detail != null && state.detailActiveShelf != null -> state.detailActiveShelf.title
                    state.detail != null -> state.detail.title
                    state.selectedMoodGenre != null -> state.selectedMoodGenre.title
                    else -> state.tabs[state.selectedTab].let {
                        if (it.label == "Play") stringResource(R.string.listen_now) else it.label
                    }
                }
            },
            transparentBackdrop = true,
            opaqueBackdrop = (state.route == AppRoute.Settings || state.route == AppRoute.About || state.route == AppRoute.DevSpace || state.route == AppRoute.Licenses || state.route == AppRoute.HomeContentSettings || state.route is AppRoute.SettingsSection) && !isLiquidGlassServerLibrary,
            artworkPageChrome = true,
            melodicBackButton = isMelodicSubpage,
            backButtonHazeState = state.hazeState,
            centeredTitle = state.recognitionOpen || state.route == AppRoute.History ||
                state.route == AppRoute.RecognitionHistory || state.route == AppRoute.RadioHistory,
            floatingTitle = state.detail?.title?.takeIf {
                isLiquidGlassDetail && state.detailActiveShelf == null && !state.recognitionOpen && state.route == null
            },
            floatingTitleAlpha = detailTitleAlphaProvider,
            trailingTitle = if (state.detail != null && state.detailActiveShelf != null) state.detail.title else null,
            scrolled = {
                when {
                    isLiquidGlassServerLibrary -> false
                    state.recognitionOpen -> true
                    state.route == AppRoute.Replay -> state.replayScrolled
                    state.route != null -> true
                    state.detail != null && state.detailActiveShelf != null -> true
                    state.detail != null -> state.detailScrolled
                    state.selectedMoodGenre != null -> true
                    else -> state.scrolled || state.selectedTab == TAB_SEARCH
                }
            },
            refreshing = state.currentFeed != null && state.currentFeed in state.refreshing,
            pullFraction = { state.currentPull?.distanceFraction ?: 0f },
            onBack = when {
                isMelodicArtistPage -> null
                state.recognitionOpen -> ({ actions.onResetRecognition() })
                state.selectedTab == TAB_RADIO && state.route == null && state.radioSubpageBack != null -> state.radioSubpageBack
                state.route != null || state.detail != null || state.selectedMoodGenre != null -> actions.onGoBack
                else -> null
            },
            modifier = Modifier.align(Alignment.TopCenter).zIndex(1f),
            accessory = if (
                state.selectedTab == TAB_SEARCH && state.route == null && state.detail == null && state.selectedMoodGenre == null
            ) {
                {
                    val keyboard = LocalSoftwareKeyboardController.current
                    LaunchedEffect(state.searchFocusRequested) {
                        if (state.searchFocusRequested) {
                            searchFieldFocus.requestFocus()
                            keyboard?.show()
                            actions.onSearchFocusHandled()
                        }
                    }
                    SearchField(
                        query = state.query,
                        onQueryChange = actions.onQueryChange,
                        onSubmit = actions.onSubmitSearch,
                        focusRequester = searchFieldFocus,
                        placeholder = org.jetbrains.compose.resources.stringResource(
                            if (state.searchSource == SearchSource.LIBRARY) {
                                SharedRes.string.search_library_hint
                            } else if (state.searchSource == SearchSource.ADDONS) {
                                SharedRes.string.search_addons_hint
                            } else {
                                SharedRes.string.search_hint
                            },
                        ),
                    )
                }
            } else null,
            leadingActions = if (showAppleMusicLibraryActions) {
                {
                    TopBarGlassCircleButton(
                        onClick = actions.onNewPlaylist,
                        hazeState = state.hazeState,
                    ) { contentColor ->
                        Icon(
                            imageVector = SfIcons.AddToPlaylist,
                            contentDescription = stringResource(R.string.new_playlist),
                            tint = contentColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    TopBarGlassCircleButton(
                        onClick = { libraryImportMenuOpen = !libraryImportMenuOpen },
                        hazeState = state.hazeState,
                    ) { contentColor ->
                        Icon(
                            imageVector = Icons.Outlined.CloudDownload,
                            contentDescription = stringResource(R.string.library_import_music),
                            tint = contentColor,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            } else null,
            actions = {
                if (!isMelodicArtistPage) {
                if (state.route == AppRoute.ListenTogether) {
                    val pillShape = RoundedCornerShape(percent = 50)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .then(
                                if (visualConfig.isEditorialMinimal) {
                                    Modifier
                                        .padding(end = 4.dp)
                                        .clip(pillShape)
                                        .background(visualConfig.editorialBackground)
                                        .border(0.5.dp, visualConfig.editorialDivider, pillShape)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                } else {
                                    Modifier.padding(horizontal = 8.dp)
                                },
                            ),
                    ) {
                        when (val serverState = state.partyServerStatus) {
                            is ServerConnectionState.CustomFallback -> {
                                Icon(
                                    Icons.Rounded.CloudOff,
                                    contentDescription = stringResource(R.string.listen_together_top_bar_fallback, stringResource(R.string.listen_together_ping, serverState.latencyMs)),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.listen_together_ping, serverState.latencyMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                )
                            }
                            is ServerConnectionState.CustomOnline -> {
                                Text(
                                    text = stringResource(R.string.listen_together_ping, serverState.latencyMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                            is ServerConnectionState.DefaultOnline -> {
                                Text(
                                    text = stringResource(R.string.listen_together_ping, serverState.latencyMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                            ServerConnectionState.Checking -> {
                                Text(
                                    text = stringResource(R.string.listen_together_server_checking),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            ServerConnectionState.Offline -> {
                                Text(
                                    text = stringResource(R.string.listen_together_server_offline_dash),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (!state.recognitionOpen && state.route == null && state.detail == null && state.selectedTab == TAB_HOME) {
                    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
                    state.updateNotice?.let { update ->
                        IconButton(onClick = actions.onShowUpdateDialog) {
                            Icon(
                                Icons.Rounded.Upgrade,
                                contentDescription = stringResource(R.string.update_available, update.version),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (!hideRecents) {
                        IconButton(
                            onClick = {
                                actions.onPushRoute(AppRoute.History)
                                actions.onLoadHistory()
                            },
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = stringResource(R.string.history),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                if (!(state.route != null && AppRoute.Settings in state.navigator)) {
                    if (state.recognitionOpen) {
                        IconButton(
                            onClick = {
                                actions.onResetRecognition()
                                actions.onPushRoute(AppRoute.RecognitionHistory)
                            },
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = stringResource(R.string.recognition_history_title),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (state.route is AppRoute.LibraryShowAll && !isMelodicSubpage) {
                        Box {
                            IconButton(onClick = { librarySortMenuOpen = true }) {
                                Icon(
                                    Icons.Rounded.Sort,
                                    contentDescription = stringResource(R.string.sort_library),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (visualConfig.visualTheme != AppVisualTheme.LIQUID_GLASS) {
                                DropdownMenu(
                                    expanded = librarySortMenuOpen,
                                    onDismissRequest = { librarySortMenuOpen = false },
                                ) {
                                    LibrarySort.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.localizedLabel()) },
                                            trailingIcon = if (option == state.librarySort) {
                                                { Icon(Icons.Rounded.Check, contentDescription = null) }
                                            } else null,
                                            onClick = {
                                                actions.onSetLibrarySort(option)
                                                librarySortMenuOpen = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.route == AppRoute.RadioFavorites) {
                        IconButton(onClick = actions.onToggleDetailSearching) {
                            Icon(
                                if (state.detailSearching) Icons.Rounded.Close else BitChordIcons.Search,
                                contentDescription = stringResource(
                                    if (state.detailSearching) R.string.close_search else R.string.search_this_list,
                                ),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = actions.onOpenFolderMenu) {
                            Icon(
                                Icons.Rounded.Sort,
                                contentDescription = stringResource(com.soundchord.features.R.string.radio_sort_stations),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if ((state.isReleaseDetail || state.isLocalDetail) && state.detail != null) {
                        val releaseSongs = (state.detail.songs as? UiState.Success)?.data.orEmpty()
                        val localPlaylists by com.music.bitchord.data.spotify.LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
                        val motionEntries by com.music.bitchord.data.canvas.PlaylistMotionStore.entryMap.collectAsStateWithLifecycle()
                        val isCuratedPlaylist = remember(
                            state.detail.browseId,
                            state.detail.title,
                            state.detail.subtitle,
                            state.detail.type,
                            localPlaylists,
                            motionEntries,
                        ) {
                            state.detail.type == BrowseType.PLAYLIST &&
                                com.music.bitchord.data.CuratedPlaylistClassifier.isCuratedNonEditable(
                                    browseId = state.detail.browseId,
                                    title = state.detail.title,
                                    subtitle = state.detail.subtitle,
                                    localPlaylists = localPlaylists,
                                    motionEntries = motionEntries,
                                )
                        }
                        val effectiveSongSort = if (isCuratedPlaylist) SongSort.DEFAULT else state.songSort
                        val canShareRelease = state.isReleaseDetail &&
                            (state.detail.type == BrowseType.ALBUM || state.detail.type == BrowseType.PLAYLIST) &&
                            state.detail.browseId.isNotBlank() &&
                            !state.detail.browseId.startsWith("local:")
                        val shareContext = LocalContext.current
                        val shareRelease: () -> Unit = {
                            val id = state.detail.browseId
                            val url = if (state.detail.type == BrowseType.PLAYLIST) {
                                "https://music.youtube.com/playlist?list=${id.removePrefix("VL")}"
                            } else {
                                "https://music.youtube.com/browse/$id"
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, url)
                            }
                            shareContext.startActivity(Intent.createChooser(sendIntent, state.detail.title))
                        }
                        val openReleaseMenu: () -> Unit = {
                            actions.onOpenBrowseMenu(
                                BrowseTarget(
                                    browseId = state.detail.browseId,
                                    title = state.detail.title,
                                    subtitle = state.detail.subtitle,
                                    thumbnailUrl = state.detail.thumbnailUrl,
                                    type = state.detail.type,
                                    songs = releaseSongs.sortedForDetail(effectiveSongSort).map { song ->
                                        if (state.detail.type == BrowseType.ALBUM) {
                                            song.copy(albumName = song.albumName ?: state.detail.title)
                                        } else {
                                            song
                                        }
                                    },
                                    fromCard = false,
                                    downloadId = actions.onDownloadIdFor(state.detail.browseId),
                                ),
                            )
                        }

                        if (visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS) {
                            // Zenith collapsible glass capsule: Share + "..." at rest, smoothly
                            // unfolds with spring physics into Search, Sort, Share, "..." and "X".
                            var detailActionsExpanded by remember(state.detail.browseId) { mutableStateOf(false) }
                            val actionsOpen = detailActionsExpanded || state.detailSearching
                            val canSearchRelease = releaseSongs.isNotEmpty() || (state.detail.type == BrowseType.PLAYLIST && state.signedIn)
                            val canSortRelease = state.isLocalDetail || !isCuratedPlaylist
                            val canOpenOverflow = state.isReleaseDetail && (releaseSongs.isNotEmpty() || state.detail.type == BrowseType.PLAYLIST)

                            DetailActionReveal(visible = actionsOpen && canSearchRelease) {
                                IconButton(onClick = actions.onToggleDetailSearching) {
                                    Icon(
                                        if (state.detailSearching) Icons.Rounded.Close else BitChordIcons.Search,
                                        contentDescription = stringResource(
                                            if (state.detailSearching) R.string.close_search else R.string.search_this_list,
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            DetailActionReveal(visible = actionsOpen && canSortRelease) {
                                IconButton(
                                    onClick = { if (state.isLocalDetail) actions.onOpenFolderMenu() else actions.onOpenSongSortMenu() },
                                ) {
                                    Icon(
                                        Icons.Rounded.Sort,
                                        contentDescription = stringResource(
                                            if (state.isLocalDetail) R.string.sort_music else R.string.sort_songs,
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (canShareRelease) {
                                IconButton(onClick = shareRelease) {
                                    Icon(
                                        Icons.Rounded.IosShare,
                                        contentDescription = stringResource(R.string.share),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            DetailActionReveal(visible = !actionsOpen || canOpenOverflow) {
                                IconButton(
                                    modifier = Modifier.menuAnchor(),
                                    onClick = {
                                        if (!actionsOpen) {
                                            detailActionsExpanded = true
                                        } else {
                                            openReleaseMenu()
                                        }
                                    },
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = stringResource(R.string.more),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            DetailActionReveal(visible = actionsOpen, bounce = true) {
                                IconButton(
                                    onClick = {
                                        if (state.detailSearching) actions.onToggleDetailSearching()
                                        detailActionsExpanded = false
                                    },
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.close),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        } else {
                            if (releaseSongs.isNotEmpty() || (state.detail.type == BrowseType.PLAYLIST && state.signedIn)) {
                                IconButton(onClick = actions.onToggleDetailSearching) {
                                    Icon(
                                        if (state.detailSearching) Icons.Rounded.Close else BitChordIcons.Search,
                                        contentDescription = stringResource(
                                            if (state.detailSearching) R.string.close_search else R.string.search_this_list,
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (state.isLocalDetail || !isCuratedPlaylist) {
                                IconButton(
                                    onClick = { if (state.isLocalDetail) actions.onOpenFolderMenu() else actions.onOpenSongSortMenu() },
                                ) {
                                    Icon(
                                        Icons.Rounded.Sort,
                                        contentDescription = stringResource(
                                            if (state.isLocalDetail) R.string.sort_music else R.string.sort_songs,
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (state.isReleaseDetail && (releaseSongs.isNotEmpty() || state.detail.type == BrowseType.PLAYLIST)) {
                                IconButton(
                                    modifier = Modifier.menuAnchor(),
                                    onClick = openReleaseMenu,
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = stringResource(R.string.more),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    if (state.detail != null && !state.isLocalDetail && state.detail.type == BrowseType.ARTIST &&
                        state.detailActiveShelf == null && state.detail.browseId.startsWith("UC")
                    ) {
                        IconButton(
                            onClick = { actions.onShareArtist(state.detail) },
                        ) {
                            Icon(
                                Icons.Rounded.IosShare,
                                contentDescription = stringResource(R.string.share),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (state.route == AppRoute.RecognitionHistory) {
                        IconButton(
                            onClick = actions.onShowRecognitionHistoryClearConfirmation,
                            enabled = state.recognitionHistory.isNotEmpty(),
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (state.route == AppRoute.RadioHistory) {
                        IconButton(
                            onClick = actions.onShowRadioHistoryClearConfirmation,
                            enabled = state.radioHistory.isNotEmpty(),
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(com.soundchord.features.R.string.radio_history_clear),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (!state.recognitionOpen && state.route == null && state.detail == null && state.selectedTab == TAB_RADIO) {
                        IconButton(onClick = { actions.onPushRoute(AppRoute.RadioHistory) }) {
                            Icon(Icons.Rounded.History, contentDescription = stringResource(com.soundchord.features.R.string.radio_history_title), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (isLiquidGlassServerLibrary) {
                        var serverActionsExpanded by remember { mutableStateOf(false) }
                        val actionsOpen = serverActionsExpanded || serverSearchOpen
                        DetailActionReveal(visible = actionsOpen) {
                            IconButton(
                                onClick = {
                                    com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.toggleSearch()
                                },
                            ) {
                                Icon(
                                    if (serverSearchOpen) Icons.Rounded.Close else BitChordIcons.Search,
                                    contentDescription = stringResource(R.string.melodic_server_search_hint),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        DetailActionReveal(visible = actionsOpen) {
                            IconButton(onClick = { serverMenuOpen = true }) {
                                Icon(
                                    Icons.Rounded.Sort,
                                    contentDescription = stringResource(R.string.sort_music),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        DetailActionReveal(visible = !actionsOpen) {
                            IconButton(onClick = { serverActionsExpanded = true }) {
                                Icon(
                                    Icons.Rounded.MoreHoriz,
                                    contentDescription = stringResource(R.string.more),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        DetailActionReveal(visible = actionsOpen, bounce = true) {
                            IconButton(
                                onClick = {
                                    if (serverSearchOpen) {
                                        com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.closeSearch()
                                    }
                                    serverActionsExpanded = false
                                    serverMenuOpen = false
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    if (!isMelodicSubpage && state.route != AppRoute.Downloads && !state.recognitionOpen) {
                        TopBarDownloadButton(onClick = { actions.onPushRoute(AppRoute.Downloads) })
                    }
                    if (!isMelodicSubpage && !state.isReleaseDetail && state.route != AppRoute.RecognitionHistory && state.route != AppRoute.RadioHistory) {
                        TopBarAccountButton(
                            account = state.account,
                            onClick = actions.onAccountClick,
                            onSwipeProfile = actions.onSwipeProfile,
                        )
                    }
                }
                }
            },
        )
        }

        val floatingBarsHeight = remember { mutableIntStateOf(0) }
        val recognitionFabBottom = with(LocalDensity.current) {
            floatingBarsHeight.intValue.toDp() + 14.dp
        }

        if (visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS && !state.recognitionOpen && state.route == null && state.detail == null && state.selectedMoodGenre == null && state.selectedTab == TAB_HOME) {
            RecognitionFab(
                visible = state.recognitionFabVisible,
                onClick = actions.onRecognitionOpen,
                glassSurfaceModifier = Modifier
                    .glassJelly()
                    .opticalGlassBackdropSurface(
                        shape = CircleShape,
                        preset = OpticalLensPreset.PLAYER_CONTROL,
                        hazeState = state.hazeState,
                        castShadow = true,
                    ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .zIndex(2f)
                    .padding(end = 24.dp, bottom = recognitionFabBottom),
            )
        }

        if (visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS) {
            BottomFadeScrim(
                withMiniPlayer = state.playerSong != null,
                pageColor = chromePageColor,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        FloatingBarsTapGuard(
            barsHeight = { floatingBarsHeight.intValue },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        BottomPlayerBar(
            state = rememberBottomPlayerBarState(
                glassActive = state.glassActive,
                queueNotice = state.queueNotice,
                tabs = state.tabs,
                selectedIndex = state.selectedTab,
                song = state.playerSong,
                isPlaying = state.isPlaying,
                isLoading = state.playPauseBusy,
                controlsLocked = state.controlsLocked,
                reducePlayerMotion = state.reducePlayerMotion,
                playbackPosition = state.playbackPosition,
                durationMs = state.durationMs,
            ),
            actions = rememberBottomPlayerBarActions(
                onTabSelected = actions.onTabSelected,
                onPlayPause = actions.onTogglePlayPause,
                onNext = actions.onNext,
                onPrevious = actions.onPrevious,
                onExpand = actions.onExpandPlayer,
                onBlockedControl = actions.onShowHostOnlyNotice,
                onHeightChanged = { floatingBarsHeight.intValue = it },
                onActiveTabTap = actions.onActiveTabTap,
                onToggleLike = actions.onToggleLike,
                likeStatusOf = actions.likeStatusOf,
                onOpenSongMenu = actions.onOpenSongMenu,
                onShareSong = actions.onShareSong,
                onStartDownload = actions.onStartDownload,
                onDeleteDownload = actions.onDeleteDownload,
            ),
            navBarScroll = state.navBarScroll,
            dock = state.activeDock,
            pull = state.playerSheetMotion.takeIf { !state.reducePlayerMotion },
            hazeState = state.hazeState,
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(1f),
        )

        LaunchedEffect(state.route) {
            if (state.route !is AppRoute.LibraryShowAll) {
                librarySortMenuOpen = false
            }
        }

        if (librarySortMenuOpen && visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS && state.route is AppRoute.LibraryShowAll) {
            FrostedLibrarySortMenu(
                hazeState = state.hazeState,
                selected = state.librarySort,
                onSelect = { option ->
                    actions.onSetLibrarySort(option)
                    librarySortMenuOpen = false
                },
                onDismiss = { librarySortMenuOpen = false },
                modifier = Modifier.zIndex(5f),
            )
        }

        if (libraryImportMenuOpen && showAppleMusicLibraryActions) {
            FrostedLibraryImportMenu(
                hazeState = state.hazeState,
                onImportSpotify = actions.onShowSpotifyImport,
                onImportAppleMusic = { AppleMusicImportController.showDialog = true },
                onDismiss = { libraryImportMenuOpen = false },
                modifier = Modifier.zIndex(5f),
            )
        }

        if (serverMenuOpen && isLiquidGlassServerLibrary) {
            FrostedServerLibraryMenu(
                hazeState = state.hazeState,
                gridView = serverGridView,
                albumFilter = serverAlbumFilter,
                sortOrder = serverSortOrder,
                onToggleViewType = {
                    com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.toggleGridView()
                    serverMenuOpen = false
                },
                onSelectAlbumFilter = { filter ->
                    com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.setAlbumFilter(filter)
                    serverMenuOpen = false
                },
                onSelectSortOrder = { order ->
                    com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.setSortOrder(order)
                    serverMenuOpen = false
                },
                onRefresh = {
                    com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge.reload()
                    serverMenuOpen = false
                },
                onOpenServerSettings = {
                    serverMenuOpen = false
                    actions.onPushRoute(AppRoute.SettingsSection(com.music.bitchord.ui.screens.SettingsCategory.MELODIC_SERVER))
                },
                onDismiss = { serverMenuOpen = false },
                modifier = Modifier.zIndex(5f),
            )
        }
    }
}

/**
 * Folds a floating detail top-bar action smoothly in and out inside the shared
 * Liquid Glass capsule (ported from Zenith's `ActionReveal`).
 */
@Composable
private fun DetailActionReveal(
    visible: Boolean,
    bounce: Boolean = false,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = if (bounce) {
            fadeIn(tween(200)) +
                expandHorizontally(spring(dampingRatio = 1f, stiffness = 400f)) +
                scaleIn(spring(dampingRatio = 0.7f, stiffness = 400f), initialScale = 0.7f)
        } else {
            fadeIn(tween(200)) + expandHorizontally(spring(dampingRatio = 1f, stiffness = 400f))
        },
        exit = fadeOut(tween(90)) + shrinkHorizontally(spring(dampingRatio = 1f, stiffness = 1400f)),
    ) {
        content()
    }
}

