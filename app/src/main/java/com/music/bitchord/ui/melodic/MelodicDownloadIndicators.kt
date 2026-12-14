package com.music.bitchord.ui.melodic

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.download.DownloadState

@Composable
internal fun MelodicDownloadActionButton(
    downloading: Boolean,
    downloaded: Boolean,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulse = if (downloading) {
        val transition = rememberInfiniteTransition(label = "melodic_download_arrow")
        val alpha by transition.animateFloat(
            initialValue = 0.68f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(720), repeatMode = RepeatMode.Reverse),
            label = "melodic_download_arrow_pulse",
        )
        alpha
    } else 1f
    Box(
        modifier = modifier
            .size(40.dp)
            .then(if (downloading) Modifier.clip(CircleShape).background(Color(0xFF202024)) else Modifier)
            .clickable(enabled = !downloading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (downloading) {
            if (progress == null || progress <= 0.001f) {
                CircularProgressIndicator(Modifier.size(30.dp), color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
            } else {
                CircularProgressIndicator(progress = { progress.coerceIn(0.03f, 1f) }, modifier = Modifier.size(30.dp), color = MaterialTheme.colorScheme.primary, trackColor = Color.White.copy(alpha = 0.14f), strokeWidth = 2.dp)
            }
            Icon(
                Icons.Rounded.ArrowDownward,
                contentDescription = stringResource(R.string.downloading),
                tint = Color.White.copy(alpha = pulse),
                modifier = Modifier.size(18.dp).graphicsLayer { translationY = (1f - pulse) * 2.5f.dp.toPx() },
            )
        } else {
            Icon(
                painterResource(R.drawable.ic_melodic_download),
                contentDescription = stringResource(if (downloaded) R.string.downloaded else R.string.download),
                tint = if (downloaded) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
internal fun MelodicTrackDownloadBadge(
    videoId: String,
    active: Map<String, DownloadState>,
    saved: Map<String, String>,
    modifier: Modifier = Modifier,
) {
    val status = melodicDownloadStatus(videoId, active, saved)
    MelodicTrackStatusBadge(status, modifier)
}

internal fun melodicDownloadStatus(
    videoId: String,
    active: Map<String, DownloadState>,
    saved: Map<String, String>,
): MelodicDownloadStatus = when {
    videoId in saved -> MelodicDownloadStatus.DOWNLOADED
    active[videoId] is DownloadState.Running -> MelodicDownloadStatus.DOWNLOADING
    active[videoId] is DownloadState.Queued -> MelodicDownloadStatus.QUEUED
    else -> MelodicDownloadStatus.NONE
}
