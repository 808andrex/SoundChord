package com.music.bitchord.ui.melodic

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource as androidPainterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.backup.BackupFrequency
import com.music.bitchord.data.backup.DriveBackup
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.scrobbling.ListenBrainzManager
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.RemoteFeatureFlags
import com.music.bitchord.data.stats.Backup
import com.music.bitchord.data.subsonic.Subsonic
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.spotify_logo
import com.music.bitchord.ui.components.CleanConfirmationAlert
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.screens.countOfMonths
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

private val YouTubeMusicRed = Color(0xFFFF0000)
private val SpotifyGreen = Color(0xFF1DB954)
private val DiscordBlurple = Color(0xFF5865F2)
private val ServerSlateBlue = Color(0xFF334155)
private val BackupBlue = Color(0xFF2563EB)

/**
 * Hub screen for Integrations in Melodic Dark, matching Mochy Music's IntegrationsScreen
 * with #1A1A1A cards, 24.dp corners, and colored rounded-square icon tiles.
 */
@Composable
fun MelodicIntegrationsScreen(
    signedIn: Boolean,
    account: Account?,
    channelName: String?,
    onOpenYouTubeMusic: () -> Unit,
    onOpenSpotify: () -> Unit,
    onOpenDiscord: () -> Unit,
    onOpenListenBrainz: () -> Unit,
    onOpenServer: () -> Unit,
    onOpenBackupReplay: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val spotifyConnected by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val discordToken by AppSettings.discordToken.collectAsStateWithLifecycle()
    val discordUsername by AppSettings.discordUsername.collectAsStateWithLifecycle()
    val discordRpcEnabled by AppSettings.discordRpcEnabled.collectAsStateWithLifecycle()
    val listenBrainzEnabled by AppSettings.listenBrainzEnabled.collectAsStateWithLifecycle()
    val listenBrainzToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()
    val subsonicServer by Subsonic.server.collectAsStateWithLifecycle()

    val ytName = channelName?.takeIf { it.isNotBlank() } ?: account?.name?.takeIf { it.isNotBlank() }
    val ytSubtitle = if (signedIn) {
        if (ytName != null) {
            "${stringResource(R.string.connected)} · $ytName"
        } else {
            stringResource(R.string.connected)
        }
    } else {
        stringResource(R.string.tap_to_connect)
    }

    val spotifySubtitle = stringResource(
        if (spotifyConnected.isNotBlank()) R.string.connected else R.string.tap_to_connect,
    )

    val discordSubtitle = when {
        discordToken.isEmpty() -> stringResource(R.string.tap_to_connect)
        !discordRpcEnabled -> stringResource(R.string.connected_presence_off)
        discordUsername.isNotEmpty() -> stringResource(R.string.sharing_as, discordUsername)
        else -> stringResource(R.string.sharing_listens)
    }

    val listenBrainzSubtitle = when {
        !AppSettings.scrobblingAvailable -> stringResource(R.string.back_in_future_version)
        listenBrainzEnabled && listenBrainzToken.isNotBlank() -> stringResource(R.string.connected)
        else -> stringResource(R.string.enter_token_to_enable)
    }

    val serverSubtitle = subsonicServer?.let { s ->
        val host = s.url.removePrefix("https://").removePrefix("http://")
        "${stringResource(R.string.connected)} · ${s.user} ($host)"
    } ?: stringResource(R.string.melodic_server_hub_subtitle)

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
        MelodicBackButton(onClick = onBack, palette = palette)

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.melodic_integrations_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.melodic_integrations_subtitle),
            color = palette.textSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )

        Spacer(Modifier.height(20.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IntegrationHubCard(
                name = "YouTube Music",
                description = ytSubtitle,
                tileColor = YouTubeMusicRed,
                icon = ImageVector.vectorResource(R.drawable.ic_melodic_youtube_music),
                iconTint = Color.White,
                iconSize = 28.dp,
                palette = palette,
                onClick = onOpenYouTubeMusic,
            )
            IntegrationHubCard(
                name = stringResource(R.string.spotify),
                description = spotifySubtitle,
                tileColor = Color.Black,
                icon = ImageVector.vectorResource(R.drawable.ic_melodic_spotify),
                iconTint = Color(0xFF1ED760),
                iconSize = 28.dp,
                palette = palette,
                onClick = onOpenSpotify,
            )
            IntegrationHubCard(
                name = "Discord",
                description = discordSubtitle,
                tileColor = DiscordBlurple,
                icon = ImageVector.vectorResource(R.drawable.ic_discord),
                iconTint = Color.White,
                palette = palette,
                onClick = onOpenDiscord,
            )
            IntegrationHubCard(
                name = "ListenBrainz",
                description = listenBrainzSubtitle,
                tileColor = Color.White,
                iconPainter = androidPainterResource(R.drawable.ic_melodic_listenbrainz),
                iconTint = Color.Unspecified,
                palette = palette,
                onClick = onOpenListenBrainz,
            )
            IntegrationHubCard(
                name = stringResource(R.string.melodic_server_title),
                description = serverSubtitle,
                tileColor = ServerSlateBlue,
                icon = Icons.Rounded.Dns,
                iconTint = Color.White,
                palette = palette,
                onClick = onOpenServer,
            )
            IntegrationHubCard(
                name = stringResource(R.string.melodic_integrations_backup_replay),
                description = stringResource(R.string.melodic_integrations_backup_replay_desc),
                tileColor = BackupBlue,
                icon = ImageVector.vectorResource(R.drawable.ic_melodic_backup_cloud),
                iconTint = Color.White,
                palette = palette,
                onClick = onOpenBackupReplay,
            )
        }
    }
}

