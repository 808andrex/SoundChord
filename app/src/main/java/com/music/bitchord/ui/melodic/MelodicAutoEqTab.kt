package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.audio.parametric.AutoEqCorrection
import com.music.bitchord.playback.audio.parametric.AutoEqEntry
import com.music.bitchord.playback.audio.parametric.AutoEqFitter
import com.music.bitchord.playback.audio.parametric.AutoEqMeasurement
import com.music.bitchord.playback.audio.parametric.AutoEqModel
import com.music.bitchord.playback.audio.parametric.AutoEqRepository
import com.music.bitchord.playback.audio.parametric.AutoEqTuning
import com.music.bitchord.playback.audio.parametric.HeadphoneForm
import com.music.bitchord.playback.audio.parametric.ParametricEqSettings
import com.music.bitchord.playback.audio.parametric.ResponseCurve
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.roundToInt

private val OriginalColor = Color(0xFF6B9BF2)
private val CorrectedColor = Color(0xFFF28BA8)
private val TargetColor = Color(0xFF9A9AA0)

private const val AUTOEQ_MIN_LOG = 1.30103 // log10(20)
private const val AUTOEQ_MAX_LOG = 4.30103 // log10(20000)
private val AutoEqGridFreqs = listOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10_000.0, 20_000.0)
private val AutoEqGridLabels = listOf("20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k")

@Composable
internal fun MelodicAutoEqTab(eq: ParametricEqSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var models by remember { mutableStateOf<List<AutoEqModel>>(emptyList()) }
    var indexLoading by remember { mutableStateOf(false) }
    var indexError by remember { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var measurement by remember { mutableStateOf<AutoEqMeasurement?>(null) }
    var busyPath by remember { mutableStateOf<String?>(null) }
    var fitting by remember { mutableStateOf(false) }
    var fitJob by remember { mutableStateOf<Job?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    val correction = eq.correction

    fun loadIndex(forceRefresh: Boolean = false) {
        if (indexLoading) return
        scope.launch {
            indexLoading = true
            indexError = null
            runCatching { AutoEqRepository.models(context, refresh = forceRefresh) }
                .onSuccess { models = it }
                .onFailure { indexError = it.message ?: "Error" }
            indexLoading = false
        }
    }

    LaunchedEffect(Unit) {
        if (models.isEmpty()) loadIndex()
    }

    // Load measurement if a saved correction exists on disk/cache
    LaunchedEffect(correction?.path) {
        val corr = correction ?: return@LaunchedEffect
        if (measurement?.entry?.path == corr.path) return@LaunchedEffect
        val entry = AutoEqEntry(
            name = corr.model,
            source = corr.source,
            rig = corr.rig,
            path = corr.path,
            form = corr.form,
        )
        runCatching { AutoEqRepository.measurement(context, entry) }
            .onSuccess { measurement = it }
    }

    fun selectEntry(entry: AutoEqEntry) {
        if (busyPath != null) return
        scope.launch {
            busyPath = entry.path
            actionError = null
            runCatching {
                val loaded = AutoEqRepository.measurement(context, entry)
                val tuning = correction?.tuning ?: AutoEqTuning()
                val fitted = withContext(Dispatchers.Default) {
                    AutoEqFitter.correction(loaded, tuning)
                }
                loaded to AutoEqCorrection(
                    model = entry.name,
                    source = entry.source,
                    rig = entry.rig,
                    path = entry.path,
                    form = entry.form,
                    tuning = tuning,
                    filters = fitted.bands,
                    preamp = fitted.preamp,
                )
            }.onSuccess { (loaded, newCorrection) ->
                measurement = loaded
                AppSettings.updateParametricEq {
                    it.copy(
                        enabled = true,
                        correction = newCorrection,
                        correctionEnabled = true,
                    )
                }
            }.onFailure {
                actionError = it.message ?: "Failed to load AutoEQ profile"
            }
            busyPath = null
        }
    }

    fun updateTuning(transform: (AutoEqTuning) -> AutoEqTuning) {
        val corr = correction ?: return
        val loaded = measurement?.takeIf { it.entry.path == corr.path } ?: return
        val nextTuning = transform(corr.tuning)
        fitJob?.cancel()
        // Optimistically update tuning UI immediately
        AppSettings.updateParametricEq {
            it.copy(correction = corr.copy(tuning = nextTuning))
        }
        fitJob = scope.launch {
            fitting = true
            val fitted = withContext(Dispatchers.Default) {
                AutoEqFitter.correction(loaded, nextTuning)
            }
            AppSettings.updateParametricEq { state ->
                val cur = state.correction ?: return@updateParametricEq state
                state.copy(
                    correction = cur.copy(
                        tuning = nextTuning,
                        filters = fitted.bands,
                        preamp = fitted.preamp,
                    ),
                )
            }
            fitting = false
        }
    }

    // Response Graph card
    Text(
        text = stringResource(R.string.melodic_eq_hp_correction).uppercase(Locale.ROOT),
        color = MelodicEqSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    Spacer(Modifier.height(8.dp))
    MelodicEqCard(padding = 12.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.melodic_eq_freq_response),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                color = MelodicEqSecondary,
                modifier = Modifier.weight(1f),
            )
            AutoEqLegendDot(OriginalColor, stringResource(R.string.melodic_eq_legend_original))
            Spacer(Modifier.width(8.dp))
            AutoEqLegendDot(TargetColor, stringResource(R.string.melodic_eq_legend_target))
            Spacer(Modifier.width(8.dp))
            AutoEqLegendDot(CorrectedColor, stringResource(R.string.melodic_eq_legend_corrected))
        }
        Spacer(Modifier.height(8.dp))
        AutoEqResponseGraph(
            measurement = measurement.takeIf { correction != null && it?.entry?.path == correction.path },
            correction = correction,
        )
        if (measurement == null || correction == null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (correction == null) {
                    stringResource(R.string.melodic_eq_pick_headphones)
                } else {
                    stringResource(R.string.melodic_eq_loading_model, correction.model)
                },
                fontSize = 12.sp,
                color = MelodicEqFaint,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }

    if (correction != null) {
        Spacer(Modifier.height(12.dp))
        SelectedAutoEqCard(
            correction = correction,
            enabled = eq.correctionEnabled,
            fitting = fitting,
            canTune = measurement?.entry?.path == correction.path,
            onToggleEnabled = { on ->
                AppSettings.updateParametricEq { it.copy(correctionEnabled = on) }
            },
            onTune = ::updateTuning,
            onRemove = {
                AppSettings.updateParametricEq { it.copy(correction = null) }
            },
        )
    }

    AnimatedVisibility(
        visible = actionError != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Text(
            text = actionError.orEmpty(),
            color = Color(0xFFFF8A80),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 10.dp, start = 6.dp),
        )
    }

    Spacer(Modifier.height(14.dp))

    // Database search & list
    val filteredModels = remember(models, searchQuery) {
        AutoEqRepository.search(models, searchQuery)
    }
    AutoEqDatabaseCard(
        totalCount = models.size,
        results = filteredModels,
        query = searchQuery,
        onQueryChange = { searchQuery = it },
        loading = indexLoading,
        error = indexError,
        selectedPath = correction?.path,
        loadingPath = busyPath,
        onRefresh = { loadIndex(forceRefresh = true) },
        onSelectEntry = ::selectEntry,
    )
}

