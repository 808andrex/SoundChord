package com.music.bitchord.ui.screens

import android.app.Activity
import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.music.bitchord.R
import com.music.bitchord.data.backup.BackupFrequency
import com.music.bitchord.data.backup.DriveAuth
import com.music.bitchord.data.backup.DriveBackup
import com.music.bitchord.data.backup.RemoteDevice
import com.music.bitchord.data.backup.ReplaySync
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.melodic.MelodicSettingsPalette
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Settings → Backup and Restore's way in: one row, with how often it syncs on the
 * right, opening [DriveBackupScreen].
 */
@Composable
internal fun DriveBackupSettingsRow(
    title: String,
    badge: String? = null,
    onClick: () -> Unit,
) {
    val settings by DriveBackup.settings.collectAsStateWithLifecycle()
    SettingsRow(
        icon = SfIcons.Cloud,
        title = title,
        subtitle = stringResource(R.string.drive_backup_row_subtitle),
        badge = badge,
        value = when {
            settings.account == null -> stringResource(R.string.off)
            settings.needsSignIn -> stringResource(R.string.drive_sign_in_again)
            settings.needsDevice -> stringResource(R.string.drive_device_not_set)
            else -> settings.frequency.label()
        },
        onClick = onClick,
    )
}

/**
 * Settings → Backup and Restore → Google Drive backup, a page of its own: the account,
 * the last sync and a progress bar while one runs, which device this phone
 * is, how often it syncs, and every device whose listening adds up in Replay.
 *
 * Pushed on the app's navigator like every other Settings page, so Back and the
 * top bar's back button leave it the same way. Its questions — disconnect,
 * remove a device, rename this one — are asked in the app's frosted alerts,
 * which need the app's blur, so they are raised to [com.music.bitchord.MainActivity]
 * the way Settings raises its own.
 *
 * A sync or restore keeps going if the page is left: it runs on
 * [DriveBackup]'s own scope, and the bar picks it up again on coming back.
 */
