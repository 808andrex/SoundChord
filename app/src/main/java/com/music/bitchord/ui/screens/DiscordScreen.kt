package com.music.bitchord.ui.screens

import com.music.bitchord.ui.icons.SfIcons
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.SmartButton
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.melodic.MelodicSettingsPalette
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.discord.DiscordRPC
import com.music.bitchord.data.discord.SuperProperties
import com.music.bitchord.data.discord.discordAudioQualityLine
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.ChoiceAlert
import com.music.bitchord.ui.components.DiscordTokenAlert
import com.music.bitchord.ui.components.TextValueAlert
import com.music.bitchord.ui.components.thumbnailBorder
import com.my.kizzy.rpc.KizzyRPC
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Which dot Discord draws on the avatar, and what it tells other people. */
enum class DiscordPresenceStatus(val value: String, val label: String, val detail: String) {
    ONLINE("online", "Online", "Green dot"),
    IDLE("idle", "Idle", "Amber crescent — as if away"),
    DND("dnd", "Do not disturb", "Red dash — suppresses their notifications too"),
}

/**
 * The verb on the profile. All four render the same card; only the line above it
 * changes, so this is purely how you'd rather have it read.
 */
enum class DiscordActivityKind(val value: String, val verb: String, val label: String) {
    LISTENING("listening", "Listening to", "Listening"),
    PLAYING("playing", "Playing", "Playing"),
    WATCHING("watching", "Watching", "Watching"),
    COMPETING("competing", "Competing in", "Competing"),
}

/**
 * The dialogs the Discord screen opens. Hoisted out to an enum because they are
 * rendered by the activity, above the tab bar and mini player, rather than
 * inside the scrolling screen where a full-screen scrim would be trapped.
 */
enum class DiscordDialog { TOKEN, STATUS, ACTIVITY_TYPE, ACTIVITY_NAME, BUTTON_1, BUTTON_2 }

private fun statusOf(value: String) =
    DiscordPresenceStatus.entries.firstOrNull { it.value == value } ?: DiscordPresenceStatus.ONLINE

private fun kindOf(value: String) =
    DiscordActivityKind.entries.firstOrNull { it.value == value } ?: DiscordActivityKind.LISTENING

@Composable
private fun localizedStatusCopy(): Map<DiscordPresenceStatus, Pair<String, String>> = mapOf(
    DiscordPresenceStatus.ONLINE to (
        stringResource(R.string.status_online) to stringResource(R.string.status_online_detail)
        ),
    DiscordPresenceStatus.IDLE to (
        stringResource(R.string.status_idle) to stringResource(R.string.status_idle_detail)
        ),
    DiscordPresenceStatus.DND to (
        stringResource(R.string.status_dnd) to stringResource(R.string.status_dnd_detail)
        ),
)

@Composable
private fun localizedActivityCopy(): Map<DiscordActivityKind, Pair<String, String>> = mapOf(
    DiscordActivityKind.LISTENING to (
        stringResource(R.string.activity_listening) to stringResource(R.string.verb_listening)
        ),
    DiscordActivityKind.PLAYING to (
        stringResource(R.string.activity_playing) to stringResource(R.string.verb_playing)
        ),
    DiscordActivityKind.WATCHING to (
        stringResource(R.string.activity_watching) to stringResource(R.string.verb_watching)
        ),
    DiscordActivityKind.COMPETING to (
        stringResource(R.string.activity_competing) to stringResource(R.string.verb_competing)
        ),
)

@Composable
private fun DiscordPresenceStatus.localizedLabel(): String =
    localizedStatusCopy().getValue(this).first

@Composable
private fun DiscordActivityKind.localizedLabel(): String =
    localizedActivityCopy().getValue(this).first

@Composable
private fun DiscordActivityKind.localizedVerb(): String =
    localizedActivityCopy().getValue(this).second

/**
 * Discord Rich Presence: the account it posts as, what the card says, and a
 * live preview of it.
 *
 * The preview is the point of the screen. Every field here changes something
 * about a card the user cannot see from inside this app — so it draws the card
 * as Discord will, from the track actually playing, and updates as they type.
 */
