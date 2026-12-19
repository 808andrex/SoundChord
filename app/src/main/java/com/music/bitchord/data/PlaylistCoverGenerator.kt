package com.music.bitchord.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.runtime.Immutable
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import com.music.bitchord.R
import com.music.bitchord.data.model.artworkAt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Editorial cover styles for playlists without a custom photo (Ticket #54). */
enum class PlaylistCoverStyle(val key: String) {
    GRADIENT_TOP("gt"),
    GRADIENT_BOTTOM("gb"),
    BLOOM("bl"),
    CENTERED("ct"),
    BOTTOM_END("be"),
    BACKDROP("bd"),
    ;

    companion object {
        fun fromKey(key: String?): PlaylistCoverStyle? = entries.firstOrNull { it.key == key }
    }
}

/** User's cover selection in the create/edit playlist carousel. */
sealed interface PlaylistCoverChoice {
    data class Generated(val style: PlaylistCoverStyle) : PlaylistCoverChoice
    data class Picked(val uri: Uri) : PlaylistCoverChoice
}

/**
 * Five-tone HSL palette derived from a playlist's top song artwork or a
 * deterministic seed when the playlist has no songs yet.
 */
@Immutable
class CoverPalette(
    val light: Int,
    val mid: Int,
    val deep: Int,
    val accent: Int,
    val dark: Int,
) {
    companion object {
        /** Builds the palette from a single base color, clamping saturation for flat gradients. */
        fun fromColor(color: Int): CoverPalette {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color, hsl)
            val hue = hsl[0]
            val sat = if (hsl[1] < 0.12f) hsl[1] else hsl[1].coerceIn(0.38f, 0.80f)

            fun tone(saturation: Float, lightness: Float): Int =
                ColorUtils.HSLToColor(floatArrayOf(hue, saturation.coerceIn(0f, 1f), lightness))

            return CoverPalette(
                light = tone(sat * 0.55f, 0.94f),
                mid = tone(sat * 0.75f, 0.76f),
                deep = tone(sat, 0.52f),
                accent = tone(sat, 0.44f),
                dark = tone(sat * 0.55f, 0.07f),
            )
        }

        /** Deterministic palette from [seed] when the playlist has no songs yet. */
        fun fromSeed(seed: String): CoverPalette {
            val hue = ((seed.hashCode() and 0x7fffffff) % 360).toFloat()
            return fromColor(ColorUtils.HSLToColor(floatArrayOf(hue, 0.62f, 0.5f)))
        }

        /** Extracts the dominant/vibrant color from [artwork]. Must be called off the main thread. */
        fun fromArtwork(artwork: Bitmap): CoverPalette {
            val palette = Palette.from(artwork).maximumColorCount(16).resizeBitmapArea(96 * 96).generate()
            val swatch = palette.vibrantSwatch
                ?: palette.lightVibrantSwatch
                ?: palette.darkVibrantSwatch
                ?: palette.dominantSwatch
                ?: palette.mutedSwatch
            return fromColor(swatch?.rgb ?: AColor.GRAY)
        }
    }
}

/** Renders editorial playlist covers onto a square [Bitmap] in four styles. */
object PlaylistCoverGenerator {
    @Volatile
    private var titleFace: Typeface? = null

    /** Loads SF Pro Display Bold once and caches it for subsequent renders. */
    fun prepare(context: Context) {
        if (titleFace == null) {
            titleFace = runCatching {
                ResourcesCompat.getFont(context.applicationContext, R.font.sf_pro_display_bold)
            }.getOrNull()
        }
    }

    const val ExportSize = 720
    private val InkDark = 0xFF0B0B0C.toInt()
    private val InkLight = 0xFFFFFFFF.toInt()
    private const val BackdropPixels = 48

    private val BackdropFilter = ColorMatrixColorFilter(
        ColorMatrix().apply {
            setSaturation(1.25f)
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.62f, 0f, 0f, 0f, 0f,
                        0f, 0.62f, 0f, 0f, 0f,
                        0f, 0f, 0.62f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
        }
    )

