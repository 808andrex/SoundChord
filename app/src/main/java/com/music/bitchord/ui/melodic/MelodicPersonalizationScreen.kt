package com.music.bitchord.ui.melodic

import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.AppIcon
import com.music.bitchord.R
import com.music.bitchord.data.settings.AccentColor
import com.music.bitchord.data.settings.AppFont
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BlurQuality
import com.music.bitchord.data.settings.ThemeMode
import kotlin.math.roundToInt
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LiquidGlassClarity
import com.music.bitchord.ui.theme.SFProDisplay
import com.music.bitchord.ui.theme.SFProDisplayLegacy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private val PersonalizationBg = Color(0xFF0D0D0D)
private val PersonalizationCardBg = Color(0xFF1A1A1A)
private val PersonalizationBorder = Color.White.copy(alpha = 0.08f)
private val IconTileSize = 66.dp
private val IconTileShape = RoundedCornerShape(IconTileSize * 0.27f)
private val IconTileRing = Color.White.copy(alpha = 0.12f)
private val IconTileRingPicked = Color.White.copy(alpha = 0.9f)

/**
 * Personalization settings screen for [AppVisualTheme.MELODIC_DARK].
 *
 * Uses solid #0D0D0D / #1A1A1A surfaces (0% GPU shaders) and currently hosts
 * the collapsible launcher icon selector modeled after Mochy-Music.
 */
@Composable
fun MelodicPersonalizationScreen(
    onBack: () -> Unit,
    onOpenGestures: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val visualTheme by AppSettings.visualTheme.collectAsStateWithLifecycle()
    val palette = rememberMelodicSettingsPalette()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(1.dp, palette.border, CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.back),
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.melodic_settings_personalization),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                ),
                color = palette.textPrimary,
            )

            Spacer(Modifier.height(22.dp))

            MelodicIconsCard()

            Spacer(Modifier.height(14.dp))

            MelodicFontCard()

            Spacer(Modifier.height(14.dp))

            MelodicAccentColorCard()

            Spacer(Modifier.height(14.dp))

            MelodicVisualStyleCard()

            AnimatedVisibility(
                visible = visualTheme == AppVisualTheme.LIQUID_GLASS,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = IntSize.VisibilityThreshold,
                    ),
                    expandFrom = Alignment.Top,
                ) + fadeIn(tween(200)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = IntSize.VisibilityThreshold,
                    ),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(tween(150)),
            ) {
                Column {
                    Spacer(Modifier.height(14.dp))
                    MelodicThemeModeCard()
                }
            }

            Spacer(Modifier.height(14.dp))

            MelodicReduceMotionCard()
        }

        AnimatedVisibility(
            visible = visualTheme == AppVisualTheme.LIQUID_GLASS,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(150)),
        ) {
            Column {
                Spacer(Modifier.height(18.dp))
                MelodicPlaylistStylesPager()
            }
        }

        Spacer(Modifier.height(18.dp))

        MelodicPlayerStylesPager()

        AnimatedVisibility(
            visible = visualTheme == AppVisualTheme.LIQUID_GLASS,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(150)),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(18.dp))
                MelodicBlurSection()
            }
        }

        Spacer(Modifier.height(14.dp))

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MelodicGesturesEntryCard(onClick = onOpenGestures)
        }
    }
}

