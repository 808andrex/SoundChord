package com.music.bitchord.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.BuildConfig
import com.music.bitchord.R
import com.music.bitchord.data.DevIssue
import com.music.bitchord.data.DevSpaceRepository
import com.music.bitchord.data.DevSpaceStats
import com.music.bitchord.ui.melodic.MelodicSettingsPalette
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import java.time.Instant
import java.time.temporal.ChronoUnit

private const val ISSUE_ROWS_SHOWN = 6
private val BugTextDark = Color(0xFFFF8A80)
private val BugFillDark = Color(0xFF4A2424)
private val BugTextLight = Color(0xFFB71C1C)
private val BugFillLight = Color(0xFFFFEBEE)

private enum class DevIssueFilter(@StringRes val labelRes: Int) {
    All(R.string.dev_filter_all),
    Bug(R.string.dev_filter_bug),
    Feature(R.string.dev_filter_feature),
    Other(R.string.dev_filter_other),
    ;

    fun matches(issue: DevIssue): Boolean = when (this) {
        All -> true
        Bug -> issue.isBug
        Feature -> issue.isFeature
        Other -> !issue.isBug && !issue.isFeature
    }
}

@Composable
fun DevSpaceScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val stats by DevSpaceRepository.current.collectAsState()
    val loading by DevSpaceRepository.loading.collectAsState()
    val error by DevSpaceRepository.error.collectAsState()
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        DevSpaceRepository.refresh(BuildConfig.BUILD_TIME_MILLIS, force = reload > 0)
    }
    val settled = stats != null || !loading

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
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
            text = stringResource(R.string.dev_playground_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            DevRepoFiguresCard(
                palette = palette,
                title = stringResource(R.string.dev_since_this_build),
                subtitle = stringResource(R.string.dev_since_build_subtitle),
                figures = listOf(
                    stats?.newIssues to stringResource(R.string.dev_new_reported_issues),
                    stats?.newResolved to stringResource(R.string.dev_new_resolved_issue),
                    stats?.commits to stringResource(R.string.dev_commits),
                    stats?.releases to stringResource(R.string.dev_releases),
                ),
                settled = settled,
            )

            DevRepoFiguresCard(
                palette = palette,
                title = stringResource(R.string.dev_in_total),
                figures = listOf(
                    stats?.reportedTotal to stringResource(R.string.dev_reported_issues),
                    stats?.closedTotal to stringResource(R.string.dev_resolved_issue),
                ),
                settled = settled,
            )

            DevRepoIssuesSection(
                palette = palette,
                stats = stats,
                loading = loading,
                errorCode = error,
                onRetry = { reload++ },
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DevPanel(
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, shape)
            .padding(20.dp)
            .animateContentSize(tween(260, easing = FastOutSlowInEasing)),
        content = content,
    )
}

