package com.music.bitchord.ui.melodic

import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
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
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.data.settings.AccentColor
import com.music.bitchord.data.settings.AppFont
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BlurQuality
import com.music.bitchord.data.settings.PlayerTheme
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
    signedIn: Boolean,
    onBack: () -> Unit,
    onOpenGestures: () -> Unit,
    onOpenHomeContent: () -> Unit,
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

        Spacer(Modifier.height(14.dp))

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MelodicPlayerTopBarCard()
        }

        Spacer(Modifier.height(14.dp))

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MelodicShuffleRepeatCard()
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
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(14.dp))
                MelodicPlayerThemeCard()
                Spacer(Modifier.height(14.dp))
                MelodicHideVolumeBarCard()
                Spacer(Modifier.height(14.dp))
                MelodicLiquidPlayerTogglesCard(signedIn = signedIn)
                Spacer(Modifier.height(14.dp))
                MelodicAppleMusicLibraryCard()
            }
        }

        Spacer(Modifier.height(14.dp))

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MelodicSharedPlayerTogglesCard()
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
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(18.dp))
                MelodicBlurSection()
            }
        }

        Spacer(Modifier.height(14.dp))

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MelodicGesturesEntryCard(onClick = onOpenGestures)
        }

        Spacer(Modifier.height(10.dp))

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MelodicHomeContentEntryCard(onClick = onOpenHomeContent)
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
        subtitleOf = { flow ->
            stringResource(
                if (flow) R.string.melodic_player_style_flow_canvas_note
                else R.string.melodic_player_style_classic_canvas_note,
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
    subtitleOf: @Composable (T) -> String? = { null },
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
                subtitle = subtitleOf(option),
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
    subtitle: String? = null,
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
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 20.dp, end = 136.dp),
        ) {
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
            )
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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
private fun MelodicHomeContentEntryCard(onClick: () -> Unit) {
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
                imageVector = SfIcons.LibraryMusic,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_content_settings_title),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.home_content_settings_subtitle),
                fontSize = 12.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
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

@Composable
private fun MelodicPlayerTopBarCard() {
    val hideStatusBarInPlayer by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val showTopBar = !hideStatusBarInPlayer
    val haptic = LocalHapticFeedback.current
    val palette = rememberMelodicSettingsPalette()
    val cardShape = RoundedCornerShape(24.dp)

    val topBarProgress by animateFloatAsState(
        targetValue = if (showTopBar) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "playerTopBarMockup",
    )

    fun toggle(show: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        AppSettings.setHideStatusBarInPlayer(!show)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .clickable { toggle(!showTopBar) }
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp),
        ) {
            Text(
                text = stringResource(R.string.melodic_personalization_player_top_bar),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.melodic_personalization_player_top_bar_desc),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.textSecondary,
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
        ) {
            IosSwitch(
                checked = showTopBar,
                onCheckedChange = ::toggle,
            )
            Spacer(Modifier.height(14.dp))

            val mockupShape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .width(86.dp)
                    .height(114.dp)
                    .clip(mockupShape)
                    .background(Color(0xFF0E0E10))
                    .border(0.75.dp, Color.White.copy(alpha = 0.1f), mockupShape)
                    .padding(8.dp),
            ) {
                if (topBarProgress > 0.01f) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((10f * topBarProgress).dp)
                            .alpha(topBarProgress),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.48f)),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(3.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.48f)),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height((6f * topBarProgress).dp))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF34343B),
                                    Color(0xFF202026),
                                ),
                            ),
                        ),
                )

                Spacer(Modifier.height(7.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.72f)),
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.34f)),
                )
            }
        }
    }
}