    fun render(
        style: PlaylistCoverStyle,
        title: String,
        palette: CoverPalette,
        artwork: Bitmap?,
        size: Int = ExportSize,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = size.toFloat()

        val ink = when (style) {
            PlaylistCoverStyle.GRADIENT_TOP -> {
                drawGradient(canvas, s, palette)
                adaptiveInk(ColorUtils.blendARGB(palette.light, palette.mid, 0.4f))
            }
            PlaylistCoverStyle.GRADIENT_BOTTOM -> {
                drawGradientBottom(canvas, s, palette)
                adaptiveInk(ColorUtils.blendARGB(palette.deep, palette.accent, 0.6f))
            }
            PlaylistCoverStyle.BLOOM -> {
                drawGradient(canvas, s, palette)
                drawBloom(canvas, s, palette)
                adaptiveInk(ColorUtils.blendARGB(palette.deep, palette.accent, 0.55f))
            }
            PlaylistCoverStyle.CENTERED -> {
                drawCenteredAura(canvas, s, palette)
                adaptiveInk(ColorUtils.blendARGB(palette.accent, palette.mid, 0.45f))
            }
            PlaylistCoverStyle.BOTTOM_END -> {
                drawBottomEndGradient(canvas, s, palette)
                adaptiveInk(ColorUtils.blendARGB(palette.mid, palette.light, 0.55f))
            }
            PlaylistCoverStyle.BACKDROP -> {
                drawBackdrop(canvas, s, palette, artwork)
                InkLight
            }
        }
        if (style == PlaylistCoverStyle.BLOOM) {
            drawBloomContrastScrim(canvas, s, isLightInk = ink == InkLight)
        }
        drawTitle(canvas, title, s, style = style, ink = ink)
        return bitmap
    }

    /** Picks white ink on dark/deep-saturated backgrounds and dark ink on light ones. */
    private fun adaptiveInk(backgroundColor: Int): Int =
        if (ColorUtils.calculateLuminance(backgroundColor) < 0.34) InkLight else InkDark

