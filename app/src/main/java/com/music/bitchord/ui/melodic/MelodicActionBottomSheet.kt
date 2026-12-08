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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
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

/** Exact 24dp line icons used exclusively in Melodic Dark's 3-dots song action sheet. */
internal object MelodicMenuIcons {
    private val stroke = SolidColor(Color.White)

    private fun lineIcon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = null,
                    stroke = stroke,
                    strokeLineWidth = 1.5f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Download: ImageVector by lazy {
        lineIcon(
            "melodic_menu_download",
            "M2.99969 17.0002C2.99969 17.9302 2.99969 18.3952 3.10192 18.7767C3.37932 19.8119 4.18796 20.6206 5.22324 20.898C5.60474 21.0002 6.06972 21.0002 6.99969 21.0002L16.9997 21.0002C17.9297 21.0002 18.3947 21.0002 18.7762 20.898C19.8114 20.6206 20.6201 19.8119 20.8975 18.7767C20.9997 18.3952 20.9997 17.9302 20.9997 17.0002",
            "M16.4998 11.5002C16.4998 11.5002 13.1856 16.0002 11.9997 16.0002C10.8139 16.0002 7.49976 11.5002 7.49976 11.5002M11.9997 15.0002V3.00016",
        )
    }

    val Share: ImageVector by lazy {
        lineIcon(
            "melodic_menu_share",
            "M8 7C8 7 10.1958 4.28386 11.4044 3.23889C11.5987 3.0709 11.8169 2.99152 12.0337 3.00072C12.2282 3.00897 12.4215 3.08844 12.5958 3.23912C13.8041 4.28428 16 7 16 7M12.0337 4L12.0337 15",
            "M8 11C6.59987 11 5.8998 11 5.36502 11.2725C4.89462 11.5122 4.51217 11.8946 4.27248 12.365C4 12.8998 4 13.5999 4 15V16C4 18.357 4 19.5355 4.73223 20.2678C5.46447 21 6.64298 21 9 21H15C17.357 21 18.5355 21 19.2678 20.2678C20 19.5355 20 18.357 20 16V15C20 13.5999 20 12.8998 19.7275 12.365C19.4878 11.8946 19.1054 11.5122 18.635 11.2725C18.1002 11 17.4001 11 16 11",
        )
    }

    val Trash: ImageVector by lazy {
        lineIcon(
            "melodic_menu_trash",
            "M18.8516 16.3743L19.5 6H4.5L5.14839 16.3743C5.315 19.0401 5.39831 20.373 6.26426 21.1865C7.13021 22 8.46571 22 11.1367 22H12.8633C15.5343 22 16.8698 22 17.7357 21.1865C18.6017 20.373 18.685 19.0401 18.8516 16.3743Z",
            "M16 6H21M16 6L15.3778 4.34082C15.0007 3.33524 14.8122 2.83245 14.4402 2.50292C14.3213 2.39765 14.1904 2.3069 14.0501 2.2326C13.6109 2 13.074 2 12 2C10.926 2 10.3891 2 9.9499 2.2326C9.8096 2.3069 9.67865 2.39765 9.55982 2.50292C9.18783 2.83245 8.99928 3.33524 8.62219 4.34082L8 6M16 6H8M3 6H8",
        )
    }

    val Info: ImageVector by lazy {
        lineIcon(
            "melodic_menu_info",
            "M2 12A10 10 0 1 0 22 12A10 10 0 1 0 2 12",
            "M12 16V12",
            "M12.125 8.25H12M12.25 8.25C12.25 8.11193 12.1381 8 12 8C11.8619 8 11.75 8.11193 11.75 8.25C11.75 8.38807 11.8619 8.5 12 8.5C12.1381 8.5 12.25 8.38807 12.25 8.25Z",
        )
    }

    val Artist: ImageVector by lazy {
        ImageVector.Builder("melodic_menu_artist", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M19.7836 10.5355C17.831 12.4882 14.6651 12.4882 12.7125 10.5355C10.7599 8.58291 10.7599 5.41709 12.7125 3.46447C14.6651 1.51184 17.831 1.51184 19.7836 3.46447C21.7362 5.41709 21.7362 8.58291 19.7836 10.5355Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Miter,
            )
            addPath(
                pathData = addPathNodes("M11.2538 8L4.83517 15.3889C4.75179 15.4848 4.7101 15.5328 4.67652 15.5761C4.08338 16.3395 4.12122 17.4179 4.76642 18.1379C4.80295 18.1786 4.8479 18.2236 4.9378 18.3135C5.02765 18.4033 5.0726 18.4483 5.11335 18.4848C5.83313 19.1298 6.91119 19.1679 7.67463 18.5751C7.71785 18.5416 7.76584 18.4999 7.86182 18.4166L15.2538 12"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M4.80431 18.5L4.71852 18.5858C3.26547 20.0388 2.53894 20.7654 2.79464 21.3827C3.05034 22 4.07781 22 6.13274 22H13.3043"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val AddToPlaylist: ImageVector by lazy {
        lineIcon(
            "melodic_menu_add_to_playlist",
            "M3 5H17",
            "M3 12H11",
            "M15 12.0009H21M17.995 15.0059L17.995 9.00586",
            "M3 19H17",
        )
    }

    val PlayNext: ImageVector by lazy {
        lineIcon(
            "melodic_menu_play_next",
            "M3 6H9",
            "M16 9C16 9 13 6.79053 13 5.99998C13 5.20942 16 3 16 3M14 6L15 6C17.8284 5.99999 19.2426 5.99998 20.1213 6.87866C21 7.75734 21 9.17156 21 12V21",
            "M3 13H16",
            "M3 20H16",
        )
    }

    val AddToQueue: ImageVector by lazy {
        lineIcon(
            "melodic_menu_add_to_queue",
            "M2 3L20 3",
            "M2 10L15 10",
            "M2 17L9 17",
            "M18.25 19C18.25 20.6569 16.8509 22 15.125 22C13.3991 22 12 20.6569 12 19C12 17.3431 13.3991 16 15.125 16C16.8509 16 18.25 17.3431 18.25 19ZM18.25 19V10C18.6667 10.6 19 13.12 22 13.6",
        )
    }
}