@Composable
fun DriveBackupScreen(
    contentPadding: PaddingValues,
    /** Opens [DriveDevicesScreen]: back up as a new device, or restore as one. */
    onOpenDevices: () -> Unit,
    onConfirmDisconnect: () -> Unit,
    onConfirmRemove: (RemoteDevice) -> Unit,
    onRename: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by DriveBackup.settings.collectAsStateWithLifecycle()
    val progress by DriveBackup.progress.collectAsStateWithLifecycle()
    val devices by DriveBackup.devices.collectAsStateWithLifecycle()
    val result by DriveBackup.result.collectAsStateWithLifecycle()
    val available = remember { DriveAuth.available(context) }

    var connectError by remember { mutableStateOf<String?>(null) }
    // What to do once the consent sheet is answered: connecting is its own
    // errand, but "Sync now" on a lost grant should carry on afterwards.
    var afterSignIn by remember { mutableStateOf<(() -> Unit)?>(null) }

    // After connecting: a Drive with devices in it means this phone has to be
    // told which it is, so the chooser opens straight away — once, from here,
    // rather than from an effect that would reopen it on every return.
    val afterConnect: () -> Unit = {
        if (DriveBackup.settings.value.needsDevice) onOpenDevices()
    }

    val consent = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { answer ->
        val then = afterSignIn
        afterSignIn = null
        // Backed out of the sheet with nothing to say: nothing to report. A
        // sheet that failed instead (an unregistered app, a network error)
        // still comes back cancelled, but with the reason in its data.
        if (answer.resultCode != Activity.RESULT_OK && answer.data == null) {
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                DriveBackup.finishSignIn(context, answer.data)
                then?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.statusCode != CommonStatusCodes.CANCELED) {
                    connectError = e.message ?: context.getString(R.string.unknown_error)
                }
            } catch (e: Exception) {
                connectError = e.message ?: context.getString(R.string.unknown_error)
            }
        }
    }

    fun signIn(then: () -> Unit) {
        connectError = null
        scope.launch {
            try {
                when (val outcome = DriveBackup.beginSignIn(context)) {
                    is DriveAuth.Outcome.Granted -> {
                        DriveBackup.signedIn(context, outcome.accessToken)
                        then()
                    }
                    is DriveAuth.Outcome.NeedsConsent -> {
                        afterSignIn = then
                        consent.launch(IntentSenderRequest.Builder(outcome.intent.intentSender).build())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                connectError = e.message ?: context.getString(R.string.unknown_error)
            }
        }
    }

    // The device list is looked up each time the page opens, so it never
    // describes a phone that has since been removed or renamed.
    LaunchedEffect(settings.account) {
        if (settings.account != null && !settings.needsSignIn) DriveBackup.refreshDevices(context)
    }

    val running = progress != DriveBackup.Progress.Idle
    val connected = settings.account != null
    val ready = connected && !settings.needsDevice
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
                bottom = contentPadding.calculateBottomPadding() + 32.dp,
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
            text = stringResource(R.string.drive_backup_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(18.dp))

        if (!available) {
            DriveCardColumn(palette = palette) {
                DriveRow(
                    icon = SfIcons.CloudOff,
                    title = stringResource(R.string.drive_backup_unavailable),
                    palette = palette,
                )
            }
            return@Column
        }

        // ---- Last sync, and the bar while one runs --------------------------
        DriveCardColumn(palette = palette) {
            DriveRow(
                icon = if (settings.lastSyncAt > 0 && settings.lastError == null) SfIcons.CloudDone else SfIcons.Cloud,
                title = stringResource(R.string.drive_sync_last),
                value = if (settings.lastSyncAt > 0) {
                    formatWhen(context, settings.lastSyncAt)
                } else {
                    stringResource(R.string.drive_backup_never)
                },
                subtitle = if (running) null else when (val r = result) {
                    is DriveBackup.Result.Restored -> stringResource(
                        R.string.drive_restore_as_done,
                        r.device,
                        context.countOfMonths(r.summary.months),
                    )
                    is DriveBackup.Result.Failed -> stringResource(
                        if (r.restoring) R.string.drive_restore_failed else R.string.drive_sync_failed,
                        r.message,
                    )
                    is DriveBackup.Result.Synced -> stringResource(R.string.drive_sync_done)
                    null -> settings.lastError?.let { stringResource(R.string.drive_sync_failed, it) }
                },
                palette = palette,
            )
            if (running) {
                DriveDivider(palette)
                ProgressBlock(progress)
            }
        }

        Spacer(Modifier.height(14.dp))

        // White pill Sync Now button (matching MelodicYouTubeMusicScreen)
        val syncInteraction = remember { MutableInteractionSource() }
        val syncEnabled = ready && !running
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .graphicsLayer { alpha = if (syncEnabled) 1f else 0.45f }
                .clip(CircleShape)
                .background(palette.textPrimary)
                .clickable(
                    interactionSource = syncInteraction,
                    indication = null,
                    enabled = syncEnabled,
                    onClick = {
                        DriveBackup.clearResult()
                        if (settings.needsSignIn) {
                            signIn { DriveBackup.syncNow(context) }
                        } else {
                            DriveBackup.syncNow(context)
                        }
                    },
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.drive_sync_now),
                color = palette.background,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(24.dp))

        // ---- Account --------------------------------------------------------
        DriveSectionTitle(stringResource(R.string.drive_account_header), palette)
        Spacer(Modifier.height(10.dp))
        DriveCardColumn(palette = palette) {
            val account = settings.account
            when {
                account == null -> DriveRow(
                    icon = SfIcons.Person,
                    title = stringResource(R.string.drive_connect),
                    subtitle = stringResource(R.string.drive_connect_subtitle),
                    showChevron = true,
                    palette = palette,
                    onClick = { signIn(afterConnect) },
                )
                settings.needsSignIn -> DriveRow(
                    icon = SfIcons.Warning,
                    title = account,
                    subtitle = stringResource(R.string.drive_sign_in_again_subtitle),
                    value = stringResource(R.string.drive_sign_in_again),
                    palette = palette,
                    onClick = { signIn {} },
                )
                else -> DriveRow(
                    icon = SfIcons.Person,
                    title = settings.accountName ?: account,
                    subtitle = account.takeIf { settings.accountName != null },
                    value = stringResource(R.string.disconnect),
                    enabled = !running,
                    palette = palette,
                    onClick = onConfirmDisconnect,
                )
            }
        }
        connectError?.let { err ->
            Spacer(Modifier.height(8.dp))
            DriveFooterText(stringResource(R.string.drive_connect_failed, err), palette)
        }

        // ---- This phone -----------------------------------------------------
        if (connected) {
            Spacer(Modifier.height(24.dp))
            DriveSectionTitle(stringResource(R.string.drive_this_phone_header), palette)
            Spacer(Modifier.height(10.dp))
            DriveCardColumn(palette = palette) {
                if (settings.needsDevice) {
                    DriveRow(
                        icon = SfIcons.Warning,
                        title = stringResource(R.string.drive_choose_device),
                        subtitle = stringResource(R.string.drive_choose_device_subtitle),
                        showChevron = true,
                        enabled = !running,
                        palette = palette,
                        onClick = onOpenDevices,
                    )
                } else {
                    DriveRow(
                        icon = SfIcons.Phone,
                        title = settings.identity.deviceName,
                        subtitle = stringResource(R.string.drive_this_phone_subtitle),
                        value = stringResource(R.string.drive_rename),
                        enabled = !running,
                        palette = palette,
                        onClick = {
                            DriveBackup.dismissForkNotice()
                            onRename(settings.identity.deviceName)
                        },
                    )
                }
            }
            settings.forkedTo?.let { forked ->
                Spacer(Modifier.height(8.dp))
                DriveFooterText(stringResource(R.string.drive_forked_notice, forked), palette)
            }
        }

        // ---- Schedule -------------------------------------------------------
        Spacer(Modifier.height(24.dp))
        DriveSectionTitle(stringResource(R.string.drive_auto_sync_header), palette)
        Spacer(Modifier.height(10.dp))
        DriveCardColumn(palette = palette) {
            BackupFrequency.entries.forEachIndexed { index, frequency ->
                if (index > 0) DriveDivider(palette)
                val isSelected = frequency == settings.frequency
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (ready) 1f else 0.45f }
                        .clickable(enabled = ready) { DriveBackup.setFrequency(frequency) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = frequency.label(),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        DriveFooterText(stringResource(R.string.drive_auto_sync_footer), palette)

        Spacer(Modifier.height(12.dp))
        DriveCardColumn(palette = palette) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (ready) 1f else 0.45f }
                    .clickable(enabled = ready) { DriveBackup.setOverCellular(!settings.overCellular) }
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
                        imageVector = SfIcons.SignalCellularAlt,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.drive_over_cellular),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.drive_over_cellular_subtitle),
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                IosSwitch(
                    checked = settings.overCellular,
                    onCheckedChange = DriveBackup::setOverCellular,
                    enabled = ready,
                )
            }
        }

        // ---- Devices --------------------------------------------------------
        if (connected && !settings.needsSignIn) {
            Spacer(Modifier.height(24.dp))
            DriveSectionTitle(stringResource(R.string.drive_devices_header), palette)
            Spacer(Modifier.height(10.dp))
            DriveCardColumn(palette = palette) {
                when (val d = devices) {
                    DriveBackup.Devices.Unknown, DriveBackup.Devices.Checking -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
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
                                imageVector = SfIcons.Cloud,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = stringResource(R.string.drive_devices_checking),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = palette.textPrimary,
                        )
                    }
                    is DriveBackup.Devices.Failed -> DriveRow(
                        icon = SfIcons.ErrorOutline,
                        title = stringResource(R.string.drive_devices_failed, d.message),
                        palette = palette,
                        onClick = { scope.launch { DriveBackup.refreshDevices(context) } },
                    )
                    is DriveBackup.Devices.Loaded -> if (d.list.isEmpty()) {
                        DriveRow(
                            icon = SfIcons.Cloud,
                            title = stringResource(R.string.drive_devices_none),
                            palette = palette,
                        )
                    } else {
                        d.list.forEachIndexed { index, device ->
                            if (index > 0) DriveDivider(palette)
                            val mine = device.deviceId == settings.identity.deviceId
                            DriveRow(
                                icon = SfIcons.Phone,
                                title = device.name,
                                subtitle = describe(device),
                                value = if (mine) stringResource(R.string.drive_this_phone) else null,
                                enabled = !running,
                                palette = palette,
                                onClick = { onConfirmRemove(device) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            DriveFooterText(stringResource(R.string.drive_devices_footer), palette)
        }

        // ---- Restore --------------------------------------------------------
        Spacer(Modifier.height(24.dp))
        DriveSectionTitle(stringResource(R.string.drive_restore_header), palette)
        Spacer(Modifier.height(10.dp))
        DriveCardColumn(palette = palette) {
            DriveRow(
                icon = SfIcons.FileDownload,
                title = stringResource(R.string.drive_restore_as_title),
                subtitle = stringResource(
                    if (connected) R.string.drive_restore_as_subtitle else R.string.drive_restore_connect_first,
                ),
                showChevron = true,
                enabled = connected && !settings.needsSignIn && !running,
                palette = palette,
                onClick = onOpenDevices,
            )
        }
        Spacer(Modifier.height(8.dp))
        DriveFooterText(stringResource(R.string.drive_backup_footer), palette)
    }
}

@Composable
private fun DriveSectionTitle(text: String, palette: MelodicSettingsPalette) {
    Text(
        text = text,
        color = palette.textPrimary,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}

@Composable
private fun DriveFooterText(text: String, palette: MelodicSettingsPalette) {
    Text(
        text = text,
        color = palette.textSecondary,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun DriveCardColumn(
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
private fun DriveDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 2.dp),
        thickness = 0.75.dp,
        color = palette.border,
    )
}

@Composable
private fun DriveRow(
    icon: ImageVector,
    title: String,
    palette: MelodicSettingsPalette,
    subtitle: String? = null,
    value: String? = null,
    showChevron: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .then(
                if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier,
            )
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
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

/** What is happening, in words, over a bar that fills as it goes. */
@Composable
private fun ProgressBlock(progress: DriveBackup.Progress) {
    val step = (progress as? DriveBackup.Progress.Running)?.step
    val (text, fraction) = when (step) {
        null, ReplaySync.Step.Preparing -> stringResource(R.string.drive_sync_preparing) to null
        is ReplaySync.Step.Uploading -> stringResource(
            R.string.drive_sync_uploading,
            (step.done + 1).coerceAtMost(step.total).coerceAtLeast(1),
            step.total.coerceAtLeast(1),
        ) to step.done.fractionOf(step.total)
        is ReplaySync.Step.Downloading -> stringResource(
            R.string.drive_sync_downloading,
            step.device,
            (step.done + 1).coerceAtMost(step.total),
            step.total,
        ) to step.done.fractionOf(step.total)
        ReplaySync.Step.Restoring -> stringResource(R.string.drive_backup_restoring) to null
    }
    Column(Modifier.padding(horizontal = ROW_INSET, vertical = 14.dp)) {
        Text(
            text = if (fraction != null) "$text · ${(fraction * 100).toInt()}%" else text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        DriveProgressBar(fraction)
    }
}

/** Drawn as Downloads draws its batch bar: thin, round-capped, no gap. */
@Composable
internal fun DriveProgressBar(fraction: Float?) {
    val modifier = Modifier
        .fillMaxWidth()
        .height(4.dp)
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    if (fraction != null) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = modifier,
            color = color,
            trackColor = track,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    } else {
        LinearProgressIndicator(
            modifier = modifier,
            color = color,
            trackColor = track,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
        )
    }
}

private fun Int.fractionOf(total: Int): Float? =
    if (total > 0) (toFloat() / total).coerceIn(0f, 1f) else null

@Composable
private fun BackupFrequency.label(): String = stringResource(
    when (this) {
        BackupFrequency.OFF -> R.string.off
        BackupFrequency.DAILY -> R.string.drive_frequency_daily
        BackupFrequency.WEEKLY -> R.string.drive_frequency_weekly
        BackupFrequency.MONTHLY -> R.string.drive_frequency_monthly
    },
)

/** "Synced 12 Nov, 21:04 · 14 months · 1.2 MB" — enough to tell devices apart. */
@Composable
internal fun describe(device: RemoteDevice): String {
    val context = LocalContext.current
    return listOfNotNull(
        device.updatedAt.takeIf { it > 0 }?.let { stringResource(R.string.drive_device_synced, formatWhen(context, it)) },
        pluralStringResource(R.plurals.listening_month_count, device.months, device.months),
        device.sizeBytes.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) },
    ).joinToString(" · ")
}

internal fun formatWhen(context: Context, millis: Long): String = DateUtils.formatDateTime(
    context,
    millis,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
)
