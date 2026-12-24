package com.music.bitchord.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.listentogether.ServerConnectionState
import com.music.bitchord.data.listentogether.ServerUrlValidationResult
import com.music.bitchord.ui.components.AddonEditorAlert
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * The party server's address, on the card an addon is added with (Liquid Glass),
 * or in a [ModalBottomSheet] when [AppVisualTheme.MELODIC_DARK] is active.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyServerEditor(hazeState: HazeState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customServer by ListenTogether.customServerUrl.collectAsStateWithLifecycle()
    val party by ListenTogether.state.collectAsStateWithLifecycle()
    val isMelodicDark = LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.MELODIC_DARK

    var input by remember { mutableStateOf(customServer) }
    var status by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var busy by remember { mutableStateOf(false) }

    val testServer: () -> Unit = {
        when (val validation = ListenTogether.parseAndNormalizeServerUrl(input)) {
            is ServerUrlValidationResult.Invalid ->
                status = context.getString(validation.error.toMessageRes()) to false

            is ServerUrlValidationResult.Valid -> {
                busy = true
                status = null
                scope.launch {
                    val probe = ListenTogether.probeHealthWithLatency(
                        validation.normalizedUrl,
                        SERVER_PROBE_TIMEOUT_MS,
                    )
                    status = if (probe.isOnline) {
                        context.getString(R.string.listen_together_server_online, probe.latencyMs) to true
                    } else {
                        context.getString(R.string.listen_together_server_offline) to false
                    }
                    busy = false
                }
            }
        }
    }

    val save: () -> Unit = {
        when (val validation = ListenTogether.parseAndNormalizeServerUrl(input)) {
            is ServerUrlValidationResult.Invalid ->
                status = context.getString(validation.error.toMessageRes()) to false

            is ServerUrlValidationResult.Valid -> {
                busy = true
                status = null
                scope.launch {
                    val resolved = ListenTogether.setCustomServerUrl(validation.normalizedUrl)
                    busy = false
                    val messageRes = when (resolved) {
                        is ServerConnectionState.CustomOnline ->
                            R.string.listen_together_custom_server_connected
                        is ServerConnectionState.CustomFallback ->
                            R.string.listen_together_custom_server_unreachable_fallback
                        is ServerConnectionState.DefaultOnline ->
                            R.string.listen_together_switched_to_default
                        is ServerConnectionState.Offline ->
                            if (ListenTogether.customServerUrl.value.isNotBlank()) {
                                R.string.listen_together_status_all_offline
                            } else {
                                R.string.listen_together_server_offline
                            }
                        ServerConnectionState.Checking -> null
                    }
                    if (messageRes != null) {
                        Toast.makeText(context, context.getString(messageRes), Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                }
            }
        }
    }

    val remove: () -> Unit = {
        busy = true
        status = null
        scope.launch {
            ListenTogether.setCustomServerUrl("")
            busy = false
            Toast.makeText(
                context,
                context.getString(R.string.listen_together_switched_to_default),
                Toast.LENGTH_SHORT,
            ).show()
            onDismiss()
        }
    }

    val onRemoveAction = remove.takeIf { customServer.isNotBlank() && !party.inParty }

    if (isMelodicDark) {
        val palette = rememberMelodicSettingsPalette()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetBg = if (palette.isLight) palette.cardBg else Color(0xFF141416)
        val fieldShape = RoundedCornerShape(16.dp)
        val borderColor = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)

        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = sheetBg,
            contentColor = palette.textPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp,
            dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textMuted) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
            ) {
                Text(
                    text = stringResource(R.string.listen_together_custom_server),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.listen_together_custom_server_footer),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(fieldShape)
                        .background(palette.rowBg)
                        .border(1.dp, borderColor, fieldShape)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    if (input.isEmpty()) {
                        Text(
                            text = "https://party.example.com",
                            color = palette.textMuted,
                            fontSize = 15.sp,
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = {
                            input = it
                            status = null
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (input.isNotBlank() && !busy) save() },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                status?.let { (message, isGood) ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = message,
                        fontSize = 13.sp,
                        color = if (isGood) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = testServer,
                        enabled = input.isNotBlank() && !busy,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(stringResource(R.string.test))
                    }
                    Button(
                        onClick = save,
                        enabled = input.isNotBlank() && !busy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (onRemoveAction != null) {
                        TextButton(onClick = onRemoveAction, enabled = !busy) {
                            Text(
                                text = stringResource(R.string.listen_together_remove_server),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        Spacer(Modifier)
                    }
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.cancel),
                            color = palette.textSecondary,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    } else {
        AddonEditorAlert(
            hazeState = hazeState,
            title = stringResource(R.string.listen_together_custom_server),
            description = stringResource(R.string.listen_together_custom_server_footer),
            urlValue = input,
            onUrlChange = {
                input = it
                status = null
            },
            urlPlaceholder = "https://party.example.com",
            status = status?.first,
            statusIsGood = status?.second == true,
            testing = busy,
            canSubmit = input.isNotBlank(),
            onTest = testServer,
            onSave = save,
            onRemove = onRemoveAction,
            removeLabel = stringResource(R.string.listen_together_remove_server),
            onDismiss = onDismiss,
        )
    }
}

private const val SERVER_PROBE_TIMEOUT_MS = 8_000L