@Composable
private fun MelodicPlayerThemeCard() {
    val playerTheme by AppSettings.playerTheme.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val palette = rememberMelodicSettingsPalette()
    val cardShape = RoundedCornerShape(24.dp)
    val options = listOf(
        stringResource(R.string.player_theme_default),
        stringResource(R.string.player_theme_legacy),
        stringResource(R.string.player_theme_simple),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_theme),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.melodic_personalization_player_theme_desc),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = palette.textSecondary,
                )
            }

            // Interactive player background mockup
            val mockupShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .width(86.dp)
                    .height(114.dp)
                    .clip(mockupShape)
                    .background(
                        when (playerTheme) {
                            PlayerTheme.DEFAULT -> Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF2B303B),
                                    Color(0xFF1D2028),
                                    Color(0xFF13151A),
                                ),
                            )
                            PlayerTheme.LEGACY -> Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF14131B),
                                    Color(0xFF0E0E13),
                                ),
                            )
                            PlayerTheme.SIMPLE -> Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF121214),
                                    Color(0xFF121214),
                                ),
                            )
                        },
                    )
                    .border(0.75.dp, Color.White.copy(alpha = 0.1f), mockupShape),
            ) {
                if (playerTheme == PlayerTheme.LEGACY) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFB33E62).copy(alpha = 0.72f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(24f, 34f),
                                    radius = 155f,
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF4A62E0).copy(alpha = 0.68f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(185f, 225f),
                                    radius = 165f,
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF7B4EC2).copy(alpha = 0.44f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(160f, 80f),
                                    radius = 120f,
                                ),
                            ),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.22f),
                                        Color.White.copy(alpha = 0.08f),
                                    ),
                                ),
                            ),
                    )
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.78f)),
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.48f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.38f)),
                    )
                    Spacer(Modifier.height(7.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.45f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.85f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.45f)),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        MelodicMiniSegmented(
            options = options,
            selectedIndex = PlayerTheme.entries.indexOf(playerTheme).coerceAtLeast(0),
            onSelect = { index ->
                val next = PlayerTheme.entries[index]
                if (next != playerTheme) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    AppSettings.setPlayerTheme(next)
                }
            },
        )
    }
}

@Composable
private fun MelodicHideVolumeBarCard() {
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val palette = rememberMelodicSettingsPalette()
    val cardShape = RoundedCornerShape(24.dp)

    val volumeBarProgress by animateFloatAsState(
        targetValue = if (!hideVolumeBar) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "hideVolumeBarMockup",
    )

    fun toggle(hide: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        AppSettings.setHideVolumeBar(hide)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .clickable { toggle(!hideVolumeBar) }
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp),
        ) {
            Text(
                text = stringResource(R.string.hide_volume_bar),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.hide_volume_bar_subtitle),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.textSecondary,
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
        ) {
            IosSwitch(
                checked = hideVolumeBar,
                onCheckedChange = ::toggle,
            )
            Spacer(Modifier.height(14.dp))

            val mockupShape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .width(86.dp)
                    .height(114.dp)
                    .clip(mockupShape)
                    .background(Color(0xFF0E0E10))
                    .border(0.75.dp, Color.White.copy(alpha = 0.1f), mockupShape)
                    .padding(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF34343B),
                                    Color(0xFF202026),
                                ),
                            ),
                        ),
                )

                Spacer(Modifier.height(6.dp))

                // Progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.78f)),
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Transport controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.45f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.85f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.45f)),
                    )
                }

                if (volumeBarProgress > 0.01f) {
                    Spacer(Modifier.height((6f * volumeBarProgress).dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((6f * volumeBarProgress).dp)
                            .alpha(volumeBarProgress),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(3.5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.5f)),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.68f)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.8f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicShuffleRepeatCard() {
    val showButtons by AppSettings.showPlayerShuffleRepeatButtons.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val palette = rememberMelodicSettingsPalette()
    val accent = MaterialTheme.colorScheme.primary
    val cardShape = RoundedCornerShape(24.dp)

    val sideProgress by animateFloatAsState(
        targetValue = if (showButtons) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "shuffleRepeatMockup",
    )

    fun toggle(show: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        AppSettings.setShowPlayerShuffleRepeatButtons(show)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .clickable { toggle(!showButtons) }
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp),
        ) {
            Text(
                text = stringResource(R.string.show_player_shuffle_repeat_buttons),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.show_player_shuffle_repeat_buttons_subtitle),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.textSecondary,
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
        ) {
            IosSwitch(
                checked = showButtons,
                onCheckedChange = ::toggle,
            )
            Spacer(Modifier.height(14.dp))

            val mockupShape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .width(86.dp)
                    .height(114.dp)
                    .clip(mockupShape)
                    .background(Color(0xFF0E0E10))
                    .border(0.75.dp, Color.White.copy(alpha = 0.1f), mockupShape)
                    .padding(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF34343B),
                                    Color(0xFF202026),
                                ),
                            ),
                        ),
                )

                Spacer(Modifier.height(6.dp))

                // Progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.78f)),
                    )
                }

                Spacer(Modifier.height(7.dp))

                // Transport controls row reacting to showButtons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (sideProgress > 0.01f) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = accent.copy(alpha = 0.9f),
                            modifier = Modifier
                                .size((10f * sideProgress).dp)
                                .alpha(sideProgress),
                        )
                        Spacer(Modifier.width((5f * sideProgress).dp))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.48f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.88f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.48f)),
                        )
                    }
                    if (sideProgress > 0.01f) {
                        Spacer(Modifier.width((5f * sideProgress).dp))
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = accent.copy(alpha = 0.9f),
                            modifier = Modifier
                                .size((10f * sideProgress).dp)
                                .alpha(sideProgress),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicLiquidPlayerTogglesCard(signedIn: Boolean) {
    val listenTogetherButton by AppSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val bestPart by AppSettings.showBestPart.collectAsStateWithLifecycle()
    val palette = rememberMelodicSettingsPalette()
    val cardShape = RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape),
    ) {
        MelodicPlayerSwitchRow(
            title = stringResource(R.string.show_listen_together_button),
            subtitle = stringResource(
                if (signedIn) R.string.show_listen_together_button_subtitle
                else R.string.show_listen_together_button_sign_in_subtitle,
            ),
            checked = signedIn && listenTogetherButton,
            enabled = signedIn,
            onCheckedChange = AppSettings::setShowListenTogetherButton,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            thickness = 0.5.dp,
            color = palette.border,
        )
        MelodicPlayerSwitchRow(
            title = stringResource(R.string.show_best_part),
            subtitle = stringResource(R.string.show_best_part_subtitle),
            checked = bestPart,
            onCheckedChange = { checked ->
                AppSettings.markFeatureSeen(AppSettings.FEATURE_BEST_PART)
                AppSettings.setShowBestPart(checked)
            },
        )
    }
}

