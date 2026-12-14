package com.music.bitchord.ui.melodic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.downloaded

enum class MelodicDownloadStatus { NONE, QUEUED, DOWNLOADING, DOWNLOADED }

@Composable
fun MelodicTrackStatusBadge(status: MelodicDownloadStatus, modifier: Modifier = Modifier) {
    if (status == MelodicDownloadStatus.NONE) return
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier.size(12.dp), contentAlignment = Alignment.Center) {
        when (status) {
            MelodicDownloadStatus.NONE -> Unit
            MelodicDownloadStatus.QUEUED -> Box(Modifier.size(11.dp).border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape))
            MelodicDownloadStatus.DOWNLOADING -> CircularProgressIndicator(Modifier.size(12.dp), color = accent, trackColor = Color.White.copy(alpha = 0.12f), strokeWidth = 1.5.dp)
            MelodicDownloadStatus.DOWNLOADED -> Box(Modifier.size(12.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(Res.string.downloaded), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(8.dp))
            }
        }
    }
}
