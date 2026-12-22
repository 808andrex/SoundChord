package com.music.bitchord.ui.melodic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.bitchord.R
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceHealth
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.addon.AddonQualityOption
import com.music.bitchord.ui.components.FieldConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val DialogSurfaceDark = Color(0xFF1A1A1A)
private val DialogOptionSelectedDark = Color(0xFF232327)
private val DialogOptionUnselectedDark = Color(0xFF141416)
private val DialogInputBgDark = Color(0xFF2A2A2A)
private val DialogShape = RoundedCornerShape(24.dp)
private val OptionRowShape = RoundedCornerShape(18.dp)
private val InputFieldShape = RoundedCornerShape(16.dp)

@Composable
private fun MelodicDialogFrame(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val surfaceColor = if (palette.isLight) palette.cardBg else DialogSurfaceDark

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(DialogShape)
                .background(surfaceColor)
                .border(1.dp, palette.border, DialogShape)
                .padding(20.dp),
            content = content,
        )
    }
}

@Composable
private fun MelodicQualityOptionRow(
    title: String,
    detail: String?,
    selected: Boolean,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    val targetBg = when {
        palette.isLight && selected -> palette.rowBg
        palette.isLight -> Color(0xFFF7F7FA)
        selected -> DialogOptionSelectedDark
        else -> DialogOptionUnselectedDark
    }
    val bg by animateColorAsState(targetBg, tween(180), label = "qualityRowBg")
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "qualityCheck",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OptionRowShape)
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) palette.textPrimary.copy(alpha = 0.22f) else palette.border,
                shape = OptionRowShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!detail.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = detail,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.textSecondary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = checkScale
                    scaleY = checkScale
                    alpha = checkScale
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MelodicAudioQualityPickerDialog(
    isWifi: Boolean,
    selected: AudioQuality,
    onSelect: (AudioQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = remember { AudioQuality.entries.reversed() }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(if (isWifi) R.string.on_wifi else R.string.on_mobile_data),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.audio_quality_connection,
                    stringResource(if (isWifi) R.string.wifi else R.string.mobile_data)
                        .lowercase(Locale.getDefault()),
                ),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.forEach { quality ->
                    MelodicSheetRadioOptionRow(
                        title = stringResource(
                            when (quality) {
                                AudioQuality.LOW -> R.string.low
                                AudioQuality.MEDIUM -> R.string.medium
                                AudioQuality.HIGH -> R.string.high
                                AudioQuality.LOSSLESS -> R.string.lossless
                            },
                        ),
                        subtitle = stringResource(R.string.quality_hourly, quality.detail, quality.hourly),
                        tag = null,
                        selected = quality == selected,
                        palette = palette,
                        onClick = { onSelect(quality) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            MelodicSheetPillButton(
                label = stringResource(R.string.cancel),
                palette = palette,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicAddonQualitySheet(
    config: SourceConfig,
    onSelect: (AddonQualityOption) -> Unit,
    onOpenSettings: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = config.qualityOptions
    val selected = config.activeQuality

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardBg,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 0.dp,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            MelodicSourceIcon(
                config = config,
                size = 64.dp,
                cornerRadius = 18.dp,
                palette = palette,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = config.displayName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.melodic_audio_quality_streaming_subtitle),
                fontSize = 13.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (options.isNotEmpty()) {
                    options.forEach { option ->
                        MelodicSheetRadioOptionRow(
                            title = option.label,
                            tag = addonQualityTag(option.label),
                            selected = option == selected,
                            palette = palette,
                            onClick = { onSelect(option) },
                        )
                    }
                } else {
                    MelodicSheetRadioOptionRow(
                        title = stringResource(R.string.melodic_audio_quality_auto),
                        tag = "FLAC",
                        selected = true,
                        palette = palette,
                        onClick = onDismiss,
                    )
                }

                if (onOpenSettings != null) {
                    Spacer(Modifier.height(4.dp))
                    val settingsBg = if (palette.isLight) Color(0xFFF7F7FA) else DialogOptionUnselectedDark
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(OptionRowShape)
                            .background(settingsBg)
                            .border(1.dp, palette.border, OptionRowShape)
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(palette.iconCircleBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(
                                R.string.melodic_audio_quality_addon_settings,
                                config.displayName,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicSheetRadioOptionRow(
    title: String,
    tag: String?,
    selected: Boolean,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    val targetBg = when {
        palette.isLight && selected -> palette.rowBg
        palette.isLight -> Color(0xFFF7F7FA)
        selected -> DialogOptionSelectedDark
        else -> DialogOptionUnselectedDark
    }
    val bg by animateColorAsState(targetBg, tween(180), label = "sheetOptionBg")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OptionRowShape)
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) palette.textPrimary.copy(alpha = 0.22f) else palette.border,
                shape = OptionRowShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(
                    width = 1.8.dp,
                    color = if (selected) palette.textPrimary else palette.textSecondary.copy(alpha = 0.6f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(palette.textPrimary),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.textSecondary,
                )
            }
        }
        if (!tag.isNullOrBlank() && !tag.equals(title, ignoreCase = true)) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = tag,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.3.sp,
                color = palette.textSecondary,
                maxLines = 1,
            )
        }
    }
}

private fun addonQualityTag(label: String): String? {
    val upper = label.trim().uppercase()
    return when {
        "HI-RES" in upper || "HIRES" in upper || "24-BIT" in upper || "24BIT" in upper -> "HI-RES FLAC"
        "LOSSLESS" in upper || "FLAC" in upper || "SIN PÉRDIDA" in upper -> "FLAC"
        "320" in upper -> "320 KBPS"
        "256" in upper -> "256 KBPS"
        "192" in upper -> "192 KBPS"
        "160" in upper -> "160 KBPS"
        "128" in upper -> "128 KBPS"
        "96" in upper -> "96 KBPS"
        "64" in upper -> "64 KBPS"
        else -> null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicSourceEditorDialog(
    config: SourceConfig,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onDelete: () -> Unit,
    scope: CoroutineScope,
) {
    val palette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = SourceRegistry.config(config.id) == null
    var baseUrl by remember { mutableStateOf(config.baseUrl) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusIsGood by remember { mutableStateOf(false) }

    val connected = stringResource(R.string.connected)
    val unreadable = stringResource(R.string.source_unrecognised)
    val alreadyAdded = stringResource(R.string.source_already_added)

    fun run(thenSave: Boolean) {
        busy = true
        status = null
        scope.launch {
            val identified = withContext(Dispatchers.IO) {
                runCatching { SourceRegistry.identify(baseUrl.trim(), config.takeUnless { isNew }) }
                    .getOrElse { Result.failure(it) }
            }
            val found = identified.getOrNull()
            if (found == null) {
                statusIsGood = false
                status = identified.exceptionOrNull()?.message ?: unreadable
                busy = false
                return@launch
            }

            SourceRegistry.duplicateOf(found.baseUrl, exceptId = config.id.takeUnless { isNew })
                ?.let { existing ->
                    statusIsGood = false
                    status = String.format(alreadyAdded, existing.displayName)
                    busy = false
                    return@launch
                }

            val health = withContext(Dispatchers.IO) {
                runCatching { SourceRegistry.probeCandidate(found) }
                    .getOrElse { SourceHealth.Unreachable(it.message ?: "Failed") }
            }
            statusIsGood = health.isOk
            status = when (health) {
                is SourceHealth.Ok -> listOfNotNull(
                    connected,
                    found.kind.label,
                    health.detail,
                ).joinToString(" · ")
                is SourceHealth.Rejected -> health.reason
                is SourceHealth.Unreachable -> health.reason
            }
            busy = false

            if (thenSave) {
                if (isNew) SourceRegistry.add(found) else SourceRegistry.update(found)
                onSaved()
            }
        }
    }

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
                text = if (isNew) stringResource(R.string.add_addon) else config.displayName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = status ?: stringResource(R.string.addon_url_description),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = when {
                    status == null -> palette.textSecondary
                    statusIsGood -> Color(0xFF8BE07A)
                    else -> Color(0xFFFF6961)
                },
            )
            Spacer(Modifier.height(16.dp))
            MelodicDialogInputField(
                value = baseUrl,
                onValueChange = {
                    baseUrl = it
                    status = null
                },
                placeholder = "https://my-addon.example.com",
                keyboardType = KeyboardType.Uri,
                palette = palette,
            )
            Spacer(Modifier.height(18.dp))

            // Primary actions row: Test + Save
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MelodicSheetPillButton(
                    label = stringResource(if (busy) R.string.testing else R.string.test),
                    palette = palette,
                    enabled = baseUrl.isNotBlank() && !busy,
                    onClick = { run(thenSave = false) },
                    modifier = Modifier.weight(1f),
                )
                MelodicSheetPillButton(
                    label = stringResource(R.string.save),
                    palette = palette,
                    primary = true,
                    enabled = baseUrl.isNotBlank() && !busy,
                    onClick = { run(thenSave = true) },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            // Secondary actions row: Remove (when editing) + Cancel
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!isNew) {
                    MelodicSheetPillButton(
                        label = stringResource(R.string.delete),
                        palette = palette,
                        destructive = true,
                        enabled = !busy,
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                    )
                }
                MelodicSheetPillButton(
                    label = stringResource(R.string.cancel),
                    palette = palette,
                    enabled = !busy,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun MelodicSheetPillButton(
    label: String,
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bg = when {
        destructive -> Color(0xFF3E181B)
        primary -> palette.textPrimary
        else -> palette.rowBg
    }
    val textColor = when {
        destructive -> Color(0xFFFF6961)
        primary -> palette.background
        else -> palette.textPrimary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(bg)
            .then(
                if (!primary) Modifier.border(0.75.dp, palette.border, CircleShape) else Modifier,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicServerEditorDialog(
    title: String,
    description: String,
    fields: List<FieldConfig>,
    canSubmit: (List<String>) -> Boolean,
    testFailedRes: Int,
    onTest: suspend (List<String>) -> Result<Unit>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val states = remember { fields.map { mutableStateOf(it.initial) } }
    var status by remember { mutableStateOf<String?>(null) }
    var statusIsGood by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    val values = states.map { it.value }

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
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = status ?: description,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = when {
                    status == null -> palette.textSecondary
                    statusIsGood -> Color(0xFF8BE07A)
                    else -> Color(0xFFFF6961)
                },
            )
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                fields.forEachIndexed { index, field ->
                    MelodicDialogInputField(
                        value = states[index].value,
                        onValueChange = {
                            states[index].value = it
                            status = null
                        },
                        placeholder = field.placeholder,
                        keyboardType = field.keyboardType,
                        isPassword = field.isPassword,
                        palette = palette,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MelodicSheetPillButton(
                    label = stringResource(if (testing) R.string.testing else R.string.test),
                    palette = palette,
                    enabled = canSubmit(values) && !testing,
                    onClick = {
                        testing = true
                        status = null
                        scope.launch {
                            onTest(values).fold(
                                onSuccess = {
                                    status = context.getString(R.string.connected)
                                    statusIsGood = true
                                },
                                onFailure = {
                                    status = context.getString(
                                        testFailedRes,
                                        it.message ?: context.getString(R.string.failed),
                                    )
                                    statusIsGood = false
                                },
                            )
                            testing = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                MelodicSheetPillButton(
                    label = stringResource(R.string.save),
                    palette = palette,
                    primary = true,
                    enabled = canSubmit(values) && !testing,
                    onClick = { onSave(values) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            MelodicSheetPillButton(
                label = stringResource(R.string.cancel),
                palette = palette,
                enabled = !testing,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicMonochromeMirrorSheet(
    initialUrl: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var urlInput by remember { mutableStateOf(initialUrl) }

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
                text = "Monochrome",
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.melodic_monochrome_mirror_description),
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(16.dp))
            MelodicDialogInputField(
                value = urlInput,
                onValueChange = { urlInput = it },
                placeholder = stringResource(R.string.melodic_monochrome_mirror_hint),
                keyboardType = KeyboardType.Uri,
                palette = palette,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MelodicSheetPillButton(
                    label = stringResource(R.string.cancel),
                    palette = palette,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                MelodicSheetPillButton(
                    label = stringResource(R.string.save),
                    palette = palette,
                    primary = true,
                    onClick = { onSave(urlInput) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicDiscordTokenSheet(
    tokenInput: String,
    onTokenInputChange: (String) -> Unit,
    error: String?,
    loading: Boolean,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fieldBg = if (palette.isLight) palette.searchBg else DialogInputBgDark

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
                text = stringResource(R.string.discord_token),
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = error ?: stringResource(R.string.discord_token_description),
                color = if (error != null) Color(0xFFFF6961) else palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(InputFieldShape)
                    .background(fieldBg)
                    .border(0.75.dp, palette.border, InputFieldShape)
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
                            text = stringResource(R.string.discord_token),
                            color = palette.textSecondary,
                            fontSize = 15.sp,
                        )
                    }
                    BasicTextField(
                        value = tokenInput,
                        onValueChange = onTokenInputChange,
                        singleLine = true,
                        textStyle = TextStyle(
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
                MelodicSheetPillButton(
                    label = stringResource(R.string.cancel),
                    palette = palette,
                    enabled = !loading,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                MelodicSheetPillButton(
                    label = stringResource(if (loading) R.string.testing else R.string.save),
                    palette = palette,
                    primary = true,
                    enabled = tokenInput.isNotBlank() && !loading,
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicConfirmationSheet(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelLabel: String? = null,
    destructive: Boolean = false,
) {
    val palette = rememberMelodicSettingsPalette()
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
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
            )
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MelodicSheetPillButton(
                    label = cancelLabel ?: stringResource(R.string.cancel),
                    palette = palette,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                MelodicSheetPillButton(
                    label = confirmLabel,
                    palette = palette,
                    primary = !destructive,
                    destructive = destructive,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicInfoSheet(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    confirmLabel: String? = null,
) {
    val palette = rememberMelodicSettingsPalette()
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
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
            )
            Spacer(Modifier.height(18.dp))
            MelodicSheetPillButton(
                label = confirmLabel ?: stringResource(R.string.accept),
                palette = palette,
                primary = true,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun MelodicConfirmationDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelLabel: String? = null,
) {
    val palette = rememberMelodicSettingsPalette()

    MelodicDialogFrame(onDismiss = onDismiss) {
        Text(
            text = title,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = palette.textSecondary,
            modifier = Modifier
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState()),
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            MelodicDialogPillButton(
                label = cancelLabel ?: stringResource(R.string.cancel),
                palette = palette,
                onClick = onDismiss,
            )
            MelodicDialogPillButton(
                label = confirmLabel,
                palette = palette,
                primary = true,
                onClick = onConfirm,
            )
        }
    }
}

@Composable
fun MelodicInfoDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    actionLabel: String? = null,
) {
    val palette = rememberMelodicSettingsPalette()

    MelodicDialogFrame(onDismiss = onDismiss) {
        Text(
            text = title,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = palette.textSecondary,
            modifier = Modifier
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState()),
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            MelodicDialogPillButton(
                label = actionLabel ?: stringResource(android.R.string.ok),
                palette = palette,
                primary = true,
                onClick = onDismiss,
            )
        }
    }
}

@Composable
private fun MelodicDialogInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    palette: MelodicSettingsPalette,
    isPassword: Boolean = false,
) {
    val fieldBg = if (palette.isLight) palette.rowBg else DialogInputBgDark

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InputFieldShape)
            .background(fieldBg)
            .border(1.dp, palette.border, InputFieldShape)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = palette.textMuted,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = palette.textPrimary,
                fontSize = 14.sp,
            ),
            cursorBrush = SolidColor(palette.textPrimary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MelodicDialogPillButton(
    label: String,
    palette: MelodicSettingsPalette,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bg = when {
        destructive -> Color(0xFF3E181B)
        primary -> palette.textPrimary
        else -> palette.rowBg
    }
    val textColor = when {
        destructive -> Color(0xFFFF6961)
        primary -> palette.background
        else -> palette.textPrimary
    }

    Box(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, palette.border, RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
