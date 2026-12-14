package com.music.bitchord.ui.melodic

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared visual scale for Melodic Dark screens. */
object MelodicScale {
    val detailTitleSize = 24.sp
    val detailTitleLineHeight = 28.sp
    val sectionTitleSize = 20.sp
    val songTitleSize = 16.sp
    val songTitleLineHeight = 20.sp
    val songSubtitleSize = 14.sp
    val songSubtitleLineHeight = 18.sp
    val cardTitleSize = 14.sp
    val cardSubtitleSize = 12.sp

    val trackArtworkSize = 48.dp
    val trackArtworkShape = RoundedCornerShape(8.dp)
    val trackRowHeight = 60.dp
    val trackRowVerticalPadding = 6.dp
    val numberedTrackRowVerticalPadding = 6.dp
    val numberedTrackRowMinHeight = 56.dp
    val trackNumberColumnWidth = 28.dp

    val secondaryPillHeight = 36.dp
    val detailSavedPillHeight = 40.dp
    val actionTouchTarget = 40.dp
    val actionIconSize = 24.dp
    val detailPlayButtonSize = 52.dp
    val detailArtworkSize = 240.dp
    val detailArtworkShape = RoundedCornerShape(12.dp)
    val songSubtitleColor = Color.White.copy(alpha = 0.65f)
}
