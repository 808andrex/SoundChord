package com.music.bitchord.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LyricsFont
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import com.music.bitchord.ui.theme.SFProDisplay

/**
 * Inline lyrics font selector modeled after the `Font` (`Aa`) card in Personalization,
 * showing a live `Aa` preview and selectable pill chips.
 */
@Composable
fun LyricsFontCard(
    modifier: Modifier = Modifier,
) {
    val selectedFont by AppSettings.lyricsFont.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()
    val fontFamily = when (selectedFont) {
        LyricsFont.DEFAULT -> SFProDisplay
        LyricsFont.CLASSIC -> FontFamily.SansSerif
        LyricsFont.SERIF -> FontFamily.Serif
        LyricsFont.MONOSPACE -> FontFamily.Monospace
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Text(
            text = stringResource(R.string.lyrics_font),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary.copy(alpha = 0.9f),
            maxLines = 1,
            softWrap = false,
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.width(82.dp),
            ) {
                Text(
                    text = "Aa",
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 48.sp,
                        lineHeight = 52.sp,
                        letterSpacing = (-0.04).em,
                        color = palette.textPrimary,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(selectedFont.labelRes()),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(selectedFont.detailRes()),
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(LyricsFont.entries, key = { it.name }) { option ->
                        val active = option == selectedFont
                        val pillBg by animateColorAsState(
                            targetValue = if (active) palette.pillSelectedBg else palette.pillUnselectedBg,
                            animationSpec = tween(180),
                            label = "lyricsFontPillBg",
                        )
                        val pillBorder by animateColorAsState(
                            targetValue = if (active) palette.pillSelectedBorder else palette.border,
                            animationSpec = tween(180),
                            label = "lyricsFontPillBorder",
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillBg)
                                .border(if (active) 1.dp else 0.75.dp, pillBorder, CircleShape)
                                .clickable {
                                    if (option != selectedFont) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        AppSettings.setLyricsFont(option)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = stringResource(option.labelRes()),
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = palette.textPrimary.copy(alpha = if (active) 1f else 0.68f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LyricsFont.labelRes(): Int = when (this) {
    LyricsFont.DEFAULT -> R.string.lyrics_font_default
    LyricsFont.CLASSIC -> R.string.lyrics_font_classic
    LyricsFont.SERIF -> R.string.lyrics_font_serif
    LyricsFont.MONOSPACE -> R.string.lyrics_font_monospace
}

private fun LyricsFont.detailRes(): Int = when (this) {
    LyricsFont.DEFAULT -> R.string.lyrics_font_default_detail
    LyricsFont.CLASSIC -> R.string.lyrics_font_classic_detail
    LyricsFont.SERIF -> R.string.lyrics_font_serif_detail
    LyricsFont.MONOSPACE -> R.string.lyrics_font_monospace_detail
}
