package com.music.bitchord.ui.melodic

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.auth.GoogleAccountSession
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons

private val ConnectedGreen = Color(0xFF34C759)
private val DangerRed = Color(0xFFF07A70)

/**
 * YouTube Music integration screen for Melodic Dark, styled after Mochy Music
 * and backed exclusively by real SoundChord account, profile, sync, and audio settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicYouTubeMusicScreen(
    signedIn: Boolean,
    account: Account?,
    channelName: String?,
    googleAccounts: List<GoogleAccountSession>,
    activeAccountId: String?,
    activeProfileId: String?,
    isSyncing: Boolean,
    onSignIn: () -> Unit,
    onSyncLibrary: () -> Unit,
    onLoadChannels: () -> Unit,
    onSelectProfile: (accountId: String, profileId: String) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (accountId: String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val youtubePremiumAudio by AppSettings.youtubePremiumAudio.collectAsStateWithLifecycle()
    val ytmReportPlaybackHistory by AppSettings.ytmReportPlaybackHistory.collectAsStateWithLifecycle()
    val ytmPersonalizeFeeds by AppSettings.ytmPersonalizeFeeds.collectAsStateWithLifecycle()
    val ytmSyncOnLaunch by AppSettings.ytmSyncOnLaunch.collectAsStateWithLifecycle()
    val seenNewFeatures by AppSettings.seenNewFeatures.collectAsStateWithLifecycle()
    val youtubePremiumIsNew = AppSettings.FEATURE_YOUTUBE_PREMIUM_AUDIO !in seenNewFeatures

    var showAccountSheet by remember { mutableStateOf(false) }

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
            text = "YouTube Music",
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(20.dp))

        // Account Hero Card
        val cardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardBg)
                .border(0.75.dp, palette.border, cardShape)
                .clickable(enabled = !signedIn, onClick = onSignIn)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!account?.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = account?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(0.75.dp, palette.border, CircleShape),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(palette.iconCircleBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SfIcons.Person,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account?.name
                            ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    val subline = listOfNotNull(
                        channelName?.takeIf { it.isNotBlank() && it != account?.name },
                        account?.email?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank {
                        stringResource(
                            if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                        )
                    }
                    Text(
                        text = subline,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (signedIn) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ConnectedGreen.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ConnectedGreen),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.melodic_ytm_connected_pill),
                                color = ConnectedGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (!signedIn) {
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

        if (signedIn) {
            Spacer(Modifier.height(12.dp))

            // Primary Sync Now Pill Button
            val syncInteraction = remember { MutableInteractionSource() }
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(palette.textPrimary)
                    .clickable(
                        interactionSource = syncInteraction,
                        indication = null,
                        enabled = !isSyncing,
                        onClick = onSyncLibrary,
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.background,
                    )
                    Spacer(Modifier.width(10.dp))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = palette.background,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = stringResource(
                        if (isSyncing) R.string.melodic_ytm_syncing else R.string.melodic_ytm_sync_now,
                    ),
                    color = palette.background,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(16.dp))

            // Account & Audio settings card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.cardBg)
                    .border(0.75.dp, palette.border, cardShape)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onLoadChannels()
                            showAccountSheet = true
                        }
                        .padding(vertical = 12.dp),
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
                            imageVector = SfIcons.SwitchAccount,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.melodic_ytm_switch_or_add),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = channelName ?: account?.name ?: stringResource(R.string.default_youtube_profile),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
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

                HorizontalDivider(thickness = 0.75.dp, color = palette.border)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            AppSettings.markFeatureSeen(AppSettings.FEATURE_YOUTUBE_PREMIUM_AUDIO)
                            AppSettings.setYoutubePremiumAudio(!youtubePremiumAudio)
                        }
                        .padding(vertical = 12.dp),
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
                            imageVector = SfIcons.AutoAwesome,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.youtube_premium_audio),
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (youtubePremiumIsNew) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_badge_new),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.youtube_premium_audio_subtitle),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    IosSwitch(
                        checked = youtubePremiumAudio,
                        onCheckedChange = { enabled ->
                            AppSettings.markFeatureSeen(AppSettings.FEATURE_YOUTUBE_PREMIUM_AUDIO)
                            AppSettings.setYoutubePremiumAudio(enabled)
                        },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.account_profiles_help),
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Spacer(Modifier.height(24.dp))

            // Section: What stays in sync
            Text(
                text = stringResource(R.string.melodic_ytm_sync_section),
                color = palette.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 2.dp),
            )

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.cardBg)
                    .border(0.75.dp, palette.border, cardShape)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                YouTubeSyncSwitchRow(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.melodic_ytm_report_history),
                    subtitle = stringResource(R.string.melodic_ytm_report_history_subtitle),
                    checked = ytmReportPlaybackHistory,
                    onCheckedChange = AppSettings::setYtmReportPlaybackHistory,
                    palette = palette,
                )
                HorizontalDivider(thickness = 0.75.dp, color = palette.border)
                YouTubeSyncSwitchRow(
                    icon = Icons.Rounded.Home,
                    title = stringResource(R.string.melodic_ytm_personalize_feeds),
                    subtitle = stringResource(R.string.melodic_ytm_personalize_feeds_subtitle),
                    checked = ytmPersonalizeFeeds,
                    onCheckedChange = AppSettings::setYtmPersonalizeFeeds,
                    palette = palette,
                )
                HorizontalDivider(thickness = 0.75.dp, color = palette.border)
                YouTubeSyncSwitchRow(
                    icon = Icons.Rounded.LibraryMusic,
                    title = stringResource(R.string.melodic_ytm_sync_on_launch),
                    subtitle = stringResource(R.string.melodic_ytm_sync_on_launch_subtitle),
                    checked = ytmSyncOnLaunch,
                    onCheckedChange = AppSettings::setYtmSyncOnLaunch,
                    palette = palette,
                )
            }

            Spacer(Modifier.height(22.dp))

            // Sign Out Pill Button
            val signOutInteraction = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(0.75.dp, palette.border, CircleShape)
                    .clickable(
                        interactionSource = signOutInteraction,
                        indication = null,
                        onClick = onSignOut,
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.sign_out),
                    color = DangerRed,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showAccountSheet) {
        MelodicAccountSwitcherSheet(
            accounts = googleAccounts,
            activeAccountId = activeAccountId,
            activeProfileId = activeProfileId,
            palette = palette,
            onSelect = { accId, profId ->
                showAccountSheet = false
                onSelectProfile(accId, profId)
            },
            onAddAccount = {
                showAccountSheet = false
                onAddAccount()
            },
            onRemoveAccount = { accId ->
                onRemoveAccount(accId)
                if (googleAccounts.size <= 1) showAccountSheet = false
            },
            onDismiss = { showAccountSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicAccountSwitcherSheet(
    accounts: List<GoogleAccountSession>,
    activeAccountId: String?,
    activeProfileId: String?,
    palette: MelodicSettingsPalette,
    onSelect: (accountId: String, profileId: String) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (accountId: String) -> Unit,
    onDismiss: () -> Unit,
) {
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
                text = stringResource(R.string.melodic_ytm_switch_or_add),
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))

            accounts.forEach { session ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(palette.rowBg)
                        .border(0.75.dp, palette.border, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (session.name.isNotBlank()) {
                                Text(
                                    text = session.name,
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (session.email.isNotBlank()) {
                                Text(
                                    text = session.email,
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (accounts.size > 1) {
                            IconButton(
                                onClick = { onRemoveAccount(session.accountId) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.melodic_ytm_remove_account),
                                    tint = DangerRed,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    if (session.profiles.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(thickness = 0.75.dp, color = palette.border)
                        Spacer(Modifier.height(6.dp))
                        session.profiles.forEach { profile ->
                            val isSelected = session.accountId == activeAccountId &&
                                profile.profileId == activeProfileId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelect(session.accountId, profile.profileId) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!profile.avatar.isNullOrBlank()) {
                                    AsyncImage(
                                        model = profile.avatar,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(palette.iconCircleBg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = SfIcons.Person,
                                            contentDescription = null,
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        color = palette.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (profile.handle.isNotBlank()) {
                                        Text(
                                            text = profile.handle,
                                            color = palette.textSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = ConnectedGreen,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(palette.rowBg)
                    .border(0.75.dp, palette.border, CircleShape)
                    .clickable(onClick = onAddAccount)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.melodic_ytm_add_account),
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun YouTubeSyncSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: MelodicSettingsPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 12.dp),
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
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