@Composable
private fun DevRepoFiguresCard(
    palette: MelodicSettingsPalette,
    title: String,
    figures: List<Pair<Int?, String>>,
    settled: Boolean,
    subtitle: String? = null,
) {
    val density = LocalDensity.current
    DevPanel(palette = palette) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = palette.textPrimary,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textSecondary,
            )
        }
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val dividerWidth = 1.dp
            val cellWidth = (maxWidth - dividerWidth * (figures.size - 1)) / figures.size
            val digits = figures.maxOf { (it.first ?: 0).toString().length }.coerceAtLeast(1)
            val figureDp = ((cellWidth.value - 14f) / (digits * 0.62f)).coerceIn(22f, 44f)
            val figureSp = with(density) { figureDp.dp.toSp() }

            Row(verticalAlignment = Alignment.Top) {
                figures.forEachIndexed { index, (value, label) ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .padding(top = (figureDp * 0.2f).dp)
                                .width(dividerWidth)
                                .height((figureDp * 0.7f).dp)
                                .background(palette.border),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .width(cellWidth)
                            .padding(start = if (index == 0) 0.dp else 12.dp, end = 4.dp),
                    ) {
                        Text(
                            text = value?.toString() ?: if (settled) "–" else "0",
                            style = TextStyle(
                                fontSize = figureSp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-1.5).sp,
                                color = palette.textPrimary,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textSecondary,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DevRepoIssuesSection(
    palette: MelodicSettingsPalette,
    stats: DevSpaceStats?,
    loading: Boolean,
    errorCode: String?,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(DevIssueFilter.All) }
    var showAllOpen by remember { mutableStateOf(false) }
    var showAllResolved by remember { mutableStateOf(false) }

    val open = stats?.issues.orEmpty().filter { it.open }
    val resolved = stats?.issues.orEmpty().filter { !it.open }
    val errorText = when (errorCode) {
        "rate_limit" -> stringResource(R.string.dev_rate_limit_error)
        "network" -> stringResource(R.string.dev_couldnt_reach_github)
        else -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DevPanel(palette = palette) {
            Text(
                text = stringResource(R.string.dev_repo_issues),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(10.dp))
            DevFilterChips(
                palette = palette,
                selected = filter,
                countOf = { f -> open.count { f.matches(it) } },
                onSelect = {
                    filter = it
                    showAllOpen = false
                    showAllResolved = false
                },
            )
            Spacer(Modifier.height(12.dp))
            val shown = open.filter { filter.matches(it) }
            when {
                stats == null && loading -> {
                    repeat(3) { DevSkeletonRow(palette) }
                }
                stats == null -> {
                    DevRetryNote(
                        palette = palette,
                        text = errorText ?: stringResource(R.string.dev_couldnt_reach_github),
                        onRetry = onRetry,
                    )
                }
                shown.isEmpty() -> {
                    Text(
                        text = if (open.isEmpty()) {
                            stringResource(R.string.dev_no_open_issues)
                        } else {
                            stringResource(
                                R.string.dev_no_filtered_issues_open,
                                stringResource(filter.labelRes).lowercase(),
                            )
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                else -> {
                    DevIssueList(
                        palette = palette,
                        issues = shown,
                        showAll = showAllOpen,
                        context = context,
                        onShowAll = { showAllOpen = true },
                    )
                }
            }
            if (stats != null && errorText != null) {
                Spacer(Modifier.height(10.dp))
                DevRetryNote(
                    palette = palette,
                    text = stringResource(R.string.dev_showing_last_numbers, errorText),
                    onRetry = onRetry,
                )
            }
        }

        val shownResolved = resolved.filter { filter.matches(it) }
        if (stats != null && shownResolved.isNotEmpty()) {
            DevPanel(palette = palette) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.dev_resolved_header),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${shownResolved.size}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textMuted,
                    )
                }
                Spacer(Modifier.height(12.dp))
                DevIssueList(
                    palette = palette,
                    issues = shownResolved,
                    showAll = showAllResolved,
                    context = context,
                    onShowAll = { showAllResolved = true },
                )
            }
        }
    }
}

@Composable
private fun DevFilterChips(
    palette: MelodicSettingsPalette,
    selected: DevIssueFilter,
    countOf: (DevIssueFilter) -> Int,
    onSelect: (DevIssueFilter) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        DevIssueFilter.entries.forEach { f ->
            val on = f == selected
            val n = countOf(f)
            val label = stringResource(f.labelRes)
            val bg = if (on) palette.textPrimary else palette.rowBg
            val fg = if (on) palette.cardBg else palette.textPrimary
            Text(
                text = if (n > 0) "$label $n" else label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(f) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun DevIssueList(
    palette: MelodicSettingsPalette,
    issues: List<DevIssue>,
    showAll: Boolean,
    context: Context,
    onShowAll: () -> Unit,
) {
    val visible = if (showAll) issues else issues.take(ISSUE_ROWS_SHOWN)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        visible.forEach { issue ->
            DevIssueRow(palette = palette, issue = issue) {
                openDevUrl(context, issue.url)
            }
        }
        if (!showAll && issues.size > ISSUE_ROWS_SHOWN) {
            Text(
                text = stringResource(R.string.dev_show_all_issues, issues.size),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .background(palette.rowBg)
                    .clickable(onClick = onShowAll)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun DevIssueRow(
    palette: MelodicSettingsPalette,
    issue: DevIssue,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = issue.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "#${issue.number} · ${formatAgo(context, issue.createdAt)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textMuted,
                maxLines = 1,
            )
        }
        val tag = if (issue.isBug) "bug" else issue.labels.firstOrNull()
        if (tag != null) {
            Spacer(Modifier.width(10.dp))
            val bugFill = if (palette.isLight) BugFillLight else BugFillDark
            val bugText = if (palette.isLight) BugTextLight else BugTextDark
            Text(
                text = tag,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (issue.isBug) bugText else palette.textSecondary,
                maxLines = 1,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (issue.isBug) bugFill else palette.iconCircleBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun DevSkeletonRow(palette: MelodicSettingsPalette) {
    val pulse by rememberInfiniteTransition(label = "dev_skeleton").animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dev_pulse",
    )
    Box(
        modifier = Modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer { alpha = pulse }
            .clip(RoundedCornerShape(18.dp))
            .background(palette.rowBg),
    )
}

@Composable
private fun DevRetryNote(
    palette: MelodicSettingsPalette,
    text: String,
    onRetry: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textMuted,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.dev_try_again),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.cardBg,
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.textPrimary)
                .clickable(onClick = onRetry)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

private fun formatAgo(context: Context, at: Instant): String {
    val days = ChronoUnit.DAYS.between(at, Instant.now())
    return when {
        days <= 0L -> context.getString(R.string.dev_time_today)
        days == 1L -> context.getString(R.string.dev_time_yesterday)
        days < 30L -> context.getString(R.string.dev_time_days_ago, days)
        days < 365L -> context.getString(R.string.dev_time_months_ago, days / 30)
        else -> context.getString(R.string.dev_time_years_ago, days / 365)
    }
}

private fun openDevUrl(context: Context, url: String) {
    val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return
    val scheme = parsed.scheme?.lowercase()
    if ((scheme == "https" || scheme == "http") && !parsed.host.isNullOrBlank()) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, parsed)) }
    }
}
