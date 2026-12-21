package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.backup.DriveBackup
import com.music.bitchord.data.backup.RemoteDevice
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.melodic.MelodicSettingsPalette
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import kotlinx.coroutines.launch

/**
 * Settings → Backup and Restore → Google Drive backup → which device this phone is.
 */
@Composable
fun DriveDevicesScreen(
    contentPadding: PaddingValues,
    onConfirmRestore: (RemoteDevice) -> Unit,
    /** Leaves the page: the choice is made. */
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = onDone,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by DriveBackup.settings.collectAsStateWithLifecycle()
    val devices by DriveBackup.devices.collectAsStateWithLifecycle()
    val palette = rememberMelodicSettingsPalette()

    LaunchedEffect(Unit) { DriveBackup.refreshDevices(context) }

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
            text = stringResource(R.string.drive_devices_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(18.dp))

        if (settings.needsDevice) {
            DriveDevicesCardColumn(palette = palette) {
                DriveDeviceActionRow(
                    icon = SfIcons.CloudUpload,
                    title = stringResource(R.string.drive_new_device),
                    subtitle = DriveBackup.deviceName(),
                    palette = palette,
                    onClick = {
                        DriveBackup.chooseNewDevice(context)
                        onDone()
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.drive_new_device_footer),
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(24.dp))
        }

        Text(
            text = stringResource(R.string.drive_restore_as_header),
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Spacer(Modifier.height(10.dp))

        DriveDevicesCardColumn(palette = palette) {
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
                is DriveBackup.Devices.Failed -> DriveDeviceActionRow(
                    icon = SfIcons.ErrorOutline,
                    title = stringResource(R.string.drive_devices_failed, d.message),
                    palette = palette,
                    onClick = { scope.launch { DriveBackup.refreshDevices(context) } },
                )
                is DriveBackup.Devices.Loaded -> {
                    val others = d.list.filter { it.deviceId != settings.identity.deviceId }
                    if (others.isEmpty()) {
                        DriveDeviceActionRow(
                            icon = SfIcons.Cloud,
                            title = stringResource(R.string.drive_devices_none_other),
                            palette = palette,
                        )
                    } else {
                        others.forEachIndexed { index, device ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 2.dp),
                                    thickness = 0.75.dp,
                                    color = palette.border,
                                )
                            }
                            DriveDeviceRestoreRow(
                                device = device,
                                detail = describe(device),
                                palette = palette,
                                onRestore = { onConfirmRestore(device) },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.drive_restore_as_footer),
            color = palette.textSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun DriveDevicesCardColumn(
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
private fun DriveDeviceActionRow(
    icon: ImageVector,
    title: String,
    palette: MelodicSettingsPalette,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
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
        if (onClick != null) {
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
private fun DriveDeviceRestoreRow(
    device: RemoteDevice,
    detail: String,
    palette: MelodicSettingsPalette,
    onRestore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRestore)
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
                imageVector = SfIcons.Phone,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = detail,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.textPrimary)
                .clickable(onClick = onRestore)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.drive_restore_action),
                color = palette.background,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
