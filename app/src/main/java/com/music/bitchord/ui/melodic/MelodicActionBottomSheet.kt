package com.music.bitchord.ui.melodic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

private val SheetBackground = Color(0xFF121214)
private val ActionCardBackground = Color(0xFF1C1C1F)

/** Modal action sheet used only by the Melodic Dark visual style. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicActionBottomSheet(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    liked: Boolean,
    onToggleLike: () -> Unit,
    featuredActions: List<MelodicFeaturedAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = SheetBackground,
        dragHandle = {
            Box(
                Modifier.padding(top = 12.dp, bottom = 12.dp).size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f)),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = null,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                )
                Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                    Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, color = Color(0xFF9E9EA4), fontSize = 13.5.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                androidx.compose.material3.IconButton(onClick = onToggleLike) {
                    Text(if (liked) "♥" else "♡", color = if (liked) Color.Red else Color.White, fontSize = 28.sp)
                }
            }
            if (featuredActions.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    featuredActions.take(2).forEach { action ->
                        Column(
                            Modifier.weight(1f).height(94.dp).clip(RoundedCornerShape(18.dp))
                                .background(ActionCardBackground)
                                .clickable(onClick = action.onClick),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(action.icon, null, tint = Color.White, modifier = Modifier.padding(start = 24.dp, top = 22.dp).size(24.dp))
                            Text(action.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 16.dp, bottom = 16.dp))
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

data class MelodicFeaturedAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

