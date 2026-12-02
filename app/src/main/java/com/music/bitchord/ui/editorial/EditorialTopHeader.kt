package com.music.bitchord.ui.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.soundchord.features.R as FeaturesR

internal val EDITORIAL_HORIZONTAL_GUTTER = 20.dp

/**
 * Shared minimalist Editorial top header used across the 5 standalone Editorial canvases.
 *
 * Renders on pure `#FFFFFF` (light) / `#000000` (AMOLED dark) with crisp typography, optional
 * screen-specific actions (such as integrated Shazam music recognition), direct Settings access,
 * and a circular Profile avatar button. Zero blur or legacy BitChord chrome.
 */
@Composable
internal fun EditorialScreenHeader(
    title: String,
    account: Account?,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    showBottomDivider: Boolean = true,
    leadingActions: @Composable RowScope.() -> Unit = {},
) {
    val visualConfig = LocalSoundChordVisualConfig.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(visualConfig.editorialBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = EDITORIAL_HORIZONTAL_GUTTER,
                    end = EDITORIAL_HORIZONTAL_GUTTER,
                    top = 14.dp,
                    bottom = 14.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                ),
                color = visualConfig.editorialOnBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                leadingActions()
                EditorialHeaderIconButton(
                    icon = Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.editorial_open_settings),
                    onClick = onOpenSettings,
                )
                EditorialProfileButton(
                    account = account,
                    onClick = onOpenProfile,
                )
            }
        }

        if (showBottomDivider) {
            HorizontalDivider(
                color = visualConfig.editorialDivider,
                thickness = 0.5.dp,
            )
        }
    }
}

/**
 * Clean hairline circular icon button for Editorial top headers (e.g. Shazam recognition, History, Settings).
 */
@Composable
internal fun EditorialHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val tint = if (accent) MaterialTheme.colorScheme.primary else visualConfig.editorialOnBackground

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(visualConfig.editorialBackground)
            .border(0.5.dp, visualConfig.editorialDivider, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
    }
}

/**
 * Harmoniously integrated minimalist Music Recognition (Shazam) trigger for Editorial headers,
 * replacing the legacy floating overlay FAB.
 */
@Composable
internal fun EditorialRecognitionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditorialHeaderIconButton(
        icon = Icons.Rounded.GraphicEq,
        contentDescription = stringResource(FeaturesR.string.recognition_open),
        onClick = onClick,
        modifier = modifier,
        accent = true,
    )
}

/**
 * Minimalist circular account/profile avatar trigger for Editorial top headers.
 */
@Composable
internal fun EditorialProfileButton(
    account: Account?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val photoUrl = account?.thumbnailUrl?.takeIf { it.isNotBlank() }
    val initial = account?.name?.trim()?.firstOrNull()?.uppercaseChar()?.toString()

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(visualConfig.editorialBackground)
            .border(0.5.dp, visualConfig.editorialDivider, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            photoUrl != null -> {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = stringResource(R.string.editorial_open_profile),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            initial != null -> {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = visualConfig.editorialOnBackground,
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = stringResource(R.string.editorial_open_profile),
                    tint = visualConfig.editorialOnBackground,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/**
 * Clean minimal canvas placeholder indicator for the initial blank Editorial screens,
 * keeping `#FFFFFF` / `#000000` AMOLED purity while signaling live state readiness.
 */
@Composable
internal fun EditorialCleanCanvasPlaceholder(
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = EDITORIAL_HORIZONTAL_GUTTER, vertical = 48.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = stringResource(R.string.editorial_canvas_eyebrow),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            ),
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(
                lineHeight = 20.sp,
            ),
            color = visualConfig.editorialSecondaryText,
        )
    }
}
