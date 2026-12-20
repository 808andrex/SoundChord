package com.music.bitchord.ui.melodic.mixer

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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.playback.audio.mixer.MixerNative
import com.music.bitchord.playback.audio.mixer.MixerStore
import com.music.bitchord.ui.components.IosSwitch

/**
 * Sound Mixer preview card for `MelodicAudioFxScreen`.
 */
@Composable
internal fun MelodicMixerCard(
    enabled: Boolean,
    onOpenMixer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by MixerStore.state.collectAsStateWithLifecycle()
    val meters = rememberMixerMeters(active = state.enabled && enabled)
    val effects = (state.buses + state.master).sumOf { it.slots.size }
    val cardShape = RoundedCornerShape(24.dp)
    val stageShape = RoundedCornerShape(18.dp)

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
                .clickable(enabled = enabled, onClick = onOpenMixer),
        ) {
            val buses = state.buses + state.master
            Canvas(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                meters.tick.longValue
                val count = buses.size.coerceAtLeast(1)
                val slot = size.width / count
                val bar = (slot * 0.42f).coerceAtMost(26.dp.toPx())
                val r = CornerRadius(bar / 2, bar / 2)
                for ((i, bus) in buses.withIndex()) {
                    val index = if (bus.isMaster) MixerNative.Master else bus.id
                    val level = maxOf(meters.levelL[index], meters.levelR[index])
                    val fill = ((level - MixerMeterState.Floor) / -MixerMeterState.Floor).coerceIn(0f, 1f)
                    val x = slot * i + (slot - bar) / 2
                    drawRoundRect(Color(0xFF2E2E32), Offset(x, 0f), Size(bar, size.height), r)
                    val h = size.height * maxOf(fill, 0.04f)
                    drawRoundRect(
                        color = busColor(bus).copy(alpha = if (state.enabled && enabled) 0.9f else 0.35f),
                        topLeft = Offset(x, size.height - h),
                        size = Size(bar, h),
                        cornerRadius = r,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { MixerStore.setEnabled(!state.enabled) }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.mixer_card_title),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IosSwitch(
                checked = state.enabled,
                onCheckedChange = MixerStore::setEnabled,
                enabled = enabled,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = pluralStringResource(R.plurals.mixer_effect_count, effects, effects),
                color = Color(0xFF9A9AA2),
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled, onClick = onOpenMixer)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.mixer_open),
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
