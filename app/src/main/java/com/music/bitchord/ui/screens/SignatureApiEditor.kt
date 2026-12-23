package com.music.bitchord.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.canvas.ArtistSignatureRepository
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.melodic.MelodicSheetPillButton
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * The artist-signature API's address editor, presented as a [ModalBottomSheet]
 * consistent across both Liquid Glass and Melodic Dark themes.
 *
 * Saves only once `GET /v1/health` answers 2xx; removing forgets the provider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureApiEditor(
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val stored by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val palette = rememberMelodicSettingsPalette()
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // A draft of the stored address, seeded once: re-seeding it from the store
    // would overwrite typing the first time anything else touched it.
    var input by remember { mutableStateOf(stored) }
    var status by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var busy by remember { mutableStateOf(false) }

    val connected = stringResource(R.string.connected)
    val failed = stringResource(R.string.artist_signatures_test_failed)

    val test: (onGood: () -> Unit) -> Unit = { onGood ->
        val normalized = AppSettings.normalizeSignatureApiUrl(input)
        if (!ArtistSignatureRepository.isValidBaseUrl(normalized)) {
            status = failed to false
        } else {
            busy = true
            status = null
            scope.launch {
                val ok = ArtistSignatureRepository.checkHealth(normalized)
                busy = false
                status = (if (ok) connected else failed) to ok
                if (ok) onGood()
            }
        }
    }

    val remove: () -> Unit = {
        AppSettings.setSignatureApiUrl("")
        ArtistSignatureRepository.clear()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardBg,
        contentColor = palette.textPrimary,
        shape = sheetShape,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.artist_signatures_url),
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.artist_signatures_subtitle),
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    status = null
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.artist_signatures_url_hint),
                        color = palette.textSecondary,
                    )
                },
                singleLine = true,
                enabled = !busy,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    disabledTextColor = palette.textSecondary,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = palette.border,
                    disabledBorderColor = palette.border,
                    cursorColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            status?.let { (message, good) ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    color = if (good) Color(0xFF30D158) else Color(0xFFFF453A),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MelodicSheetPillButton(
                    label = stringResource(R.string.cancel),
                    palette = palette,
                    enabled = !busy,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                MelodicSheetPillButton(
                    label = stringResource(if (busy) R.string.testing else R.string.test),
                    palette = palette,
                    enabled = !busy && input.isNotBlank(),
                    onClick = { test {} },
                    modifier = Modifier.weight(1f),
                )
                MelodicSheetPillButton(
                    label = stringResource(R.string.save),
                    palette = palette,
                    primary = true,
                    enabled = !busy && input.isNotBlank(),
                    onClick = {
                        test {
                            AppSettings.setSignatureApiUrl(AppSettings.normalizeSignatureApiUrl(input))
                            ArtistSignatureRepository.clear()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (stored.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                MelodicSheetPillButton(
                    label = stringResource(R.string.remove),
                    palette = palette,
                    destructive = true,
                    enabled = !busy,
                    onClick = remove,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