@Composable
private fun AutoEqLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = MelodicEqSecondary,
        )
    }
}

@Composable
private fun AutoEqResponseGraph(
    measurement: AutoEqMeasurement?,
    correction: AutoEqCorrection?,
) {
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val style = remember { TextStyle(fontSize = 10.sp, color = MelodicEqFaint) }
    val appear by animateFloatAsState(
        targetValue = if (measurement != null) 1f else 0f,
        animationSpec = tween(500),
        label = "autoeqAppear",
    )

    val curves = remember(measurement, correction) {
        if (measurement == null || correction == null) return@remember null
        val f = measurement.frequencies
        val response = ResponseCurve(f).response(correction.filters)
        val target = AutoEqFitter.tunedTarget(measurement, correction.tuning)
        val corrected = DoubleArray(f.size) { measurement.raw[it] + response[it] }
        fun mid(a: DoubleArray) = f.indices.filter { f[it] in 300.0..3000.0 }.map { a[it] }.average()
        val offRaw = mid(target) - mid(measurement.raw)
        val offCorrected = mid(target) - mid(corrected)
        val raw = DoubleArray(f.size) { measurement.raw[it] + offRaw }
        val cor = DoubleArray(f.size) { corrected[it] + offCorrected }
        val all = raw + target + cor
        val lo = minOf(-15.0, floor((all.minOrNull() ?: -15.0) / 5.0) * 5.0 - 5.0)
        val hi = maxOf(15.0, ceil((all.maxOrNull() ?: 15.0) / 5.0) * 5.0 + 5.0)
        Triple(Triple(raw, target, cor), lo, hi)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MelodicEqStageBg)
            .border(1.dp, MelodicEqStageLine, RoundedCornerShape(18.dp)),
    ) {
        val left = 30.dp.toPx()
        val top = 12.dp.toPx()
        val right = size.width - 10.dp.toPx()
        val bottom = size.height - 24.dp.toPx()

        val lo = curves?.second ?: -15.0
        val hi = curves?.third ?: 15.0
        val range = (hi - lo) / 2.0
        val centre = (hi + lo) / 2.0

        fun xOf(f: Double): Float =
            left + ((log10(f) - AUTOEQ_MIN_LOG) / (AUTOEQ_MAX_LOG - AUTOEQ_MIN_LOG)).toFloat() * (right - left)

        fun yOf(db: Double): Float =
            top + ((range - db) / (2.0 * range)).toFloat() * (bottom - top)

        // Vertical frequency grid
        AutoEqGridFreqs.forEachIndexed { idx, freq ->
            val x = xOf(freq)
            drawLine(
                color = MelodicEqStageLine.copy(alpha = 0.65f),
                start = Offset(x, top),
                end = Offset(x, bottom),
                strokeWidth = 0.75.dp.toPx(),
            )
            val measured = measurer.measure(AutoEqGridLabels[idx], style)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    (x - measured.size.width / 2f).coerceIn(left, right - measured.size.width),
                    bottom + 6.dp.toPx(),
                ),
            )
        }

        // Horizontal dB lines
        val step = if (range > 20.0) 10.0 else 5.0
        generateSequence(ceil(lo / step) * step) { it + step }
            .takeWhile { it <= hi }
            .forEach { absDb ->
                val y = yOf(absDb - centre)
                val isZero = absDb == 0.0
                drawLine(
                    color = if (isZero) Color.White.copy(alpha = 0.25f) else MelodicEqStageLine.copy(alpha = 0.65f),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = if (isZero) 1.2.dp.toPx() else 0.75.dp.toPx(),
                )
                val measured = measurer.measure(absDb.toInt().toString(), style)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        (left - measured.size.width - 5.dp.toPx()).coerceAtLeast(2.dp.toPx()),
                        y - measured.size.height / 2f,
                    ),
                )
            }

        val data = curves ?: return@Canvas
        val (raw, target, cor) = data.first
        val freqs = measurement!!.frequencies

        fun buildPath(values: DoubleArray): Path = Path().apply {
            freqs.forEachIndexed { i, f ->
                val x = xOf(f)
                val y = yOf(values[i] - centre)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }

        clipRect(left, top, left + (right - left) * appear, bottom) {
            drawPath(
                path = buildPath(target),
                color = TargetColor,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                ),
            )
            drawPath(
                path = buildPath(raw),
                color = OriginalColor,
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = buildPath(cor),
                color = CorrectedColor,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun SelectedAutoEqCard(
    correction: AutoEqCorrection,
    enabled: Boolean,
    fitting: Boolean,
    canTune: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onTune: ((AutoEqTuning) -> AutoEqTuning) -> Unit,
    onRemove: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    MelodicEqCard(padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeadphoneFormBadge(correction.form)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = correction.model,
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val info = listOfNotNull(
                    correction.source,
                    correction.rig,
                    "${correction.filters.size} bands",
                ).joinToString(" · ")
                Text(
                    text = info,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (fitting) {
                CircularProgressIndicator(
                    color = palette.textPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleEnabled(!enabled) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.melodic_eq_apply_correction),
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IosSwitch(checked = enabled, onCheckedChange = onToggleEnabled)
        }

        Spacer(Modifier.height(12.dp))

        val tuning = correction.tuning
        Column(Modifier.graphicsLayer { alpha = if (canTune) 1f else 0.4f }) {
            Text(
                text = stringResource(R.string.melodic_eq_filter_bands),
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AutoEqTuning.BandChoices.forEach { count ->
                    val active = tuning.bands == count
                    AutoEqChoiceChip(
                        label = stringResource(R.string.melodic_eq_bands_count, count),
                        selected = active,
                        onClick = { if (canTune) onTune { it.copy(bands = count) } },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.melodic_eq_correct_up_to),
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AutoEqTuning.MaxHzChoices.forEach { hz ->
                    val active = tuning.maxHz == hz
                    AutoEqChoiceChip(
                        label = "${hz / 1000} kHz",
                        selected = active,
                        onClick = { if (canTune) onTune { it.copy(maxHz = hz) } },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            AutoEqSliderRow(
                label = stringResource(R.string.melodic_eq_bass),
                valueText = (if (tuning.bassDb > 0) "+" else "") + String.format(Locale.ROOT, "%.0f dB", tuning.bassDb),
                value = tuning.bassDb.toFloat(),
                valueRange = -6f..6f,
                enabled = canTune,
                onValueChange = { v -> onTune { it.copy(bassDb = v.roundToInt().toDouble()) } },
            )
            AutoEqSliderRow(
                label = stringResource(R.string.melodic_eq_tilt),
                valueText = (if (tuning.tiltDbPerOctave > 0) "+" else "") +
                    String.format(Locale.ROOT, "%.1f dB/oct", tuning.tiltDbPerOctave),
                value = tuning.tiltDbPerOctave.toFloat(),
                valueRange = -1f..1f,
                enabled = canTune,
                onValueChange = { v -> onTune { it.copy(tiltDbPerOctave = (v * 10).roundToInt() / 10.0) } },
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!tuning.isDefault) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.pillUnselectedBg)
                        .clickable(enabled = canTune) { onTune { AutoEqTuning() } }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.melodic_eq_use_autoeq_fit),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.pillUnselectedBg)
                    .clickable(onClick = onRemove)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = Color(0xFFFF6B6B),
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.melodic_eq_remove),
                    color = Color(0xFFFF6B6B),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun AutoEqChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) palette.pillSelectedBg else palette.pillUnselectedBg)
            .border(
                width = 0.75.dp,
                color = if (selected) palette.pillSelectedBorder else palette.border,
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) {
                if (palette.isLight) Color.White else Color.Black
            } else {
                palette.textSecondary
            },
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun AutoEqSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = palette.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = palette.textPrimary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = palette.textPrimary.copy(alpha = 0.14f),
            ),
        )
    }
}