@Composable
fun DiscordScreen(
    song: Song?,
    positionMs: Long,
    durationMs: Long,
    onOpenLogin: () -> Unit,
    onOpenDialog: (DiscordDialog) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val token by AppSettings.discordToken.collectAsStateWithLifecycle()
    val username by AppSettings.discordUsername.collectAsStateWithLifecycle()
    val name by AppSettings.discordName.collectAsStateWithLifecycle()
    val avatar by AppSettings.discordAvatar.collectAsStateWithLifecycle()
    val rpcEnabled by AppSettings.discordRpcEnabled.collectAsStateWithLifecycle()
    val useDetails by AppSettings.discordUseDetails.collectAsStateWithLifecycle()
    val showAudioQuality by AppSettings.discordShowAudioQuality.collectAsStateWithLifecycle()
    val advancedMode by AppSettings.discordAdvancedMode.collectAsStateWithLifecycle()
    val status by AppSettings.discordStatus.collectAsStateWithLifecycle()
    val activityType by AppSettings.discordActivityType.collectAsStateWithLifecycle()
    val activityName by AppSettings.discordActivityName.collectAsStateWithLifecycle()
    val button1Text by AppSettings.discordButton1Text.collectAsStateWithLifecycle()
    val button1Visible by AppSettings.discordButton1Visible.collectAsStateWithLifecycle()
    val button2Text by AppSettings.discordButton2Text.collectAsStateWithLifecycle()
    val button2Visible by AppSettings.discordButton2Visible.collectAsStateWithLifecycle()
    val infoDismissed by AppSettings.discordInfoDismissed.collectAsStateWithLifecycle()
    val nerdStats by NerdStats.current.collectAsStateWithLifecycle()

    val connected = token.isNotEmpty()
    val discordIcon = ImageVector.vectorResource(R.drawable.ic_discord)

    // Refreshes the cached profile whenever the connected account changes. A
    // failure is left to stand rather than clearing the cache: the usual reason
    // for one is being offline, and blanking the name every time the phone loses
    // signal would read as having been signed out.
    LaunchedEffect(token) {
        if (token.isEmpty()) {
            AppSettings.setDiscordAccount("", "", null)
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            KizzyRPC.getUserInfo(
                token,
                SuperProperties.userAgent,
                SuperProperties.superPropertiesBase64,
            ).onSuccess {
                AppSettings.setDiscordAccount(it.username, it.name, it.avatar)
            }
        }
    }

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
            text = stringResource(R.string.discord),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )
        Spacer(Modifier.height(20.dp))

        DiscordAccountCard(
            connected = connected,
            name = name,
            username = username,
            avatar = avatar,
            status = statusOf(status),
            icon = discordIcon,
            palette = palette,
            onConnect = onOpenLogin,
        )

        if (!connected) {
            Spacer(Modifier.height(16.dp))
            DiscordCardColumn(palette = palette) {
                DiscordActionRow(
                    icon = SfIcons.Key,
                    title = stringResource(R.string.enter_token_instead),
                    subtitle = stringResource(R.string.enter_token_instead_subtitle),
                    palette = palette,
                    onClick = { onOpenDialog(DiscordDialog.TOKEN) },
                )
            }
            Spacer(Modifier.height(8.dp))
            DiscordFooterText(stringResource(R.string.discord_sign_in_footer), palette)
        }

        AnimatedVisibility(visible = !infoDismissed) {
            NoticeCard(
                text = stringResource(R.string.discord_token_warning),
                palette = palette,
                onDismiss = { AppSettings.setDiscordInfoDismissed(true) },
            )
        }

        Spacer(Modifier.height(24.dp))
        DiscordSectionTitle(stringResource(R.string.rich_presence), palette)
        Spacer(Modifier.height(10.dp))
        DiscordCardColumn(palette = palette) {
            DiscordSwitchRow(
                icon = discordIcon,
                title = stringResource(R.string.show_what_playing),
                subtitle = if (connected) null else stringResource(R.string.connect_account_first),
                checked = rpcEnabled && connected,
                enabled = connected,
                palette = palette,
                onCheckedChange = AppSettings::setDiscordRpcEnabled,
            )
            DiscordDivider(palette)
            DiscordSwitchRow(
                icon = SfIcons.Label,
                title = stringResource(R.string.lead_with_song),
                subtitle = stringResource(R.string.lead_with_song_subtitle),
                checked = useDetails,
                enabled = connected && rpcEnabled,
                palette = palette,
                onCheckedChange = AppSettings::setDiscordUseDetails,
            )
            DiscordDivider(palette)
            DiscordSwitchRow(
                icon = SfIcons.GraphicEq,
                title = stringResource(R.string.discord_show_audio_quality),
                subtitle = stringResource(R.string.discord_show_audio_quality_subtitle),
                checked = showAudioQuality,
                enabled = connected && rpcEnabled,
                palette = palette,
                onCheckedChange = AppSettings::setDiscordShowAudioQuality,
            )
            DiscordDivider(palette)
            DiscordSwitchRow(
                icon = SfIcons.Tune,
                title = stringResource(R.string.customize_card),
                subtitle = stringResource(R.string.customize_card_subtitle),
                checked = advancedMode,
                enabled = connected && rpcEnabled,
                palette = palette,
                onCheckedChange = AppSettings::setDiscordAdvancedMode,
            )
        }
        Spacer(Modifier.height(8.dp))
        DiscordFooterText(stringResource(R.string.discord_presence_footer), palette)

        AnimatedVisibility(visible = connected && rpcEnabled && advancedMode) {
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(24.dp))
                DiscordSectionTitle(stringResource(R.string.presence), palette)
                Spacer(Modifier.height(10.dp))
                DiscordCardColumn(palette = palette) {
                    DiscordActionRow(
                        icon = SfIcons.RadioButtonChecked,
                        title = stringResource(R.string.status),
                        value = statusOf(status).localizedLabel(),
                        palette = palette,
                        onClick = { onOpenDialog(DiscordDialog.STATUS) },
                    )
                    DiscordDivider(palette)
                    DiscordActionRow(
                        icon = SfIcons.Tune,
                        title = stringResource(R.string.activity),
                        value = kindOf(activityType).localizedLabel(),
                        palette = palette,
                        onClick = { onOpenDialog(DiscordDialog.ACTIVITY_TYPE) },
                    )
                    DiscordDivider(palette)
                    DiscordActionRow(
                        icon = SfIcons.Label,
                        title = stringResource(R.string.name),
                        subtitle = activityName.ifEmpty { appName() },
                        palette = palette,
                        onClick = { onOpenDialog(DiscordDialog.ACTIVITY_NAME) },
                    )
                }

                Spacer(Modifier.height(24.dp))
                DiscordSectionTitle(stringResource(R.string.buttons), palette)
                Spacer(Modifier.height(10.dp))
                DiscordCardColumn(palette = palette) {
                    DiscordActionRow(
                        icon = SfIcons.SmartButton,
                        title = stringResource(R.string.first_button),
                        subtitle = button1Text.ifEmpty { DiscordRPC.DEFAULT_BUTTON_1 },
                        palette = palette,
                        onClick = { onOpenDialog(DiscordDialog.BUTTON_1) },
                        trailing = {
                            IosSwitch(
                                checked = button1Visible,
                                onCheckedChange = AppSettings::setDiscordButton1Visible,
                            )
                        },
                    )
                    DiscordDivider(palette)
                    DiscordActionRow(
                        icon = SfIcons.SmartButton,
                        title = stringResource(R.string.second_button),
                        subtitle = button2Text.ifEmpty { DiscordRPC.DEFAULT_BUTTON_2 },
                        palette = palette,
                        onClick = { onOpenDialog(DiscordDialog.BUTTON_2) },
                        trailing = {
                            IosSwitch(
                                checked = button2Visible,
                                onCheckedChange = AppSettings::setDiscordButton2Visible,
                            )
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                DiscordFooterText(stringResource(R.string.discord_buttons_footer), palette)
            }
        }

        Spacer(Modifier.height(24.dp))
        DiscordSectionTitle(stringResource(R.string.preview), palette)
        Spacer(Modifier.height(10.dp))
        DiscordCardColumn(palette = palette) {
            RichPresencePreview(
                song = song,
                positionMs = positionMs,
                durationMs = durationMs,
                heading = activityName.ifEmpty { appName() },
                verb = kindOf(activityType).localizedVerb(),
                useDetails = useDetails,
                audioQuality = discordAudioQualityLine(nerdStats).takeIf { showAudioQuality },
                button1Text = button1Text,
                button1Visible = button1Visible,
                button2Text = button2Text,
                button2Visible = button2Visible,
            )
        }
        if (song == null) {
            Spacer(Modifier.height(8.dp))
            DiscordFooterText(stringResource(R.string.play_to_preview), palette)
        }

        if (connected) {
            Spacer(Modifier.height(22.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(0.75.dp, palette.border, CircleShape)
                    .clickable { AppSettings.clearDiscordAccount() }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.disconnect),
                    color = Color(0xFFF07A70),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Who this posts as. Same frame as [AccountCard], with Discord's status dot. */
@Composable
private fun DiscordAccountCard(
    connected: Boolean,
    name: String,
    username: String,
    avatar: String,
    status: DiscordPresenceStatus,
    icon: ImageVector,
    palette: MelodicSettingsPalette,
    onConnect: () -> Unit,
) {
    val cardColor = palette.cardBg
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardColor)
            .border(0.75.dp, palette.border, shape)
            .then(if (connected) Modifier else Modifier.clickable(onClick = onConnect))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp)) {
            if (avatar.isNotEmpty()) {
                AsyncImage(
                    model = avatar,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(CircleShape).thumbnailBorder(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF5865F2)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            if (connected) {
                Box(
                    modifier = Modifier
                        .size(15.dp)
                        .align(Alignment.BottomEnd)
                        .border(2.5.dp, cardColor, CircleShape)
                        .padding(2.5.dp)
                        .clip(CircleShape)
                        .background(
                            when (status) {
                                DiscordPresenceStatus.IDLE -> Color(0xFFFFB340)
                                DiscordPresenceStatus.DND -> Color(0xFFF07A70)
                                DiscordPresenceStatus.ONLINE -> Color(0xFF34C759)
                            },
                        ),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (connected) name.ifEmpty { stringResource(R.string.connected) }
                else stringResource(R.string.not_connected),
                color = palette.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when {
                    username.isNotEmpty() -> "@$username"
                    connected -> stringResource(R.string.discord_account)
                    else -> stringResource(R.string.tap_to_sign_in_discord)
                },
                color = palette.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!connected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** A one-off explanation with its own dismiss, shaped like a Melodic card. */
@Composable
private fun NoticeCard(text: String, palette: MelodicSettingsPalette, onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
    ) {
        Text(
            text = text,
            color = palette.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.got_it),
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun DiscordSectionTitle(text: String, palette: MelodicSettingsPalette) {
    Text(
        text = text,
        color = palette.textPrimary,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}

@Composable
private fun DiscordFooterText(text: String, palette: MelodicSettingsPalette) {
    Text(
        text = text,
        color = palette.textSecondary,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun DiscordCardColumn(
    palette: MelodicSettingsPalette,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        content = content,
    )
}

@Composable
private fun DiscordDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 2.dp),
        thickness = 0.75.dp,
        color = palette.border,
    )
}

@Composable
private fun DiscordActionRow(
    icon: ImageVector,
    title: String,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    subtitle: String? = null,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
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
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        } else {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun DiscordSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    enabled: Boolean,
    palette: MelodicSettingsPalette,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.clickable { onCheckedChange(!checked) } else Modifier)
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
                tint = palette.textPrimary.copy(alpha = if (enabled) 1f else 0.45f),
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary.copy(alpha = if (enabled) 1f else 0.45f),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary.copy(alpha = if (enabled) 1f else 0.45f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

/**
 * The card as Discord will draw it: heading, sleeve, an optional quality line, a
 * countdown, and up to two buttons.
 *
 * Deliberately not built from our own row primitives — this is a picture of
 * another app's UI, and the only way it does its job is by looking like one.
 * The buttons work, so it doubles as a way to check the links land.
 */
@Composable
private fun RichPresencePreview(
    song: Song?,
    positionMs: Long,
    durationMs: Long,
    heading: String,
    verb: String,
    useDetails: Boolean,
    audioQuality: String?,
    button1Text: String,
    button1Visible: Boolean,
    button2Text: String,
    button2Visible: Boolean,
) {
    val context = LocalContext.current
    val title = song?.title ?: stringResource(R.string.widget_preview_title)
    val artist = song?.artist ?: stringResource(R.string.widget_preview_artist)

    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(
            text = "$verb $heading".uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.W700,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.Top) {
            val artShape = RoundedCornerShape(6.dp)
            if (song?.thumbnailUrl != null) {
                AsyncImage(
                    model = song.artworkAt(CARD_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(84.dp).clip(artShape).thumbnailBorder(artShape),
                )
            } else {
                Box(
                    Modifier
                        .size(84.dp)
                        .clip(artShape)
                        .background(MaterialTheme.colorScheme.outline),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                // Discord bolds whichever line `status_display_type` names, and
                // that is the one it also repeats next to the user's name in a
                // member list — so which of these is emphasised is the whole
                // point of the "Lead with the song" switch.
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    fontWeight = if (useDetails) FontWeight.W700 else FontWeight.W400,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    fontWeight = if (useDetails) FontWeight.W400 else FontWeight.W700,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                audioQuality?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                ProgressLine(positionMs = positionMs, durationMs = durationMs)
            }
        }

        val resolved = { text: String, fallback: String ->
            val chosen = text.ifEmpty { fallback }
            if (song != null) DiscordRPC.resolveVariables(chosen, song) else chosen
        }
        if (button1Visible) {
            Spacer(Modifier.height(12.dp))
            PresenceButton(
                label = resolved(button1Text, DiscordRPC.DEFAULT_BUTTON_1),
                enabled = song != null,
                onClick = {
                    song?.let {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, DiscordRPC.watchUrl(it).toUri()),
                        )
                    }
                },
            )
        }
        if (button2Visible) {
            Spacer(Modifier.height(8.dp))
            PresenceButton(
                label = resolved(button2Text, DiscordRPC.DEFAULT_BUTTON_2),
                enabled = true,
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, DiscordRPC.PROJECT_URL.toUri()),
                    )
                },
            )
        }
    }
}

/** Discord's flat, full-width secondary button. */
@Composable
private fun PresenceButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 0.9f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 1f else 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Elapsed and total, either side of a plain track.
 *
 * Deliberately plain: Discord's own bar is a flat 4px rule, and the wavy
 * indicator this is otherwise shaped like would be this app's idiom leaking
 * into a picture of somewhere else.
 */
@Composable
private fun ProgressLine(positionMs: Long, durationMs: Long) {
    val fraction = if (durationMs > 0) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.outline),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(4.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatClock(positionMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatClock(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(Locale.ROOT, total / 60, total % 60)
}

/**
 * The Discord screen's dialogs, rendered by the activity so their scrim covers
 * the tab bar and mini player like every other alert in the app.
 */
@Composable
fun DiscordDialogHost(
    which: DiscordDialog,
    hazeState: HazeState,
    onDismiss: () -> Unit,
) {
    val rejectedToken = stringResource(R.string.discord_token_rejected)
    when (which) {
        DiscordDialog.TOKEN -> {
            val isMelodicDark = com.music.bitchord.ui.theme.LocalSoundChordVisualConfig.current.isMelodicDark
            val scope = rememberCoroutineScope()
            var input by remember { mutableStateOf("") }
            var error by remember { mutableStateOf<String?>(null) }
            var checking by remember { mutableStateOf(false) }
            val saveToken: () -> Unit = {
                checking = true
                error = null
                scope.launch {
                    val trimmed = input.trim()
                    val info = withContext(Dispatchers.IO) {
                        KizzyRPC.getUserInfo(
                            trimmed,
                            SuperProperties.userAgent,
                            SuperProperties.superPropertiesBase64,
                        )
                    }
                    info.onSuccess {
                        AppSettings.setDiscordAccount(it.username, it.name, it.avatar)
                        AppSettings.setDiscordToken(trimmed)
                        onDismiss()
                    }.onFailure {
                        error = rejectedToken
                        checking = false
                    }
                }
            }
            if (isMelodicDark) {
                com.music.bitchord.ui.melodic.MelodicDiscordTokenSheet(
                    tokenInput = input,
                    onTokenInputChange = { input = it },
                    error = error,
                    loading = checking,
                    onSave = saveToken,
                    onDismiss = onDismiss,
                )
            } else {
                DiscordTokenAlert(
                    hazeState = hazeState,
                    tokenInput = input,
                    onTokenInputChange = { input = it },
                    error = error,
                    loading = checking,
                    // Verified before it is saved, because a token that doesn't work
                    // fails silently later: the presence simply never appears, with
                    // nothing on this screen to say why.
                    onSave = saveToken,
                    onDismiss = onDismiss,
                )
            }
        }

        DiscordDialog.STATUS -> {
            val current by AppSettings.discordStatus.collectAsStateWithLifecycle()
            val copy = localizedStatusCopy()
            DiscordMelodicChoiceSheet(
                title = stringResource(R.string.status),
                message = stringResource(R.string.status_dialog_message),
                options = DiscordPresenceStatus.entries,
                selected = statusOf(current),
                label = { copy.getValue(it).first },
                detail = { copy.getValue(it).second },
                onSelect = {
                    AppSettings.setDiscordStatus(it.value)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }

        DiscordDialog.ACTIVITY_TYPE -> {
            val current by AppSettings.discordActivityType.collectAsStateWithLifecycle()
            // Read out here: `detail` is a plain lambda, so the composable
            // lookup can't happen inside it.
            val name = AppSettings.discordActivityName.value.ifEmpty { appName() }
            val copy = localizedActivityCopy()
            DiscordMelodicChoiceSheet(
                title = stringResource(R.string.activity),
                message = stringResource(R.string.activity_dialog_message),
                options = DiscordActivityKind.entries,
                selected = kindOf(current),
                label = { copy.getValue(it).first },
                detail = { "${copy.getValue(it).second} $name" },
                onSelect = {
                    AppSettings.setDiscordActivityType(it.value)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }

        DiscordDialog.ACTIVITY_NAME -> {
            val current by AppSettings.discordActivityName.collectAsStateWithLifecycle()
            var input by remember { mutableStateOf(current) }
            DiscordMelodicNameSheet(
                title = stringResource(R.string.name),
                message = stringResource(R.string.activity_name_message, appName()),
                placeholder = appName(),
                value = input,
                onValueChange = { input = it },
                onSave = {
                    AppSettings.setDiscordActivityName(input.trim())
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }

        DiscordDialog.BUTTON_1, DiscordDialog.BUTTON_2 -> {
            val first = which == DiscordDialog.BUTTON_1
            val flow = if (first) AppSettings.discordButton1Text else AppSettings.discordButton2Text
            val current by flow.collectAsStateWithLifecycle()
            var input by remember { mutableStateOf(current) }
            TextValueAlert(
                hazeState = hazeState,
                title = if (first) stringResource(R.string.first_button)
                else stringResource(R.string.second_button),
                message = stringResource(R.string.discord_button_variables),
                placeholder = if (first) DiscordRPC.DEFAULT_BUTTON_1 else DiscordRPC.DEFAULT_BUTTON_2,
                value = input,
                onValueChange = { input = it },
                onSave = {
                    if (first) {
                        AppSettings.setDiscordButton1Text(input.trim())
                    } else {
                        AppSettings.setDiscordButton2Text(input.trim())
                    }
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
    }
}

/** The app's own label, minus the dev flavor's suffix. Matches [DiscordRPC]. */
@Composable
private fun appName(): String =
    LocalContext.current.getString(R.string.app_name).removeSuffix(" Dev")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> DiscordMelodicChoiceSheet(
    title: String,
    message: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    detail: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette: MelodicSettingsPalette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                text = title,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    val isSelected = option == selected
                    val rowShape = RoundedCornerShape(18.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(if (isSelected) palette.pillSelectedBg else palette.rowBg)
                            .border(
                                width = if (isSelected) 1.2.dp else 0.75.dp,
                                color = if (isSelected) palette.pillSelectedBorder else palette.border,
                                shape = rowShape,
                            )
                            .clickable { onSelect(option) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label(option),
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = detail(option),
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
                }
            }

            Spacer(Modifier.height(16.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(palette.rowBg)
                    .border(0.75.dp, palette.border, CircleShape)
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.cancel),
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiscordMelodicNameSheet(
    title: String,
    message: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette: MelodicSettingsPalette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                text = title,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(fieldBg)
                    .border(0.75.dp, palette.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = palette.textSecondary,
                        fontSize = 15.sp,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                    ),
                    cursorBrush = SolidColor(palette.textPrimary),
                    modifier = Modifier.fillMaxWidth(),
                )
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
                        .clickable(onClick = onSave)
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