@Composable
private fun MelodicIconsCard() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf(AppIcon.current(context)) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()

    fun pick(icon: AppIcon) {
        if (icon == picked) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        picked = icon
        when (icon) {
            AppIcon.Monochrome -> AppSettings.markFeatureSeen(AppSettings.FEATURE_ICON_MONOCHROME)
            AppIcon.ClassicRed -> AppSettings.markFeatureSeen(AppSettings.FEATURE_ICON_RED)
            AppIcon.SpotifyGreen -> AppSettings.markFeatureSeen(AppSettings.FEATURE_ICON_GREEN)
            AppIcon.Default -> Unit
        }
        scope.launch(Dispatchers.IO) {
            AppIcon.apply(context.applicationContext, icon)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(top = 18.dp, bottom = 20.dp),
    ) {
        MelodicPickedIconHeader(
            icon = picked,
            expanded = expanded,
            onToggle = { expanded = !expanded },
        )

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            Column {
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                ) {
                    AppIcon.entries.forEach { option ->
                        MelodicIconTile(
                            icon = option,
                            picked = option == picked,
                            onClick = { pick(option) },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.melodic_personalization_icons_caption),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.textMuted,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun MelodicPickedIconHeader(
    icon: AppIcon,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(260),
        label = "melodicIconsChevron",
    )
    val interaction = remember { MutableInteractionSource() }
    val palette = rememberMelodicSettingsPalette()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onToggle,
            )
            .padding(horizontal = 18.dp),
    ) {
        Text(
            text = stringResource(R.string.melodic_personalization_icons),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary.copy(alpha = 0.9f),
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MelodicIconPreview(icon = icon, picked = true)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(icon.labelRes),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.pillSelectedBg),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(
                        if (expanded) R.string.melodic_personalization_icons_show_less
                        else R.string.melodic_personalization_icons_show_all,
                    ),
                    tint = palette.textPrimary.copy(alpha = 0.8f),
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        }
    }
}

