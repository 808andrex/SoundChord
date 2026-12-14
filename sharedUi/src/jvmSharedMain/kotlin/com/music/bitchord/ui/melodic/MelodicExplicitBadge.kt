package com.music.bitchord.ui.melodic

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.music.bitchord.ui.components.ExplicitBadge

/** Shared explicit-content marker for Melodic Dark song rows, reusing the Liquid Glass cut-out tile design. */
@Composable
fun MelodicExplicitBadge(modifier: Modifier = Modifier) {
    ExplicitBadge(
        color = Color.White,
        modifier = modifier,
    )
}
