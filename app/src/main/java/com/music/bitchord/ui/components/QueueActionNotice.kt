package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.player.playerBarSurface
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.FLOATING_CARD_CORNER
import com.music.bitchord.ui.theme.FLOATING_SECTION_CORNER
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import dev.chrisbanes.haze.HazeState

/** A unique queue result, so repeating the same action restarts its lifetime. */
data class QueueActionNotice(
    val id: Int,
    val message: String,
)

/** Brief queue confirmation shown immediately above the mini player. */
@Composable
fun QueueActionNoticeHost(
    notice: QueueActionNotice?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    hazeState: HazeState? = null,
) {
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val visualConfig = LocalSoundChordVisualConfig.current
    val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS

    AnimatedContent(
        targetState = notice,
        transitionSpec = {
            if (reduceAnimation) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn() + slideInVertically { height -> height / 2 }) togetherWith
                    (fadeOut() + slideOutVertically { height -> height / 2 })
            }
        },
        contentKey = { it?.id },
        label = "queueActionNotice",
        modifier = modifier.fillMaxWidth(),
    ) { current ->
        if (current != null) {
            val toastShape = RoundedCornerShape(
                when {
                    isLiquidGlass -> FLOATING_CARD_CORNER
                    hazeState != null -> FLOATING_SECTION_CORNER
                    else -> 8.dp
                },
            )
            val usePlayerFrost = hazeState != null
            val textColor = when {
                usePlayerFrost -> Color.White.copy(alpha = 0.90f)
                isLiquidGlass -> glassContentColor()
                else -> Color.White
            }
            val surfaceModifier = when {
                usePlayerFrost -> Modifier.playerBarSurface(toastShape, hazeState)
                isLiquidGlass && visualConfig.blurEnabled -> Modifier.zenithGlassBarSurface(toastShape)
                isLiquidGlass -> Modifier.liquidGlassControlSurface(
                    shape = toastShape,
                    preset = OpticalLensPreset.FLOATING_BAR,
                    castShadow = true,
                )
                else -> Modifier
                    .clip(toastShape)
                    .background(Color(0xFF282828), toastShape)
                    .border(0.5.dp, visualConfig.solidBarBorder, toastShape)
            }
            Surface(
                color = Color.Transparent,
                contentColor = textColor,
                shape = toastShape,
                shadowElevation = if (isLiquidGlass || usePlayerFrost) 0.dp else 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
                    .then(surfaceModifier)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = current.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                        modifier = Modifier.weight(1f).padding(vertical = 15.dp),
                    )
                    if (actionLabel != null && onAction != null) {
                        TextButton(onClick = onAction) {
                            Text(
                                text = actionLabel,
                                color = if (usePlayerFrost) Color.White else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