@Composable
private fun MelodicIconTile(
    icon: AppIcon,
    picked: Boolean,
    onClick: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 72.dp)
            .clickable(onClick = onClick),
    ) {
        MelodicIconPreview(icon = icon, picked = picked)
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(icon.labelRes),
            fontSize = 12.sp,
            fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
            color = palette.textPrimary.copy(alpha = if (picked) 0.95f else 0.6f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MelodicIconPreview(
    icon: AppIcon,
    picked: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val ringColor by animateColorAsState(
        targetValue = if (picked) palette.pillSelectedBorder else palette.border,
        animationSpec = tween(220),
        label = "melodicIconRing",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(IconTileSize)
            .clip(IconTileShape)
            .border(if (picked) 2.dp else 1.dp, ringColor, IconTileShape),
    ) {
        AndroidView(
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageResource(icon.iconRes)
                }
            },
            update = { view ->
                view.setImageResource(icon.iconRes)
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun MelodicFontCard() {
    val selectedFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()
    val fontFamily = if (selectedFont == AppFont.LEGACY) SFProDisplayLegacy else SFProDisplay
    val fontTitle = stringResource(
        if (selectedFont == AppFont.LEGACY) R.string.font_legacy else R.string.font_default,
    )
    val fontSubtitle = stringResource(
        if (selectedFont == AppFont.LEGACY) R.string.font_legacy_subtitle else R.string.font_default_subtitle,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Text(
            text = stringResource(R.string.font),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary.copy(alpha = 0.9f),
            maxLines = 1,
            softWrap = false,
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.width(82.dp),
            ) {
                Text(
                    text = "Aa",
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 48.sp,
                        lineHeight = 52.sp,
                        letterSpacing = (-0.04).em,
                        color = palette.textPrimary,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fontTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = fontSubtitle,
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppFont.entries.forEach { option ->
                        val active = option == selectedFont
                        val pillBg by animateColorAsState(
                            targetValue = if (active) palette.pillSelectedBg else palette.pillUnselectedBg,
                            animationSpec = tween(180),
                            label = "fontPillBg",
                        )
                        val pillBorder by animateColorAsState(
                            targetValue = if (active) palette.pillSelectedBorder else palette.border,
                            animationSpec = tween(180),
                            label = "fontPillBorder",
                        )
                        val label = stringResource(
                            if (option == AppFont.LEGACY) R.string.font_legacy else R.string.font_default,
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillBg)
                                .border(if (active) 1.dp else 0.75.dp, pillBorder, CircleShape)
                                .clickable {
                                    if (option != selectedFont) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        AppSettings.setAppFont(option)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = palette.textPrimary.copy(alpha = if (active) 1f else 0.68f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicAccentColorCard() {
    val accentColor by AppSettings.accentColor.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(260),
        label = "melodicAccentChevron",
    )
    val interaction = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()
    val activeTint = Color(if (palette.isLight) accentColor.lightColor else accentColor.darkColor)
    val activeOnTint = Color(if (palette.isLight) accentColor.onLightColor else accentColor.onDarkColor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(top = 18.dp, bottom = 18.dp),
    ) {
        // Collapsed header row (Mochy-style)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = { expanded = !expanded },
                )
                .padding(horizontal = 18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, palette.pillSelectedBorder, CircleShape)
                    .padding(3.dp)
                    .background(activeTint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = activeOnTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.accent_color),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = accentColor.melodicLabel(),
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.pillSelectedBg),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = palette.textPrimary.copy(alpha = 0.8f),
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(150)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 18.dp),
            ) {
                AccentColor.entries.chunked(6).forEachIndexed { rowIndex, line ->
                    if (rowIndex > 0) Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        line.forEach { accent ->
                            val tint = Color(if (palette.isLight) accent.lightColor else accent.darkColor)
                            val onTint = Color(if (palette.isLight) accent.onLightColor else accent.onDarkColor)
                            val selected = accent == accentColor
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) tint.copy(alpha = 0.28f) else Color.Transparent)
                                    .clickable {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            AppSettings.setAccentColor(accent)
                                        }
                                    }
                                    .padding(4.dp)
                                    .background(tint, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = accent.melodicLabel(),
                                        tint = onTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        repeat(6 - line.size) {
                            Spacer(Modifier.size(42.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicVisualStyleCard() {
    val visualTheme by AppSettings.visualTheme.collectAsStateWithLifecycle()
    val liquidGlassClarity by AppSettings.liquidGlassClarity.collectAsStateWithLifecycle()
    val liquidGlassSupported = isGlassSupported()
    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_group_visual_style),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary.copy(alpha = 0.9f),
            maxLines = 1,
            softWrap = false,
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MelodicVisualThemeThumbnailCard(
                title = stringResource(R.string.visual_theme_liquid_glass),
                isLiquidGlass = true,
                selected = visualTheme == AppVisualTheme.LIQUID_GLASS,
                enabled = liquidGlassSupported,
                onClick = {
                    if (liquidGlassSupported && visualTheme != AppVisualTheme.LIQUID_GLASS) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        AppSettings.setVisualTheme(AppVisualTheme.LIQUID_GLASS)
                    }
                },
                modifier = Modifier.weight(1f),
            )
            MelodicVisualThemeThumbnailCard(
                title = stringResource(R.string.visual_theme_melodic_dark),
                isLiquidGlass = false,
                selected = visualTheme == AppVisualTheme.MELODIC_DARK,
                enabled = true,
                onClick = {
                    if (visualTheme != AppVisualTheme.MELODIC_DARK) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        AppSettings.markFeatureSeen(AppSettings.FEATURE_MELODIC_DARK)
                        AppSettings.setVisualTheme(AppVisualTheme.MELODIC_DARK)
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }

        // Liquid Glass clarity — animated and strictly hidden when visualTheme == AppVisualTheme.MELODIC_DARK
        AnimatedVisibility(
            visible = visualTheme == AppVisualTheme.LIQUID_GLASS && liquidGlassSupported,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(150)),
        ) {
            Column {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.melodic_personalization_liquid_clarity),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.height(8.dp))
                MelodicLiquidClarityRow(
                    selected = liquidGlassClarity,
                    onSelect = AppSettings::setLiquidGlassClarity,
                )
            }
        }
    }
}

@Composable
private fun MelodicVisualThemeThumbnailCard(
    title: String,
    isLiquidGlass: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(18.dp)
    val palette = rememberMelodicSettingsPalette()
    val border by animateColorAsState(
        targetValue = if (selected) palette.pillSelectedBorder else palette.border,
        animationSpec = tween(180),
        label = "visualThemeCardBorder",
    )
    val containerBg by animateColorAsState(
        targetValue = if (selected) palette.pillSelectedBg else palette.pillUnselectedBg,
        animationSpec = tween(180),
        label = "visualThemeCardBg",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(cardShape)
            .background(containerBg)
            .border(if (selected) 1.5.dp else 0.75.dp, border, cardShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(10.dp),
    ) {
        // Miniature UI window mockup
        val previewShape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(previewShape)
                .then(
                    if (isLiquidGlass) {
                        Modifier
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF3E4148),
                                        Color(0xFF23252B),
                                    ),
                                ),
                            )
                            .border(
                                width = 0.75.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.34f),
                                        Color.White.copy(alpha = 0.08f),
                                    ),
                                ),
                                shape = previewShape,
                            )
                    } else {
                        Modifier
                            .background(Color(0xFF0D0D0D))
                            .border(0.75.dp, Color.White.copy(alpha = 0.08f), previewShape)
                    },
                )
                .padding(8.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top bar: pill on left + 3 dots on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isLiquidGlass) Color.White.copy(alpha = 0.35f)
                                else Color(0xFF2C2C32),
                            ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(3.5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isLiquidGlass) Color.White.copy(alpha = 0.38f)
                                        else Color.White.copy(alpha = 0.45f),
                                    ),
                            )
                        }
                    }
                }

                // Center rounded rectangle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (isLiquidGlass) {
                                Modifier
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .border(
                                        0.5.dp,
                                        Color.White.copy(alpha = 0.25f),
                                        RoundedCornerShape(8.dp),
                                    )
                            } else {
                                Modifier.background(Color(0xFF161616))
                            },
                        ),
                )

                // Bottom 2 text bars
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.74f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isLiquidGlass) Color.White.copy(alpha = 0.36f)
                                else Color.White.copy(alpha = 0.85f),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.48f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (isLiquidGlass) Color.White.copy(alpha = 0.22f)
                                else Color(0xFF2C2C32),
                            ),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = palette.textPrimary.copy(alpha = if (selected) 1f else 0.7f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MelodicReduceMotionCard() {
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .clickable { AppSettings.setReduceAnimation(!reduceAnimation) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.visual_theme_reduce_motion),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.visual_theme_reduce_motion_subtitle),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = palette.textSecondary,
            )
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = reduceAnimation,
            onCheckedChange = AppSettings::setReduceAnimation,
        )
    }
}