    private fun drawGradient(canvas: Canvas, s: Float, palette: CoverPalette) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, s, s,
            intArrayOf(palette.light, palette.mid, palette.deep),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, s, s, paint)
    }

    private fun drawGradientBottom(canvas: Canvas, s: Float, palette: CoverPalette) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, s,
            intArrayOf(palette.mid, palette.deep, palette.accent),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, s, s, paint)
    }

    private fun drawCenteredAura(canvas: Canvas, s: Float, palette: CoverPalette) {
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, s, s,
                intArrayOf(palette.deep, palette.mid, palette.accent),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, s, s, base)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                s * 0.5f, s * 0.48f, s * 0.68f,
                intArrayOf(
                    ColorUtils.setAlphaComponent(palette.light, 195),
                    ColorUtils.setAlphaComponent(palette.mid, 85),
                    ColorUtils.setAlphaComponent(palette.deep, 0),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, s, s, glow)
    }

    private fun drawBottomEndGradient(canvas: Canvas, s: Float, palette: CoverPalette) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, s, s,
                intArrayOf(palette.deep, palette.mid, palette.light),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, s, s, paint)
    }

    /** Soft diffused radial glows instead of hard-edged circles so no geometric notches appear. */
    private fun drawBloom(canvas: Canvas, s: Float, palette: CoverPalette) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val blooms = listOf(
            Triple(0.12f, 0.48f, ColorUtils.blendARGB(palette.accent, AColor.WHITE, 0.10f)),
            Triple(0.88f, 0.52f, ColorUtils.blendARGB(palette.deep, AColor.BLACK, 0.12f)),
            Triple(0.50f, 0.25f, palette.light),
        )
        for ((x, y, color) in blooms) {
            paint.shader = RadialGradient(
                x * s, y * s, s * 0.72f,
                intArrayOf(
                    ColorUtils.setAlphaComponent(color, 215),
                    ColorUtils.setAlphaComponent(color, 95),
                    ColorUtils.setAlphaComponent(color, 0),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, s, s, paint)
        }
    }

    private fun drawBloomContrastScrim(canvas: Canvas, s: Float, isLightInk: Boolean) {
        val scrimColor = if (isLightInk) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        val maxAlpha = if (isLightInk) 64 else 38
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, s * 0.45f, 0f, s,
                ColorUtils.setAlphaComponent(scrimColor, 0),
                ColorUtils.setAlphaComponent(scrimColor, maxAlpha),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, s * 0.45f, s, s, paint)
    }

    private fun drawBackdrop(canvas: Canvas, s: Float, palette: CoverPalette, artwork: Bitmap?) {
        canvas.drawColor(palette.dark)
        if (artwork != null) {
            val soft = softened(artwork)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            paint.colorFilter = BackdropFilter
            canvas.drawBitmap(soft, null, RectF(0f, 0f, s, s), paint)
            soft.recycle()
        } else {
            drawGlows(canvas, s, palette)
        }
        val shade = Paint()
        shade.shader = LinearGradient(
            0f, 0f, 0f, s,
            intArrayOf(0x33000000, 0x66000000, (0xE6 shl 24) or (palette.dark and 0xFFFFFF)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, s, s, shade)
    }

    private fun drawGlows(canvas: Canvas, s: Float, palette: CoverPalette) {
        val spots = listOf(
            Triple(0.20f, 0.25f, palette.accent),
            Triple(0.85f, 0.40f, palette.deep),
            Triple(0.45f, 0.95f, palette.mid),
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for ((x, y, color) in spots) {
            paint.shader = RadialGradient(
                x * s, y * s, s * 0.8f,
                ColorUtils.setAlphaComponent(color, 200),
                ColorUtils.setAlphaComponent(color, 0),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, s, s, paint)
        }
    }

    private fun softened(src: Bitmap): Bitmap {
        val side = minOf(src.width, src.height)
        val crop = Rect(
            (src.width - side) / 2,
            (src.height - side) / 2,
            (src.width + side) / 2,
            (src.height + side) / 2,
        )
        val tiny = Bitmap.createBitmap(BackdropPixels, BackdropPixels, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tiny)
        canvas.drawColor(AColor.BLACK)
        canvas.drawBitmap(src, crop, Rect(0, 0, BackdropPixels, BackdropPixels), Paint(Paint.FILTER_BITMAP_FLAG))
        boxBlur(tiny, radius = 5, passes = 3)
        return tiny
    }

    private fun boxBlur(bitmap: Bitmap, radius: Int, passes: Int) {
        val w = bitmap.width
        val h = bitmap.height
        val from = IntArray(w * h)
        val into = IntArray(w * h)
        bitmap.getPixels(from, 0, w, 0, 0, w, h)
        repeat(passes) {
            blurPass(from, into, w, h, radius, horizontal = true)
            blurPass(into, from, w, h, radius, horizontal = false)
        }
        bitmap.setPixels(from, 0, w, 0, 0, w, h)
    }

    private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val length = if (horizontal) w else h
        val window = 2 * radius + 1
        for (line in 0 until lines) {
            fun at(i: Int): Int = if (horizontal) line * w + i else i * w + line
            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val p = src[at(i.coerceIn(0, length - 1))]
                r += (p shr 16) and 0xFF
                g += (p shr 8) and 0xFF
                b += p and 0xFF
            }
            for (i in 0 until length) {
                dst[at(i)] = (0xFF shl 24) or ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
                val entering = src[at((i + radius + 1).coerceAtMost(length - 1))]
                val leaving = src[at((i - radius).coerceAtLeast(0))]
                r += ((entering shr 16) and 0xFF) - ((leaving shr 16) and 0xFF)
                g += ((entering shr 8) and 0xFF) - ((leaving shr 8) and 0xFF)
                b += (entering and 0xFF) - (leaving and 0xFF)
            }
        }
    }

    private fun drawTitle(canvas: Canvas, title: String, s: Float, style: PlaylistCoverStyle, ink: Int) {
        val text = title.trim()
        if (text.isEmpty()) return
        val isCentered = style == PlaylistCoverStyle.CENTERED
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = titleFace ?: Typeface.create("sans-serif", Typeface.BOLD)
            textSize = s * if (isCentered) 0.122f else 0.108f
            letterSpacing = -0.045f
        }
        val alignment = when (style) {
            PlaylistCoverStyle.CENTERED -> android.text.Layout.Alignment.ALIGN_CENTER
            PlaylistCoverStyle.BOTTOM_END -> android.text.Layout.Alignment.ALIGN_OPPOSITE
            else -> android.text.Layout.Alignment.ALIGN_NORMAL
        }
        val boxWidth = (s * 0.80f).toInt()
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, boxWidth)
            .setAlignment(alignment)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, 0.98f)
            .build()
        val x = when (style) {
            PlaylistCoverStyle.CENTERED -> (s - boxWidth) * 0.5f
            PlaylistCoverStyle.BOTTOM_END -> s * 0.91f - boxWidth
            else -> s * 0.09f
        }
        val y = when (style) {
            PlaylistCoverStyle.GRADIENT_TOP -> s * 0.09f
            PlaylistCoverStyle.CENTERED -> (s - layout.height) * 0.5f
            PlaylistCoverStyle.GRADIENT_BOTTOM,
            PlaylistCoverStyle.BLOOM,
            PlaylistCoverStyle.BOTTOM_END,
            PlaylistCoverStyle.BACKDROP,
            -> s * 0.91f - layout.height
        }
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}

