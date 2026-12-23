package com.music.bitchord.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.ui.melodic.MelodicSettingsPalette
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import kotlinx.coroutines.launch

private val LicenseCardShape = RoundedCornerShape(24.dp)

/**
 * Modular entry representing an open-source license or legal notice.
 */
data class LicenseItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val licenseType: String,
    val url: String? = null,
    val bodyText: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = rememberMelodicSettingsPalette()

    val gpl3Summary = stringResource(R.string.licenses_gpl3_summary)
    val gplGenericSummary = stringResource(R.string.licenses_gpl_generic_summary)
    val apache2Summary = stringResource(R.string.licenses_apache2_summary)
    val mitSummary = stringResource(R.string.licenses_mit_summary)
    val mpl2Summary = stringResource(R.string.licenses_mpl2_summary)
    val bsd3Summary = stringResource(R.string.licenses_bsd3_summary)

    val soundChordSubtitle = stringResource(R.string.licenses_soundchord_subtitle)
    val bitChordSubtitle = stringResource(R.string.licenses_bitchord_subtitle)
    val newPipeSubtitle = stringResource(R.string.licenses_newpipe_subtitle)
    val innerTubeXSubtitle = stringResource(R.string.licenses_innertubex_subtitle)
    val ffmpegSubtitle = stringResource(R.string.licenses_ffmpeg_subtitle)
    val beatThisSubtitle = stringResource(R.string.licenses_beat_this_subtitle)

    val appLicenses = remember(
        soundChordSubtitle,
        bitChordSubtitle,
        newPipeSubtitle,
        innerTubeXSubtitle,
        ffmpegSubtitle,
        beatThisSubtitle,
        gpl3Summary,
        gplGenericSummary,
        mitSummary,
    ) {
        listOf(
            LicenseItem(
                id = "soundchord",
                name = "SoundChord",
                subtitle = soundChordSubtitle,
                licenseType = "GPL-3.0-only",
                url = "https://github.com/808andrex/SoundChord/blob/main/LICENSE",
                bodyText = gpl3Summary,
            ),
            LicenseItem(
                id = "bitchord",
                name = "BitChord",
                subtitle = bitChordSubtitle,
                licenseType = "GPL-3.0",
                url = "https://github.com/kushagrasinghx/BitChord",
                bodyText = gplGenericSummary,
            ),
            LicenseItem(
                id = "newpipe",
                name = "NewPipeExtractor",
                subtitle = newPipeSubtitle,
                licenseType = "GPL-3.0-or-later",
                url = "https://github.com/TeamNewPipe/NewPipeExtractor",
                bodyText = gplGenericSummary,
            ),
            LicenseItem(
                id = "innertubex",
                name = "InnerTubeX",
                subtitle = innerTubeXSubtitle,
                licenseType = "MetrolistGroup · GPL-3.0",
                url = "https://github.com/MetrolistGroup/InnerTubeX",
                bodyText = gplGenericSummary,
            ),
            LicenseItem(
                id = "ffmpeg",
                name = "FFmpeg / librempeg",
                subtitle = ffmpegSubtitle,
                licenseType = "LGPL / GPL",
                url = "https://ffmpeg.org",
                bodyText = gplGenericSummary,
            ),
            LicenseItem(
                id = "beat_this",
                name = "Beat This!",
                subtitle = beatThisSubtitle,
                licenseType = "MIT",
                url = "https://github.com/CPJKU/beat_this",
                bodyText = mitSummary,
            ),
        )
    }

    val androidXSubtitle = stringResource(R.string.licenses_androidx_subtitle)
    val media3Subtitle = stringResource(R.string.licenses_media3_subtitle)
    val ktorSubtitle = stringResource(R.string.licenses_ktor_subtitle)
    val okHttpSubtitle = stringResource(R.string.licenses_okhttp_subtitle)
    val coilSubtitle = stringResource(R.string.licenses_coil_subtitle)
    val hazeSubtitle = stringResource(R.string.licenses_haze_subtitle)
    val richTextSubtitle = stringResource(R.string.licenses_richtext_subtitle)
    val onnxSubtitle = stringResource(R.string.licenses_onnx_subtitle)
    val jsoupSubtitle = stringResource(R.string.licenses_jsoup_subtitle)
    val zxingSubtitle = stringResource(R.string.licenses_zxing_subtitle)
    val rhinoSubtitle = stringResource(R.string.licenses_rhino_subtitle)
    val quickJsSubtitle = stringResource(R.string.licenses_quickjs_subtitle)
    val smbjSubtitle = stringResource(R.string.licenses_smbj_subtitle)
    val libadbSubtitle = stringResource(R.string.licenses_libadb_subtitle)
    val conscryptSubtitle = stringResource(R.string.licenses_conscrypt_subtitle)
    val bouncyCastleSubtitle = stringResource(R.string.licenses_bouncycastle_subtitle)
    val protobufSubtitle = stringResource(R.string.licenses_protobuf_subtitle)

    val libraryLicenses = remember(
        androidXSubtitle,
        media3Subtitle,
        ktorSubtitle,
        okHttpSubtitle,
        coilSubtitle,
        hazeSubtitle,
        richTextSubtitle,
        onnxSubtitle,
        jsoupSubtitle,
        zxingSubtitle,
        rhinoSubtitle,
        quickJsSubtitle,
        smbjSubtitle,
        libadbSubtitle,
        conscryptSubtitle,
        bouncyCastleSubtitle,
        protobufSubtitle,
        apache2Summary,
        mitSummary,
        mpl2Summary,
        bsd3Summary,
        gplGenericSummary,
    ) {
        listOf(
            LicenseItem("androidx", "Jetpack Compose & AndroidX", androidXSubtitle, "Apache-2.0", "https://github.com/androidx/androidx", apache2Summary),
            LicenseItem("media3", "AndroidX Media3 (ExoPlayer)", media3Subtitle, "Apache-2.0", "https://github.com/androidx/media", apache2Summary),
            LicenseItem("ktor", "Ktor Client & Kotlinx Serialization / Coroutines", ktorSubtitle, "Apache-2.0", "https://github.com/ktorio/ktor", apache2Summary),
            LicenseItem("okhttp", "OkHttp", okHttpSubtitle, "Apache-2.0", "https://github.com/square/okhttp", apache2Summary),
            LicenseItem("coil", "Coil 3", coilSubtitle, "Apache-2.0", "https://github.com/coil-kt/coil", apache2Summary),
            LicenseItem("haze", "Haze", hazeSubtitle, "Apache-2.0", "https://github.com/chrisbanes/haze", apache2Summary),
            LicenseItem("richtext", "Compose RichText", richTextSubtitle, "Apache-2.0", "https://github.com/halilibo/compose-richtext", apache2Summary),
            LicenseItem("onnx", "ONNX Runtime", onnxSubtitle, "MIT", "https://github.com/microsoft/onnxruntime", mitSummary),
            LicenseItem("jsoup", "Jsoup", jsoupSubtitle, "MIT", "https://github.com/jhy/jsoup", mitSummary),
            LicenseItem("zxing", "ZXing Core", zxingSubtitle, "Apache-2.0", "https://github.com/zxing/zxing", apache2Summary),
            LicenseItem("rhino", "Mozilla Rhino", rhinoSubtitle, "MPL-2.0", "https://github.com/mozilla/rhino", mpl2Summary),
            LicenseItem("quickjs", "QuickJS-kt", quickJsSubtitle, "Apache-2.0", "https://github.com/dokar3/quickjs-kt", apache2Summary),
            LicenseItem("smbj", "SMBJ", smbjSubtitle, "Apache-2.0", "https://github.com/hierynomus/smbj", apache2Summary),
            LicenseItem("libadb", "libadb-android", libadbSubtitle, "GPL-3.0 / Apache-2.0", "https://github.com/MuntashirAkon/libadb-android", gplGenericSummary),
            LicenseItem("conscrypt", "Conscrypt", conscryptSubtitle, "Apache-2.0", "https://github.com/google/conscrypt", apache2Summary),
            LicenseItem("bouncycastle", "Bouncy Castle", bouncyCastleSubtitle, "MIT", "https://github.com/bcgit/bc-java", mitSummary),
            LicenseItem("protobuf", "Protobuf JavaLite", protobufSubtitle, "BSD-3-Clause", "https://github.com/protocolbuffers/protobuf", bsd3Summary),
        )
    }

    var selectedLicense by remember { mutableStateOf<LicenseItem?>(null) }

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
            text = stringResource(R.string.about_licenses),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        // Section 1: Application & base project
        LicensesSectionTitle(palette = palette, text = stringResource(R.string.licenses_section_app))
        Spacer(Modifier.height(10.dp))
        LicensesGroupCard(
            palette = palette,
            items = appLicenses,
            onItemClick = { item ->
                if (item.bodyText != null) selectedLicense = item
                else if (item.url != null) openLicenseUrl(context, item.url)
            },
        )

        Spacer(Modifier.height(22.dp))

        // Section 2: Open-source libraries
        LicensesSectionTitle(palette = palette, text = stringResource(R.string.licenses_section_libraries))
        Spacer(Modifier.height(10.dp))
        LicensesGroupCard(
            palette = palette,
            items = libraryLicenses,
            onItemClick = { item ->
                if (item.bodyText != null) selectedLicense = item
                else if (item.url != null) openLicenseUrl(context, item.url)
            },
        )

        Spacer(Modifier.height(22.dp))

        // Section 3: Non-affiliation disclaimer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(LicenseCardShape)
                .background(palette.cardBg)
                .border(1.dp, palette.border, LicenseCardShape)
                .padding(18.dp),
        ) {
            Text(
                text = stringResource(R.string.licenses_disclaimer_title),
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.licenses_disclaimer_body),
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }

    selectedLicense?.let { item ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        ModalBottomSheet(
            onDismissRequest = { selectedLicense = null },
            sheetState = sheetState,
            containerColor = palette.cardBg,
            contentColor = palette.textPrimary,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            tonalElevation = 0.dp,
            dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textMuted) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
            ) {
                Text(
                    text = item.name,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.licenseType,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = item.bodyText.orEmpty(),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (item.url != null) {
                        OutlinedButton(
                            onClick = { openLicenseUrl(context, item.url) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.licenses_open_on_github),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                sheetState.hide()
                                selectedLicense = null
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(text = stringResource(R.string.close))
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LicensesSectionTitle(palette: MelodicSettingsPalette, text: String) {
    Text(
        text = text,
        color = palette.textPrimary.copy(alpha = 0.72f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun LicensesGroupCard(
    palette: MelodicSettingsPalette,
    items: List<LicenseItem>,
    onItemClick: (LicenseItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LicenseCardShape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, LicenseCardShape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(color = palette.border, thickness = 1.dp)
            }
            LicenseItemRow(
                palette = palette,
                item = item,
                onClick = { onItemClick(item) },
            )
        }
    }
}

@Composable
private fun LicenseItemRow(
    palette: MelodicSettingsPalette,
    item: LicenseItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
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
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${item.licenseType} · ${item.subtitle}",
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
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

private fun openLicenseUrl(context: Context, url: String) {
    val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return
    val scheme = parsed.scheme?.lowercase()
    if ((scheme == "https" || scheme == "http") && !parsed.host.isNullOrBlank()) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, parsed)) }
    }
}