@Composable
private fun MelodicLiquidClarityRow(
    selected: LiquidGlassClarity,
    onSelect: (LiquidGlassClarity) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val options = listOf(
        LiquidGlassClarity.CRYSTAL to stringResource(R.string.liquid_glass_clarity_crystal),
        LiquidGlassClarity.BALANCED to stringResource(R.string.liquid_glass_clarity_balanced),
        LiquidGlassClarity.FROSTED to stringResource(R.string.liquid_glass_clarity_frosted),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (clarity, label) ->
            val active = clarity == selected
            val bg by animateColorAsState(
                targetValue = if (active) palette.pillSelectedBg else palette.pillUnselectedBg,
                animationSpec = tween(160),
                label = "clarityChipBg",
            )
            val border by animateColorAsState(
                targetValue = if (active) palette.pillSelectedBorder else palette.border,
                animationSpec = tween(160),
                label = "clarityChipBorder",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(bg)
                    .border(if (active) 1.dp else 0.75.dp, border, CircleShape)
                    .clickable { onSelect(clarity) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = palette.textPrimary.copy(alpha = if (active) 1f else 0.68f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AccentColor.melodicLabel(): String = stringResource(
    when (this) {
        AccentColor.DEFAULT -> R.string.accent_default
        AccentColor.RED -> R.string.accent_red
        AccentColor.ORANGE -> R.string.accent_orange
        AccentColor.YELLOW -> R.string.accent_yellow
        AccentColor.GREEN -> R.string.accent_green
        AccentColor.TEAL -> R.string.accent_teal
        AccentColor.BLUE -> R.string.accent_blue
        AccentColor.INDIGO -> R.string.accent_indigo
        AccentColor.PURPLE -> R.string.accent_purple
        AccentColor.PINK -> R.string.accent_pink
        AccentColor.GRAY -> R.string.accent_gray
    },
)

@Composable
private fun MelodicPlaylistStylesPager() {
    val fullBleedDetail by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val options = remember { listOf(true, false) }

    MelodicStylePagerSection(
        category = stringResource(R.string.melodic_personalization_playlist_styles),
        options = options,
        selected = fullBleedDetail,
        labelOf = { flow ->
            stringResource(
                if (flow) R.string.melodic_personalization_style_flow
                else R.string.melodic_personalization_style_classic,
            )
        },
        onSelect = { AppSettings.setFullBleedDetailArtwork(it) },
    ) { flow ->
        MelodicPlaylistStylePreview(flow = flow)
    }
}

@Composable
private fun MelodicPlayerStylesPager() {
    val fullBleedPlayer by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val options = remember { listOf(true, false) }

    MelodicStylePagerSection(
        category = stringResource(R.string.melodic_personalization_player_styles),
        options = options,
        selected = fullBleedPlayer,
        labelOf = { flow ->
            stringResource(
                if (flow) R.string.melodic_personalization_style_flow
                else R.string.melodic_personalization_style_classic,
            )
        },
        onSelect = { AppSettings.setFullBleedArtwork(it) },
    ) { flow ->
        MelodicPlayerStylePreview(flow = flow)
    }
}

@Composable
private fun <T> MelodicStylePagerSection(
    category: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    preview: @Composable BoxScope.(T) -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = options.indexOf(selected).coerceAtLeast(0),
        pageCount = { options.size },
    )
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(selected) {
        val target = options.indexOf(selected)
        if (target >= 0 && target != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val settledOption = options.getOrNull(pagerState.settledPage) ?: return@LaunchedEffect
        if (settledOption != currentSelected) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnSelect(settledOption)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            key = { page -> options[page] as Any },
            contentPadding = PaddingValues(start = 20.dp, end = 36.dp),
            pageSpacing = 14.dp,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val option = options[page]
            MelodicStyleCarouselCard(
                category = category,
                title = labelOf(option),
                highlighted = option == currentSelected,
                onClick = {
                    if (option != currentSelected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    currentOnSelect(option)
                    if (pagerState.currentPage != page) {
                        scope.launch { pagerState.animateScrollToPage(page) }
                    }
                },
            ) {
                preview(option)
            }
        }
        val captionPalette = rememberMelodicSettingsPalette()
        Text(
            text = stringResource(R.string.melodic_personalization_swipe_caption),
            fontSize = 12.sp,
            color = captionPalette.textMuted,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
        )
    }
}

@Composable
private fun MelodicStyleCarouselCard(
    category: String,
    title: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    preview: @Composable BoxScope.() -> Unit,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()
    val border by animateColorAsState(
        targetValue = if (highlighted) palette.pillSelectedBorder else palette.border,
        animationSpec = tween(220),
        label = "melodicStyleCardBorder",
    )

    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(186.dp)
            .clip(cardShape)
            .background(palette.cardBg)
            .border(if (highlighted) 1.5.dp else 0.75.dp, border, cardShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        // Right-aligned phone mockup preview
        val phoneShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp)
                .width(108.dp)
                .height(142.dp)
                .clip(phoneShape)
                .background(Color(0xFF0E0E10))
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), phoneShape),
            content = preview,
        )

        // Category label at top-left
        Text(
            text = category,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary.copy(alpha = 0.9f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 20.dp, top = 20.dp, end = 136.dp),
        )

        // Large bold option name at bottom-left
        Text(
            text = title,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = palette.textPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 22.dp, end = 136.dp),
        )
    }
}