/** Converts a [CoverPalette] into 5 Compose [Color]s tailored to each [PlaylistCoverStyle] for fluid animated headers. */
fun CoverPalette.toFluidColors(style: PlaylistCoverStyle): List<androidx.compose.ui.graphics.Color> {
    val cLight = androidx.compose.ui.graphics.Color(light)
    val cMid = androidx.compose.ui.graphics.Color(mid)
    val cDeep = androidx.compose.ui.graphics.Color(deep)
    val cAccent = androidx.compose.ui.graphics.Color(accent)
    val cDark = androidx.compose.ui.graphics.Color(dark)
    return when (style) {
        PlaylistCoverStyle.GRADIENT_TOP -> listOf(cLight, cMid, cDeep, cLight, cAccent)
        PlaylistCoverStyle.GRADIENT_BOTTOM -> listOf(cMid, cDeep, cAccent, cDeep, cLight)
        PlaylistCoverStyle.BLOOM -> listOf(cAccent, cLight, cDeep, cMid, cAccent)
        PlaylistCoverStyle.CENTERED -> listOf(cAccent, cMid, cLight, cDeep, cAccent)
        PlaylistCoverStyle.BOTTOM_END -> listOf(cDeep, cMid, cLight, cAccent, cDeep)
        PlaylistCoverStyle.BACKDROP -> listOf(cDark, cAccent, cDeep, cDark, cMid)
    }
}

fun PlaylistCoverStyle.fluidAnimationSpeed(): Float = when (this) {
    PlaylistCoverStyle.GRADIENT_TOP -> 0.85f
    PlaylistCoverStyle.GRADIENT_BOTTOM -> 0.95f
    PlaylistCoverStyle.BLOOM -> 1.15f
    PlaylistCoverStyle.CENTERED -> 1.05f
    PlaylistCoverStyle.BOTTOM_END -> 0.90f
    PlaylistCoverStyle.BACKDROP -> 0.75f
}

