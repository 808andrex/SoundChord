package com.music.bitchord.ui.melodic

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

@Immutable
internal data class MelodicSettingsPalette(
    val isLight: Boolean,
    val background: Color,
    val cardBg: Color,
    val rowBg: Color,
    val iconCircleBg: Color,
    val searchBg: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val pillSelectedBg: Color,
    val pillUnselectedBg: Color,
    val pillSelectedBorder: Color,
    val segmentTrack: Color,
    val segmentThumb: Color,
    val segmentThumbText: Color,
)

@Composable
internal fun rememberMelodicSettingsPalette(): MelodicSettingsPalette {
    val visualConfig = LocalSoundChordVisualConfig.current
    val isLight = !visualConfig.isMelodicDark &&
        MaterialTheme.colorScheme.background.luminance() >= 0.5f

    return if (isLight) {
        MelodicSettingsPalette(
            isLight = true,
            background = Color(0xFFF2F2F7),
            cardBg = Color(0xFFFFFFFF),
            rowBg = Color(0xFFF2F2F7),
            iconCircleBg = Color(0xFFE5E5EA),
            searchBg = Color(0xFFE5E5EA),
            border = Color.Black.copy(alpha = 0.08f),
            textPrimary = Color(0xFF111113),
            textSecondary = Color(0xFF111113).copy(alpha = 0.62f),
            textMuted = Color(0xFF111113).copy(alpha = 0.45f),
            pillSelectedBg = Color.Black.copy(alpha = 0.08f),
            pillUnselectedBg = Color.Black.copy(alpha = 0.03f),
            pillSelectedBorder = Color(0xFF111113),
            segmentTrack = Color(0xFFE5E5EA),
            segmentThumb = Color(0xFFFFFFFF),
            segmentThumbText = Color(0xFF111113),
        )
    } else {
        MelodicSettingsPalette(
            isLight = false,
            background = Color(0xFF0D0D0D),
            cardBg = Color(0xFF1A1A1A),
            rowBg = Color(0xFF232327),
            iconCircleBg = Color(0xFF28282B),
            searchBg = Color(0xFF1C1C1E),
            border = Color.White.copy(alpha = 0.08f),
            textPrimary = Color.White,
            textSecondary = Color.White.copy(alpha = 0.55f),
            textMuted = Color.White.copy(alpha = 0.45f),
            pillSelectedBg = Color.White.copy(alpha = 0.16f),
            pillUnselectedBg = Color.White.copy(alpha = 0.05f),
            pillSelectedBorder = Color.White.copy(alpha = 0.9f),
            segmentTrack = Color(0xFF1A1A1A),
            segmentThumb = Color.White,
            segmentThumbText = Color.Black,
        )
    }
}