@Composable
private fun AutoEqDatabaseCard(
    totalCount: Int,
    results: List<AutoEqModel>,
    query: String,
    onQueryChange: (String) -> Unit,
    loading: Boolean,
    error: String?,
    selectedPath: String?,
    loadingPath: String?,
    onRefresh: () -> Unit,
    onSelectEntry: (AutoEqEntry) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    var expandedModel by remember { mutableStateOf<String?>(null) }

    MelodicEqCard(padding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.melodic_eq_database),
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (totalCount > 0) {
                    Text(
                        text = stringResource(R.string.melodic_eq_database_count, totalCount),
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.iconCircleBg)
                    .clickable(enabled = !loading, onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Search pill inside Database card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(CircleShape)
                .background(palette.searchBg)
                .border(0.75.dp, palette.border, CircleShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.melodic_eq_search_headphones),
                        color = palette.textMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
                    cursorBrush = SolidColor(palette.textPrimary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            loading && totalCount == 0 -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ThreeDotsLoadingIndicator(color = palette.textPrimary)
                }
            }
            error != null && totalCount == 0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(text = error, color = Color(0xFFFF8A80), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.retry),
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.pillUnselectedBg)
                            .clickable(onClick = onRefresh)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            results.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.melodic_eq_no_results),
                        color = MelodicEqFaint,
                        fontSize = 13.sp,
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    items(results, key = { it.name }) { model ->
                        val single = model.entries.size == 1
                        val isExpanded = expandedModel == model.name
                        val isSelectedModel = model.entries.any { it.path == selectedPath }
                        val firstEntry = model.entries.first()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (single) {
                                        onSelectEntry(firstEntry)
                                    } else {
                                        expandedModel = if (isExpanded) null else model.name
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HeadphoneFormBadge(model.form)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = model.name,
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelectedModel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (single) {
                                        firstEntry.sourceLabel
                                    } else {
                                        stringResource(R.string.melodic_eq_measurements_count, model.entries.size)
                                    },
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            when {
                                single && loadingPath == firstEntry.path -> {
                                    CircularProgressIndicator(
                                        color = palette.textPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                single && firstEntry.path == selectedPath -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                !single -> {
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        if (!single && isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 46.dp, end = 8.dp, bottom = 6.dp),
                            ) {
                                model.entries.forEach { entry ->
                                    val entrySelected = entry.path == selectedPath
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectEntry(entry) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = entry.sourceLabel,
                                            color = if (entrySelected) palette.textPrimary else palette.textSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = if (entrySelected) FontWeight.SemiBold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (loadingPath == entry.path) {
                                            CircularProgressIndicator(
                                                color = palette.textPrimary,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        } else if (entrySelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            color = palette.border,
                            thickness = 0.5.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeadphoneFormBadge(form: HeadphoneForm) {
    val palette = rememberMelodicSettingsPalette()
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(palette.iconCircleBg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Headphones,
            contentDescription = null,
            tint = palette.textPrimary,
            modifier = Modifier.size(18.dp),
        )
        if (form != HeadphoneForm.OverEar) {
            Text(
                text = if (form == HeadphoneForm.InEar) "IEM" else "BUD",
                color = palette.textPrimary,
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
            )
        }
    }
}