@Composable
private fun MelodicAppleMusicLibraryCard() {
    val appleMusicLibraryLayout by AppSettings.appleMusicLibraryLayout.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val palette = rememberMelodicSettingsPalette()
    val accent = MaterialTheme.colorScheme.primary
    val cardShape = RoundedCornerShape(24.dp)

    fun toggle(enabled: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        AppSettings.markFeatureSeen(AppSettings.FEATURE_APPLE_MUSIC_LIBRARY_LAYOUT)
        AppSettings.setAppleMusicLibraryLayout(enabled)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape)
            .clickable { toggle(!appleMusicLibraryLayout) }
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_apple_music_library_layout),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_apple_music_library_layout_subtitle),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.textSecondary,
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
        ) {
            IosSwitch(
                checked = appleMusicLibraryLayout,
                onCheckedChange = ::toggle,
            )
            Spacer(Modifier.height(14.dp))

            val mockupShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .width(86.dp)
                    .height(114.dp)
                    .clip(mockupShape)
                    .background(Color(0xFF0E0E10))
                    .border(0.75.dp, Color.White.copy(alpha = 0.1f), mockupShape)
                    .padding(8.dp),
            ) {
                Crossfade(
                    targetState = appleMusicLibraryLayout,
                    animationSpec = tween(durationMillis = 220),
                    label = "appleMusicLibraryMockup",
                ) { isAppleMusic ->
                    if (isAppleMusic) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Compact header: title bar + 2 circles + avatar circle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.85f)),
                                )
                                Spacer(Modifier.weight(1f))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    repeat(2) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.2f)),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.55f)),
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            // 5 thin horizontal category rows
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val widths = listOf(0.55f, 0.48f, 0.6f, 0.52f, 0.64f)
                                widths.forEach { w ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(3.5.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.9f)),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .weight(1f),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(w)
                                                    .height(2.5.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.68f)),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(2.5.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.3f)),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            // Recently Added header + 2 artwork squares
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.72f)),
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    Color(0xFFE0486D).copy(alpha = 0.8f),
                                                    Color(0xFF7B3B6E).copy(alpha = 0.7f),
                                                ),
                                            ),
                                        ),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    Color(0xFF3E68C7).copy(alpha = 0.8f),
                                                    Color(0xFF233258).copy(alpha = 0.85f),
                                                ),
                                            ),
                                        ),
                                )
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Standard layout: large horizontal banner at top
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                Color(0xFF2B3B59),
                                                Color(0xFF33203A),
                                            ),
                                        ),
                                    )
                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.85f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(28.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.45f)),
                                )
                            }

                            Spacer(Modifier.height(6.dp))

                            // 3 short rows
                            Column(verticalArrangement = Arrangement.spacedBy(4.5.dp)) {
                                listOf(0.55f, 0.72f, 0.6f).forEach { w ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(3.5.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.88f)),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Box(modifier = Modifier.weight(1f)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(w)
                                                    .height(2.5.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.68f)),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(2.5.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.3f)),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            // Section title + 2 large square cards (New playlist / Import)
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.72f)),
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF1F1F25)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.85f)),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF1F1F25)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.75f)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicSharedPlayerTogglesCard() {
    val showQueueHistory by AppSettings.showQueueHistory.collectAsStateWithLifecycle()
    val hideSongStatus by AppSettings.hideSongStatus.collectAsStateWithLifecycle()
    val showTotalDuration by AppSettings.showTotalDuration.collectAsStateWithLifecycle()
    val nerdStats by AppSettings.showNerdStats.collectAsStateWithLifecycle()
    val lyricsCardStyle by AppSettings.melodicLyricsCardStyle.collectAsStateWithLifecycle()
    val palette = rememberMelodicSettingsPalette()
    val cardShape = RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, cardShape),
    ) {
        MelodicPlayerSwitchRow(
            title = stringResource(R.string.show_queue_history),
            subtitle = stringResource(R.string.show_queue_history_subtitle),
            checked = showQueueHistory,
            onCheckedChange = AppSettings::setShowQueueHistory,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            thickness = 0.5.dp,
            color = palette.border,
        )
        MelodicPlayerSwitchRow(
            title = stringResource(R.string.hide_song_status),
            subtitle = stringResource(R.string.hide_song_status_subtitle),
            checked = hideSongStatus,
            onCheckedChange = AppSettings::setHideSongStatus,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            thickness = 0.5.dp,
            color = palette.border,
        )
        MelodicPlayerSwitchRow(
            title = stringResource(R.string.show_total_duration),
            subtitle = stringResource(R.string.show_total_duration_subtitle),
            checked = showTotalDuration,
            onCheckedChange = { checked ->
                AppSettings.markFeatureSeen(AppSettings.FEATURE_SHOW_TOTAL_DURATION)
                AppSettings.setShowTotalDuration(checked)
            },
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            thickness = 0.5.dp,
            color = palette.border,
        )
        MelodicPlayerSwitchRow(
            title = stringResource(R.string.show_nerd_stats),
            subtitle = stringResource(R.string.show_nerd_stats_subtitle),
            checked = nerdStats,
            onCheckedChange = AppSettings::setShowNerdStats,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            thickness = 0.5.dp,
            color = palette.border,
        )
        MelodicPlayerSwitchRow(
            title = stringResource(R.string.melodic_lyrics_card_style_stack),
            subtitle = stringResource(R.string.melodic_lyrics_card_style_stack_subtitle),
            checked = lyricsCardStyle == com.music.bitchord.data.settings.MelodicLyricsCardStyle.STACK,
            onCheckedChange = { enabled ->
                AppSettings.setMelodicLyricsCardStyle(
                    if (enabled) com.music.bitchord.data.settings.MelodicLyricsCardStyle.STACK
                    else com.music.bitchord.data.settings.MelodicLyricsCardStyle.MINIMAL,
                )
            },
        )
    }
}

@Composable
private fun MelodicPlayerSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp)
                .alpha(if (enabled) 1f else 0.5f),
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = palette.textSecondary,
            )
        }
        IosSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = { next ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(next)
            },
        )
    }
}
