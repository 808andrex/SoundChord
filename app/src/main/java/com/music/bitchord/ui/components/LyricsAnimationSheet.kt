package com.music.bitchord.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LyricsAnimationStyle
import com.music.bitchord.ui.melodic.MelodicSheetPillButton
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette

/**
 * Lyrics animation style picker presented as a [ModalBottomSheet]
 * consistent across Liquid Glass and Melodic Dark.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsAnimationSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected by AppSettings.lyricsAnimationStyle.collectAsStateWithLifecycle()
    val palette = rememberMelodicSettingsPalette()
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardBg,
        contentColor = palette.textPrimary,
        shape = sheetShape,
        tonalElevation = 0.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.lyrics_animation_style),
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.lyrics_animation_footer),
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            Spacer(Modifier.height(14.dp))

            LyricsAnimationStyle.entries.forEachIndexed { idx, style ->
                if (idx > 0) {
                    HorizontalDivider(color = palette.border, thickness = 1.dp)
                }
                val isSelected = style == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {
                                AppSettings.setLyricsAnimationStyle(style)
                                onDismiss()
                            },
                        )
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(style.labelRes()),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(style.detailRes()),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.enabled),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            MelodicSheetPillButton(
                label = stringResource(R.string.done),
                palette = palette,
                primary = true,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun LyricsAnimationStyle.labelRes(): Int = when (this) {
    LyricsAnimationStyle.FLUID -> R.string.lyrics_animation_fluid
    LyricsAnimationStyle.GENTLE -> R.string.lyrics_animation_gentle
    LyricsAnimationStyle.BASIC -> R.string.lyrics_animation_basic
    LyricsAnimationStyle.SIMPLE -> R.string.lyrics_animation_simple
}

private fun LyricsAnimationStyle.detailRes(): Int = when (this) {
    LyricsAnimationStyle.FLUID -> R.string.lyrics_animation_fluid_detail
    LyricsAnimationStyle.GENTLE -> R.string.lyrics_animation_gentle_detail
    LyricsAnimationStyle.BASIC -> R.string.lyrics_animation_basic_detail
    LyricsAnimationStyle.SIMPLE -> R.string.lyrics_animation_simple_detail
}