@Composable
private fun BoxScope.MelodicPlaylistStylePreview(flow: Boolean) {
    if (flow) {
        // Flow: full-bleed gradient artwork + 2 title bars at bottom
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF5A5E6A),
                            Color(0xFF2B2D34),
                            Color(0xFF101013),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.52f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.45f)),
            )
        }
    } else {
        // Classic: square artwork at top + 2 title bars below
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF4D515C),
                                Color(0xFF2D2F36),
                            ),
                        ),
                    ),
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f)),
            )
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.35f)),
            )
        }
    }
}

@Composable
private fun BoxScope.MelodicPlayerStylePreview(flow: Boolean) {
    if (flow) {
        // Flow: large full-bleed top artwork + controls at bottom
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(94.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF5D626E),
                            Color(0xFF2B2D34),
                            Color(0xFF0E0E10),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.55f)),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f)),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.55f)),
                )
            }
        }
    } else {
        // Classic: centered square artwork + controls below
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF4D515C),
                                Color(0xFF2D2F36),
                            ),
                        ),
                    ),
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f)),
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.55f)),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f)),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.55f)),
                )
            }
        }
    }
}

private const val MinBlurStrengthPx = 10f
private const val MaxBlurStrengthPx = 50f

@Composable
private fun MelodicBlurSection() {
    val blurEnabled by AppSettings.blurEnabled.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val blurQuality by AppSettings.blurQuality.collectAsStateWithLifecycle()
    val blurStrengthPx by AppSettings.blurStrengthPx.collectAsStateWithLifecycle()
    val elementBlur by AppSettings.elementBlur.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxWidth()) {
        MelodicBlurCard(
            blurEnabled = blurEnabled,
            onBlurEnabledChange = AppSettings::setBlurEnabled,
            progressiveBlur = progressiveBlur,
            onProgressiveBlurChange = AppSettings::setProgressiveBlur,
            blurQuality = blurQuality,
            onBlurQualityChange = AppSettings::setBlurQuality,
            blurStrengthPx = blurStrengthPx,
        )

        AnimatedVisibility(
            visible = blurEnabled,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(150)),
        ) {
            Column {
                Spacer(Modifier.height(12.dp))
                MelodicBlurStrengthCard(
                    strengthPx = blurStrengthPx,
                    onStrengthChange = AppSettings::setBlurStrengthPx,
                )
                Spacer(Modifier.height(12.dp))
                MelodicElementBlurCard(
                    checked = elementBlur,
                    onCheckedChange = AppSettings::setElementBlur,
                )
            }
        }
    }
}

