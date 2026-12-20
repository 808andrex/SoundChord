package com.music.bitchord.ui.melodic.stage

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.audio.stage.StageLiveState
import com.music.bitchord.playback.audio.stage.StageSettings
import com.music.bitchord.playback.audio.stage.StageSource
import com.music.bitchord.ui.components.IosSwitch
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3D Simulation ("Stage") preview card for `MelodicAudioFxScreen`.
 */
@Composable
internal fun MelodicStageCard(
    settings: StageSettings,
    enabled: Boolean,
    t: Float,
    onOpenRoom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val stageShape = RoundedCornerShape(18.dp)
    val on by animateFloatAsState(if (settings.enabled && enabled) 1f else 0f, tween(400), label = "stageCardOn")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(cardShape)
            .background(Color(0xFF1A1A1A))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(stageShape)
                .background(Color(0xFF0E0E10))
                .border(1.dp, Color(0xFF2E2E32), stageShape)
                .clickable(enabled = enabled, onClick = onOpenRoom),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val yaw = DefaultCameraYaw + sin(t * 0.35f) * 22f * (0.4f + 0.6f * on)
                val view = StageView(size, settings.box, yaw, DefaultCameraPitch + 6f)
                val avgLevel = StageLiveState.levels.average().toFloat().coerceIn(0f, 1f)
                val level = min(1f, sqrt(avgLevel) * 1.4f) * on
                val soloing = settings.objects.any { it.solo && !it.muted }
                val box = settings.box
                val marks = settings.objects.map { o ->
                    StageMark(
                        key = o.id,
                        source = o.source,
                        x = o.x,
                        y = o.y,
                        z = o.z,
                        label = null,
                        level = level,
                        quiet = o.muted || (soloing && !o.solo),
                        spread = if (o.source == StageSource.Ambience) o.width * min(3f, box.width * 0.35f) / (box.width / 2) else 0f,
                    )
                }
                drawStage(view, marks, settings.listener, selected = null, on = on, compact = true)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { AppSettings.updateStage { it.copy(enabled = !it.enabled) } }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.stage_card_title),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IosSwitch(
                checked = settings.enabled,
                onCheckedChange = { checked -> AppSettings.updateStage { it.copy(enabled = checked) } },
                enabled = enabled,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled, onClick = onOpenRoom)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.stage_open),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