/** ListenBrainz scrobbling subscreen. */
@Composable
fun MelodicListenBrainzScreen(
    onOpenListenBrainzLogin: () -> Unit = {},
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val listenBrainzEnabled by AppSettings.listenBrainzEnabled.collectAsStateWithLifecycle()
    val listenBrainzToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()
    val subsonicServer by Subsonic.server.collectAsStateWithLifecycle()
    val listenBrainzUsername by AppSettings.listenBrainzUsername.collectAsStateWithLifecycle()
    val listenBrainzNowPlaying by AppSettings.listenBrainzNowPlaying.collectAsStateWithLifecycle()
    val listenBrainzSendLikes by AppSettings.listenBrainzSendLikes.collectAsStateWithLifecycle()
    val listenBrainzPrimaryArtistOnly by AppSettings.listenBrainzPrimaryArtistOnly.collectAsStateWithLifecycle()

    var showTokenSheet by remember { mutableStateOf(false) }

    MelodicSubPageScaffold(
        title = "ListenBrainz",
        subtitle = stringResource(R.string.melodic_scrobble_page_subtitle),
        onBack = onBack,
        contentPadding = contentPadding,
        palette = palette,
        modifier = modifier,
    ) {
        if (AppSettings.scrobblingAvailable) {
            IntegrationSectionTitle(stringResource(R.string.melodic_listenbrainz_account_section), palette)
            Spacer(Modifier.height(12.dp))
            IntegrationCardColumn(palette = palette) {
                IntegrationSwitchRow(
                    icon = SfIcons.Cloud,
                    title = stringResource(R.string.melodic_listenbrainz_scrobble_toggle),
                    subtitle = when {
                        listenBrainzToken.isBlank() -> stringResource(R.string.tap_to_connect)
                        listenBrainzEnabled && listenBrainzUsername.isNotBlank() ->
                            "${stringResource(R.string.connected)} · $listenBrainzUsername"
                        listenBrainzEnabled -> stringResource(R.string.connected)
                        else -> stringResource(R.string.enter_token_to_enable)
                    },
                    checked = listenBrainzEnabled,
                    onCheckedChange = { checked ->
                        if (checked && listenBrainzToken.isBlank()) {
                            showTokenSheet = true
                        } else {
                            AppSettings.setListenBrainzEnabled(checked)
                        }
                    },
                    onRowClick = { showTokenSheet = true },
                    palette = palette,
                )
                if (listenBrainzToken.isNotBlank()) {
                    IntegrationDivider(palette)
                    IntegrationActionRow(
                        icon = Icons.Rounded.OpenInBrowser,
                        title = stringResource(R.string.melodic_listenbrainz_open_profile),
                        subtitle = listenBrainzUsername.takeIf { it.isNotBlank() }?.let {
                            "listenbrainz.org/user/$it"
                        },
                        palette = palette,
                        onClick = {
                            val existing = listenBrainzUsername.trim()
                            if (existing.isNotBlank()) {
                                uriHandler.openUri("https://listenbrainz.org/user/$existing/")
                            } else {
                                scope.launch {
                                    val resolved = ListenBrainzManager.validateToken(listenBrainzToken)
                                    if (!resolved.isNullOrBlank()) {
                                        AppSettings.setListenBrainzUsername(resolved)
                                        uriHandler.openUri("https://listenbrainz.org/user/$resolved/")
                                    } else {
                                        uriHandler.openUri("https://listenbrainz.org/settings/")
                                    }
                                }
                            }
                        },
                    )
                }
            }

            if (listenBrainzToken.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                IntegrationPillButton(
                    label = stringResource(R.string.sign_out),
                    danger = true,
                    palette = palette,
                    onClick = {
                        AppSettings.setListenBrainzToken("")
                        AppSettings.setListenBrainzUsername("")
                        AppSettings.setListenBrainzEnabled(false)
                    },
                )

                Spacer(Modifier.height(24.dp))
                IntegrationSectionTitle(stringResource(R.string.melodic_listenbrainz_while_listening), palette)
                Spacer(Modifier.height(12.dp))
                IntegrationCardColumn(palette = palette) {
                    IntegrationSwitchRow(
                        icon = Icons.Rounded.PlayArrow,
                        title = stringResource(R.string.now_playing),
                        subtitle = stringResource(R.string.melodic_listenbrainz_now_playing_subtitle),
                        checked = listenBrainzNowPlaying,
                        onCheckedChange = AppSettings::setListenBrainzNowPlaying,
                        palette = palette,
                    )
                    IntegrationDivider(palette)
                    IntegrationSwitchRow(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = stringResource(R.string.melodic_listenbrainz_send_likes),
                        subtitle = stringResource(R.string.melodic_listenbrainz_send_likes_subtitle),
                        checked = listenBrainzSendLikes,
                        onCheckedChange = AppSettings::setListenBrainzSendLikes,
                        palette = palette,
                    )
                    IntegrationDivider(palette)
                    IntegrationSwitchRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.scrobble_primary_artist_only),
                        subtitle = stringResource(R.string.scrobble_primary_artist_only_subtitle),
                        checked = listenBrainzPrimaryArtistOnly,
                        onCheckedChange = AppSettings::setListenBrainzPrimaryArtistOnly,
                        palette = palette,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            IntegrationFooterText(stringResource(R.string.melodic_listenbrainz_footer), palette)
        } else {
            IntegrationCardColumn(palette = palette) {
                IntegrationDisabledRow(
                    icon = SfIcons.Cloud,
                    title = "ListenBrainz",
                    subtitle = stringResource(R.string.back_in_future_version),
                    palette = palette,
                )
            }
            Spacer(Modifier.height(10.dp))
            IntegrationFooterText(stringResource(R.string.scrobbling_paused_footer), palette)
        }
    }

    if (showTokenSheet) {
        MelodicListenBrainzTokenSheet(
            initialToken = listenBrainzToken,
            palette = palette,
            onSave = { newToken ->
                val trimmed = newToken.trim()
                AppSettings.setListenBrainzToken(trimmed)
                AppSettings.setListenBrainzEnabled(trimmed.isNotBlank())
                if (trimmed.isNotBlank()) {
                    scope.launch {
                        val user = ListenBrainzManager.validateToken(trimmed)
                        AppSettings.setListenBrainzUsername(user.orEmpty())
                    }
                } else {
                    AppSettings.setListenBrainzUsername("")
                }
                showTokenSheet = false
            },
            onDismiss = { showTokenSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicListenBrainzTokenSheet(
    initialToken: String,
    palette: MelodicSettingsPalette,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tokenInput by remember { mutableStateOf(initialToken) }
    val fieldBg = if (palette.isLight) palette.searchBg else Color(0xFF2A2A2A)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardBg,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.melodic_listenbrainz_token_title),
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.melodic_listenbrainz_token_subtitle),
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(fieldBg)
                    .border(0.75.dp, palette.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (tokenInput.isEmpty()) {
                        Text(
                            text = stringResource(R.string.melodic_listenbrainz_token_hint),
                            color = palette.textSecondary,
                            fontSize = 15.sp,
                        )
                    }
                    BasicTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                        ),
                        cursorBrush = SolidColor(palette.textPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(palette.rowBg)
                        .border(0.75.dp, palette.border, CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = palette.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(palette.textPrimary)
                        .clickable { onSave(tokenInput) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        color = palette.background,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Backup (Google Drive + local JSON) & Replay subscreen. */
@Composable
fun MelodicBackupReplayScreen(
    onOpenReplay: () -> Unit,
    onDriveBackup: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val backupScope = rememberCoroutineScope()
    val palette = rememberMelodicSettingsPalette()
    val seenNewFeatures by AppSettings.seenNewFeatures.collectAsStateWithLifecycle()

    val isReplay26RemotelyEnabled by RemoteFeatureFlags.isReplay26RemotelyEnabled.collectAsStateWithLifecycle()
    val showHomeReplayShortcut by RemoteFeatureFlags.isReplay26Active.collectAsStateWithLifecycle()
    val replay26Config by RemoteFeatureFlags.replay26Config.collectAsStateWithLifecycle()
    val homeReplayShortcutIsNew = isReplay26RemotelyEnabled &&
        AppSettings.FEATURE_HOME_REPLAY_SHORTCUT !in seenNewFeatures
    val replayGenres by AppSettings.replayGenres.collectAsStateWithLifecycle()

    val driveBackupIsNew = AppSettings.FEATURE_DRIVE_BACKUP !in seenNewFeatures
    val driveSettings by DriveBackup.settings.collectAsStateWithLifecycle()
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf(false) }

    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { target ->
        if (target == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            exportStatus = Backup.exportTo(context, target).fold(
                onSuccess = { months ->
                    context.getString(R.string.export_succeeded, context.countOfMonths(months))
                },
                onFailure = {
                    context.getString(R.string.export_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        }
    }
    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            importStatus = Backup.importFrom(context, source).fold(
                onSuccess = {
                    context.getString(R.string.import_succeeded, context.countOfMonths(it.months), it.from)
                },
                onFailure = {
                    context.getString(R.string.import_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        }
    }

    MelodicSubPageScaffold(
        title = stringResource(R.string.melodic_integrations_backup_replay),
        subtitle = stringResource(R.string.melodic_integrations_backup_replay_desc),
        onBack = onBack,
        contentPadding = contentPadding,
        palette = palette,
        modifier = modifier,
    ) {
        IntegrationSectionTitle(stringResource(R.string.settings_group_data_summary), palette)
        Spacer(Modifier.height(12.dp))
        IntegrationCardColumn(palette = palette) {
            IntegrationActionRow(
                icon = SfIcons.BarChart,
                title = stringResource(R.string.replay),
                subtitle = stringResource(R.string.replay_subtitle),
                palette = palette,
                onClick = onOpenReplay,
            )
            if (isReplay26RemotelyEnabled) {
                val replayYearShort = remember(replay26Config.year) {
                    (replay26Config.year % 100).toString().padStart(2, '0')
                }
                IntegrationDivider(palette)
                IntegrationSwitchRow(
                    icon = SfIcons.PlayCircle,
                    title = stringResource(R.string.show_home_replay_shortcut, replayYearShort),
                    subtitle = stringResource(R.string.show_home_replay_shortcut_subtitle),
                    badge = stringResource(R.string.settings_badge_new).takeIf { homeReplayShortcutIsNew },
                    checked = showHomeReplayShortcut,
                    onCheckedChange = { enabled ->
                        AppSettings.markFeatureSeen(AppSettings.FEATURE_HOME_REPLAY_SHORTCUT)
                        AppSettings.setShowHomeReplayShortcut(enabled)
                    },
                    palette = palette,
                )
            }
            IntegrationDivider(palette)
            IntegrationSwitchRow(
                icon = SfIcons.LocalOffer,
                title = stringResource(R.string.work_out_genres),
                subtitle = stringResource(
                    if (replayGenres) R.string.replay_genres_enabled_subtitle else R.string.replay_genres_disabled_subtitle,
                ),
                checked = replayGenres,
                onCheckedChange = AppSettings::setReplayGenres,
                palette = palette,
            )
        }

        Spacer(Modifier.height(26.dp))

        IntegrationSectionTitle(stringResource(R.string.settings_group_data_backup), palette)
        Spacer(Modifier.height(12.dp))
        val driveValue = when {
            driveSettings.account == null -> stringResource(R.string.off)
            driveSettings.needsSignIn -> stringResource(R.string.drive_sign_in_again)
            driveSettings.needsDevice -> stringResource(R.string.drive_device_not_set)
            else -> stringResource(
                when (driveSettings.frequency) {
                    BackupFrequency.OFF -> R.string.off
                    BackupFrequency.DAILY -> R.string.drive_frequency_daily
                    BackupFrequency.WEEKLY -> R.string.drive_frequency_weekly
                    BackupFrequency.MONTHLY -> R.string.drive_frequency_monthly
                },
            )
        }
        IntegrationCardColumn(palette = palette) {
            IntegrationActionRow(
                icon = SfIcons.Cloud,
                title = stringResource(R.string.drive_backup_title),
                subtitle = stringResource(R.string.drive_backup_row_subtitle),
                value = driveValue,
                badge = stringResource(R.string.settings_badge_new).takeIf { driveBackupIsNew },
                palette = palette,
                onClick = {
                    AppSettings.markFeatureSeen(AppSettings.FEATURE_DRIVE_BACKUP)
                    onDriveBackup()
                },
            )
        }
        Spacer(Modifier.height(10.dp))
        IntegrationPillButton(
            label = stringResource(R.string.export_data),
            detail = exportStatus ?: stringResource(R.string.export_data_subtitle),
            palette = palette,
            onClick = { exportPicker.launch(Backup.suggestedName()) },
        )
        Spacer(Modifier.height(10.dp))
        IntegrationPillButton(
            label = stringResource(R.string.import_data),
            detail = importStatus ?: stringResource(R.string.import_data_subtitle),
            palette = palette,
            onClick = { confirmImport = true },
        )
    }

    if (confirmImport) {
        MelodicConfirmationSheet(
            title = stringResource(R.string.import_backup_title),
            description = stringResource(R.string.import_backup_warning),
            confirmLabel = stringResource(R.string.choose_file),
            onConfirm = {
                confirmImport = false
                importPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onDismiss = { confirmImport = false },
            destructive = true,
        )
    }
}

@Composable
private fun MelodicBackButton(onClick: () -> Unit, palette: MelodicSettingsPalette) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.back),
            tint = palette.textPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun MelodicSubPageScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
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
        MelodicBackButton(onClick = onBack, palette = palette)
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = palette.textSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(22.dp))
        content()
    }
}

@Composable
private fun IntegrationHubCard(
    name: String,
    description: String,
    tileColor: Color,
    iconTint: Color,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    iconSize: Dp = 22.dp,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val tileShape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(tileShape)
                .background(tileColor),
        ) {
            if (iconPainter != null) {
                if (iconTint == Color.Unspecified) {
                    Image(
                        painter = iconPainter,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        painter = iconPainter,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(iconSize),
                    )
                }
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun IntegrationSectionTitle(text: String, palette: MelodicSettingsPalette) {
    Text(
        text = text,
        color = palette.textPrimary,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}

@Composable
private fun IntegrationFooterText(text: String, palette: MelodicSettingsPalette) {
    Text(
        text = text,
        color = palette.textSecondary,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun IntegrationCardColumn(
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
            .padding(horizontal = 20.dp, vertical = 14.dp),
        content = content,
    )
}

@Composable
private fun IntegrationDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 2.dp),
        thickness = 0.75.dp,
        color = palette.border,
    )
}

@Composable
private fun IntegrationActionRow(
    title: String,
    subtitle: String?,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    value: String? = null,
    badge: String? = null,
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
            if (iconPainter != null) {
                Icon(
                    painter = iconPainter,
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(20.dp),
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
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
private fun IntegrationDisabledRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    palette: MelodicSettingsPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = 0.45f }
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
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun IntegrationSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: MelodicSettingsPalette,
    badge: String? = null,
    onRowClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (onRowClick != null) onRowClick() else onCheckedChange(!checked)
            }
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
private fun IntegrationPillButton(
    label: String,
    onClick: () -> Unit,
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
    detail: String? = null,
    danger: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(CircleShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            color = if (danger) Color(0xFFF07A70) else palette.textPrimary,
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