@Composable
private fun MelodicBlurCard(
    blurEnabled: Boolean,
    onBlurEnabledChange: (Boolean) -> Unit,
    progressiveBlur: Boolean,
    onProgressiveBlurChange: (Boolean) -> Unit,
    blurQuality: BlurQuality,
    onBlurQualityChange: (BlurQuality) -> Unit,
    blurStrengthPx: Float,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val pillShape = RoundedCornerShape(14.dp)
    val palette = rememberMelodicSettingsPalette()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBlurEnabledChange(!blurEnabled) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.melodic_personalization_blur),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f),
            )
            IosSwitch(
                checked = blurEnabled,
                onCheckedChange = onBlurEnabledChange,
            )
        }

        AnimatedVisibility(
            visible = blurEnabled,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(150)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left column: Progressive blur + Blur quality
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(pillShape)
                            .background(palette.rowBg)
                            .clickable { onProgressiveBlurChange(!progressiveBlur) }
                            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.melodic_personalization_progressive_blur),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier.size(width = 36.dp, height = 22.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            IosSwitch(
                                checked = progressiveBlur,
                                onCheckedChange = onProgressiveBlurChange,
                                modifier = Modifier.scale(0.72f),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(pillShape)
                            .background(palette.rowBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.melodic_personalization_blur_quality),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(Modifier.height(8.dp))
                        MelodicMiniSegmented(
                            options = listOf(
                                stringResource(R.string.melodic_personalization_blur_low),
                                stringResource(R.string.melodic_personalization_blur_high),
                            ),
                            selectedIndex = if (blurQuality == BlurQuality.LOW) 0 else 1,
                            onSelect = { index ->
                                onBlurQualityChange(if (index == 0) BlurQuality.LOW else BlurQuality.HIGH)
                            },
                        )
                    }
                }

                // Right column: minimalist visual preview
                MelodicBlurPreview(
                    progressive = progressiveBlur,
                    strengthPx = blurStrengthPx,
                    modifier = Modifier
                        .width(104.dp)
                        .height(118.dp),
                )
            }
        }
    }
}