/**
 * Stores generated (`gen.<id>.<style>.<source>.<title>.<ts>.webp`) and picked
 * (`img.<id>.<ts>.webp`) playlist covers in `filesDir/playlist_covers/` without
 * requiring Room migrations.
 */
object PlaylistCoverStore {
    internal const val DIR = "playlist_covers"
    internal const val GENERATED = "gen"
    internal const val PICKED = "img"
    private val SAFE_CHARS = Regex("[^A-Za-z0-9_-]")

    class Parsed(val playlistId: String, val style: PlaylistCoverStyle, val sourceKey: String, val titleKey: String)

    fun sourceKey(sourceId: String?): String = hashKey(sourceId ?: "-")

    fun titleKey(title: String): String = hashKey(title.trim())

    private fun hashKey(value: String): String = (value.hashCode().toLong() and 0xFFFFFFFFL).toString(16)

    internal fun safeId(id: String): String =
        PlaylistCovers.normalizePlaylistId(id.trim().removePrefix("local:playlist:"))
            .replace(SAFE_CHARS, "_")

    fun isManaged(thumbnailUrl: String?): Boolean = thumbnailUrl != null && thumbnailUrl.contains("/$DIR/")

    fun parse(thumbnailUrl: String?): Parsed? {
        val url = thumbnailUrl?.substringBefore('?') ?: return null
        if (!isManaged(url)) return null
        val parts = url.substringAfterLast('/').split('.')
        if (parts.size != 7 || parts[0] != GENERATED || parts[6] != "webp") return null
        val style = PlaylistCoverStyle.fromKey(parts[2]) ?: return null
        return Parsed(parts[1], style, parts[3], parts[4])
    }

    internal fun parseOwnedPlaylistId(fileName: String): String? {
        val parts = fileName.split('.')
        return when {
            parts.size == 7 && parts[0] == GENERATED && parts[6] == "webp" -> parts[1]
            parts.size == 4 && parts[0] == PICKED && parts[3] == "webp" -> parts[1]
            else -> null
        }
    }

    private fun directory(context: Context): File =
        File(context.applicationContext.filesDir, DIR).apply { mkdirs() }

    private fun newFile(context: Context, vararg parts: String): File =
        File(directory(context), (parts.toList() + listOf(System.currentTimeMillis().toString(), "webp")).joinToString("."))

    suspend fun saveGenerated(
        context: Context,
        playlistId: String,
        style: PlaylistCoverStyle,
        sourceId: String?,
        title: String,
        bitmap: Bitmap,
    ): Uri = withContext(Dispatchers.IO) {
        val safe = safeId(playlistId)
        val file = newFile(context, GENERATED, safe, style.key, sourceKey(sourceId), titleKey(title))
        write(bitmap, file)
        val uri = Uri.fromFile(file)
        deleteStale(context, playlistId, uri.toString())
        uri
    }