@Composable
private fun MelodicBlurPreview(
    progressive: Boolean,
    strengthPx: Float,
    modifier: Modifier = Modifier,
) {
    val previewShape = RoundedCornerShape(16.dp)
    val intensity = ((strengthPx - MinBlurStrengthPx) / (MaxBlurStrengthPx - MinBlurStrengthPx))
        .coerceIn(0f, 1f)
    val frostAlpha = 0.14f + intensity * 0.24f

    Box(
        modifier = modifier
            .clip(previewShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF4A4E59),
                        Color(0xFF292B32),
                        Color(0xFF141518),
                    ),
                ),
            )
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), previewShape),
    ) {
        // Frosted top overlay reacting to progressive + strength
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (progressive) 68.dp else 118.dp)
                .background(
                    Brush.verticalGradient(
                        colors = if (progressive) {
                            listOf(
                                Color.White.copy(alpha = frostAlpha),
                                Color.White.copy(alpha = frostAlpha * 0.35f),
                                Color.Transparent,
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = frostAlpha),
                                Color.White.copy(alpha = frostAlpha),
                            )
                        },
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.55f)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.42f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.54f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f)),
                )
            }
        }
    }
}

@Composable
private fun MelodicBlurStrengthCard(
    strengthPx: Float,
    onStrengthChange: (Float) -> Unit,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val haptic = LocalHapticFeedback.current
    var lastTick by remember { mutableIntStateOf((strengthPx / 5f).roundToInt()) }
    val palette = rememberMelodicSettingsPalette()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.melodic_personalization_blur_strength),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${strengthPx.roundToInt()}px",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSecondary,
                maxLines = 1,
                softWrap = false,
            )
        }

        Slider(
            value = strengthPx.coerceIn(MinBlurStrengthPx, MaxBlurStrengthPx),
            onValueChange = { next ->
                val tick = (next / 5f).roundToInt()
                if (tick != lastTick) {
                    lastTick = tick
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onStrengthChange(next)
            },
            valueRange = MinBlurStrengthPx..MaxBlurStrengthPx,
            colors = SliderDefaults.colors(
                thumbColor = palette.textPrimary,
                activeTrackColor = palette.textPrimary,
                inactiveTrackColor = palette.textPrimary.copy(alpha = 0.2f),
            ),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${MinBlurStrengthPx.roundToInt()}px",
                fontSize = 11.sp,
                color = palette.textMuted,
            )
            Text(
                text = "${MaxBlurStrengthPx.roundToInt()}px",
                fontSize = 11.sp,
                color = palette.textMuted,
            )
        }
    }
}

@Composable
private fun MelodicElementBlurCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.melodic_personalization_element_blur),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.melodic_personalization_element_blur_subtitle),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = palette.textSecondary,
            )
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun MelodicMiniSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val count = options.size.coerceAtLeast(1)
    val trackShape = RoundedCornerShape(10.dp)
    val thumbShape = RoundedCornerShape(8.dp)
    val palette = rememberMelodicSettingsPalette()
    val slide by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
        label = "melodicMiniSegment",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .clip(trackShape)
            .background(palette.segmentTrack)
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(1f / count)
                .height(22.dp)
                .graphicsLayer { translationX = slide * size.width }
                .clip(thumbShape)
                .background(palette.segmentThumb),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val textColor by animateColorAsState(
                    targetValue = if (index == selectedIndex) palette.segmentThumbText else palette.textPrimary,
                    animationSpec = tween(160),
                    label = "melodicMiniSegmentText",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(index) },
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun MelodicGesturesEntryCard(onClick: () -> Unit) {
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.iconCircleBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Swipe,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = stringResource(R.string.melodic_personalization_gestures),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun MelodicThemeModeCard() {
    val themeMode by AppSettings.themeMode.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberMelodicSettingsPalette()
    val options = listOf(
        stringResource(R.string.system),
        stringResource(R.string.light),
        stringResource(R.string.dark),
    )
    val selectedIndex = when (themeMode) {
        ThemeMode.SYSTEM -> 0
        ThemeMode.LIGHT -> 1
        ThemeMode.DARK -> 2
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Text(
            text = stringResource(R.string.theme),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary.copy(alpha = 0.9f),
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.height(12.dp))
        MelodicMiniSegmented(
            options = options,
            selectedIndex = selectedIndex,
            onSelect = { index ->
                val next = ThemeMode.entries[index]
                if (next != themeMode) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    AppSettings.setThemeMode(next)
                }
            },
        )
    }
}