    suspend fun savePicked(context: Context, playlistId: String, uri: Uri): Uri? = withContext(Dispatchers.IO) {
        try {
            val size = PlaylistCoverGenerator.ExportSize
            val request = ImageRequest.Builder(context.applicationContext)
                .data(uri)
                .size(size, size)
                .scale(Scale.FILL)
                .allowHardware(false)
                .build()
            val decoded = context.applicationContext.imageLoader.execute(request).image?.toBitmap() ?: return@withContext null
            val square = centerCropSquare(decoded, size)
            val safe = safeId(playlistId)
            val file = newFile(context, PICKED, safe)
            write(square, file)
            val savedUri = Uri.fromFile(file)
            deleteStale(context, playlistId, savedUri.toString())
            savedUri
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun findLatestCoverFile(context: Context, playlistId: String): File? {
        val safe = safeId(playlistId)
        return directory(context).listFiles()
            ?.filter { file ->
                file.isFile &&
                    file.extension.equals("webp", ignoreCase = true) &&
                    (file.name.startsWith("$GENERATED.$safe.") || file.name.startsWith("$PICKED.$safe."))
            }
            ?.maxByOrNull { it.lastModified() }
    }

    fun deleteStale(context: Context, playlistId: String, keepUrl: String?) {
        val keep = keepUrl?.substringBefore('?')?.substringAfterLast('/')
        val safe = safeId(playlistId)
        directory(context).listFiles()?.forEach { file ->
            val mine = file.name.startsWith("$GENERATED.$safe.") || file.name.startsWith("$PICKED.$safe.")
            if (mine && file.name != keep) file.delete()
        }
        // Also remove any legacy .jpg when replaced by a .webp cover
        if (keep != null) {
            File(directory(context), "$safe.jpg").takeIf { it.isFile }?.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun write(bitmap: Bitmap, file: File) {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        file.outputStream().buffered().use { out -> bitmap.compress(format, 92, out) }
    }

    private fun centerCropSquare(src: Bitmap, size: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(
            src,
            Rect((src.width - side) / 2, (src.height - side) / 2, (src.width + side) / 2, (src.height + side) / 2),
            Rect(0, 0, size, size),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        return out
    }
}

/** High-level coordinator for loading artwork, rendering editorial covers, and refreshing stale ones. */
object PlaylistCoverEngine {
    suspend fun loadArtwork(context: Context, url: String?): Bitmap? {
        val appContext = context.applicationContext
        PlaylistCoverGenerator.prepare(appContext)
        if (url.isNullOrBlank()) return null
        return try {
            val request = ImageRequest.Builder(appContext)
                .data(url.artworkAt(256))
                .size(256, 256)
                .allowHardware(false)
                .build()
            appContext.imageLoader.execute(request).image?.toBitmap()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun paletteFor(artwork: Bitmap?, seed: String): CoverPalette =
        artwork?.let(CoverPalette::fromArtwork) ?: CoverPalette.fromSeed(seed)

    suspend fun create(
        context: Context,
        playlistId: String,
        title: String,
        choice: PlaylistCoverChoice,
        topSongId: String?,
        artworkUrl: String?,
    ): Uri? {
        val appContext = context.applicationContext
        val uri = when (choice) {
            is PlaylistCoverChoice.Picked -> PlaylistCoverStore.savePicked(appContext, playlistId, choice.uri)
            is PlaylistCoverChoice.Generated -> {
                val artwork = loadArtwork(appContext, artworkUrl)
                val bitmap = withContext(Dispatchers.Default) {
                    PlaylistCoverGenerator.render(
                        style = choice.style,
                        title = title,
                        palette = paletteFor(artwork, playlistId),
                        artwork = artwork,
                    )
                }
                PlaylistCoverStore.saveGenerated(appContext, playlistId, choice.style, topSongId, title, bitmap)
            }
        }
        if (uri != null) {
            PlaylistCovers.notifyCoverChanged(playlistId, uri)
        }
        return uri
    }

    /**
     * Re-renders a generated editorial cover in the background when the playlist's
     * title or first song changed since it was last generated. User-picked photos
     * and remote covers without a generated `.webp` file are left untouched.
     */
    suspend fun refreshIfStale(
        context: Context,
        playlistId: String,
        title: String,
        topSongId: String?,
        artworkUrl: String?,
    ): Uri? {
        val appContext = context.applicationContext
        val latest = withContext(Dispatchers.IO) {
            PlaylistCoverStore.findLatestCoverFile(appContext, playlistId)
        } ?: return null
        val parsed = PlaylistCoverStore.parse(Uri.fromFile(latest).toString()) ?: return null
        if (parsed.sourceKey == PlaylistCoverStore.sourceKey(topSongId) &&
            parsed.titleKey == PlaylistCoverStore.titleKey(title)
        ) {
            return null
        }
        return create(
            context = appContext,
            playlistId = playlistId,
            title = title,
            choice = PlaylistCoverChoice.Generated(parsed.style),
            topSongId = topSongId,
            artworkUrl = artworkUrl,
        )
    }
}
