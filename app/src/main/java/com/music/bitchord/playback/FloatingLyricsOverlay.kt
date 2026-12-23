package com.music.bitchord.playback

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Floating lyrics overlay modeled after Mochy-Music:
 * - Circular album art bubble + 2-line lyric card beside it
 * - Dominant cover color extracted via Palette with >= 4.5:1 contrast ink
 * - Free dragging with smooth horizontal edge docking (left/right mirroring)
 * - Drag down to the bottom "Close" pill to dismiss
 * - Tapping the cover or lyric card opens [MainActivity] with the player expanded
 */
internal class FloatingLyricsOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = context.resources.displayMetrics.density
    private val screenWidth = context.resources.displayMetrics.widthPixels
    private val screenHeight = context.resources.displayMetrics.heightPixels
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var rootRow: LinearLayout? = null
    private var coverView: ImageView? = null
    private var cardLayout: LinearLayout? = null
    private var currentLineView: TextView? = null
    private var nextLineView: TextView? = null
    private var cardBackground: GradientDrawable? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var dropScrim: FrameLayout? = null
    private var dropPill: TextView? = null
    private var dropParams: WindowManager.LayoutParams? = null
    private var dropAttached = false
    private var hoveringClose = false

    private var coverSizePx = 0
    private var gapPx = 0
    private var bubbleWidthPx = 0
    private var marginHPx = 0
    private var attached = false
    private var dockedRight = false
    @Volatile
    var dismissedForSession = false
        private set

    fun resetSessionDismissal() {
        dismissedForSession = false
    }
    private var lastSongId: String? = null
    private var lastArtworkUrl: String? = null
    private var lastCurrentLine: String? = null
    private var lastNextLine: String? = null
    private var artworkJob: Job? = null
    private var colorAnimator: ValueAnimator? = null
    private var dockAnimator: ValueAnimator? = null

    private var currentCardColor = DEFAULT_CARD_COLOR
    private var currentInkColor = DEFAULT_INK_COLOR

    fun show(
        songId: String,
        artworkUrl: String?,
        currentLine: String,
        nextLine: String?,
    ) {
        if (dismissedForSession) return
        if (!Settings.canDrawOverlays(context)) {
            hide()
            return
        }
        ensureView()

        if (songId != lastSongId || artworkUrl != lastArtworkUrl) {
            lastSongId = songId
            lastArtworkUrl = artworkUrl
            loadArtworkAndAccent(artworkUrl)
        }

        if (currentLine != lastCurrentLine) {
            lastCurrentLine = currentLine
            animateLineSwap(currentLineView, currentLine)
        }
        val normalizedNext = nextLine.orEmpty()
        if (normalizedNext != lastNextLine) {
            lastNextLine = normalizedNext
            val view = nextLineView
            if (view != null) {
                view.visibility = if (normalizedNext.isBlank()) View.GONE else View.VISIBLE
                if (normalizedNext.isNotBlank()) {
                    animateLineSwap(view, normalizedNext)
                }
            }
        }

        if (!attached) {
            val view = rootRow ?: return
            val params = layoutParams ?: return
            runCatching {
                windowManager.addView(view, params)
                attached = true
            }
        }
    }

    fun hide() {
        lastCurrentLine = null
        lastNextLine = null
        hideDropTarget()
        dockAnimator?.cancel()
        if (!attached) return
        val view = rootRow ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        attached = false
    }

    fun dismiss() {
        hide()
        artworkJob?.cancel()
        colorAnimator?.cancel()
        scope.cancel()
        rootRow = null
        coverView = null
        cardLayout = null
        currentLineView = null
        nextLineView = null
        cardBackground = null
        layoutParams = null
        dropScrim = null
        dropPill = null
        dropParams = null
    }

    private fun animateLineSwap(view: TextView?, text: String) {
        if (view == null) return
        view.animate().cancel()
        view.alpha = 0.25f
        view.translationY = px(4f).toFloat()
        view.text = text
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(200L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun loadArtworkAndAccent(url: String?) {
        artworkJob?.cancel()
        if (url.isNullOrBlank()) {
            coverView?.setImageDrawable(null)
            animateCardColors(DEFAULT_CARD_COLOR, DEFAULT_INK_COLOR)
            return
        }
        artworkJob = scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val req = ImageRequest.Builder(context)
                        .data(url)
                        .size(160, 160)
                        .allowHardware(false)
                        .build()
                    context.imageLoader.execute(req).image?.toBitmap()
                }.getOrNull()
            }
            if (bitmap == null) {
                coverView?.setImageDrawable(null)
                animateCardColors(DEFAULT_CARD_COLOR, DEFAULT_INK_COLOR)
                return@launch
            }
            coverView?.setImageBitmap(bitmap)
            val (fill, ink) = withContext(Dispatchers.Default) {
                extractAccessibleColors(bitmap)
            }
            animateCardColors(fill, ink)
        }
    }

    private fun extractAccessibleColors(bitmap: Bitmap): Pair<Int, Int> {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val accent = palette.vibrantSwatch?.rgb
            ?: palette.lightVibrantSwatch?.rgb
            ?: palette.darkVibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: return DEFAULT_CARD_COLOR to DEFAULT_INK_COLOR

        var fill = accent or (0xFF shl 24)
        val darkInk = ColorUtils.calculateContrast(DARK_INK, fill) >=
            ColorUtils.calculateContrast(Color.WHITE, fill)
        val ink = if (darkInk) DARK_INK else Color.WHITE
        val away = if (darkInk) Color.WHITE else Color.BLACK
        var steps = 0
        while (ColorUtils.calculateContrast(ink, fill) < MIN_CONTRAST && steps < 12) {
            fill = ColorUtils.blendARGB(fill, away, 0.1f)
            steps++
        }
        return fill to ink
    }

    private fun animateCardColors(targetFill: Int, targetInk: Int) {
        val bg = cardBackground ?: return
        val startFill = currentCardColor
        val startInk = currentInkColor
        colorAnimator?.cancel()
        val eval = ArgbEvaluator()
        colorAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320L
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                currentCardColor = eval.evaluate(f, startFill, targetFill) as Int
                currentInkColor = eval.evaluate(f, startInk, targetInk) as Int
                bg.setColor(currentCardColor)
                currentLineView?.setTextColor(currentInkColor)
                nextLineView?.setTextColor(ColorUtils.setAlphaComponent(currentInkColor, (255 * 0.58f).roundToInt()))
            }
            start()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureView() {
        if (rootRow != null) return

        val coverSize = px(56f)
        val gap = px(10f)
        val marginH = px(14f)
        val bubbleWidth = (screenWidth - marginH * 2 - coverSize - gap).coerceIn(px(180f), px(270f))
        coverSizePx = coverSize
        gapPx = gap
        marginHPx = marginH
        bubbleWidthPx = bubbleWidth

        val coverPlaceholder = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF2C2D31.toInt())
        }

        val cover = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = coverPlaceholder
            elevation = 8f * density
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
        }

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18f * density
            setColor(currentCardColor)
        }

        val topLine = TextView(context).apply {
            setTextColor(currentInkColor)
            textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }

        val bottomLine = TextView(context).apply {
            setTextColor(ColorUtils.setAlphaComponent(currentInkColor, (255 * 0.58f).roundToInt()))
            textSize = 12.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            elevation = 6f * density
            setPadding(px(14f), px(10f), px(14f), px(10f))
            addView(topLine, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(
                bottomLine,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = px(2f)
                },
            )
        }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            addView(cover, LinearLayout.LayoutParams(coverSize, coverSize))
            addView(
                card,
                LinearLayout.LayoutParams(bubbleWidth, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = gap
                },
            )
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = marginH
            y = px(96f)
        }

        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var dragging = false

        row.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dockAnimator?.cancel()
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchStartX
                    val dy = event.rawY - touchStartY
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                        if (dockedRight) {
                            startX += bubbleWidth + gap
                            params.x = startX
                        }
                        cardLayout?.apply {
                            animate().cancel()
                            visibility = View.GONE
                        }
                        coverView?.apply {
                            animate().cancel()
                            animate().scaleX(1.08f).scaleY(1.08f).setDuration(140L).start()
                        }
                        showDropTarget()
                    }
                    if (dragging) {
                        params.x = (startX + dx.toInt()).coerceIn(0, (screenWidth - coverSize).coerceAtLeast(0))
                        params.y = (startY + dy.toInt()).coerceIn(px(24f), (screenHeight - coverSize - px(24f)).coerceAtLeast(px(48f)))
                        if (attached) {
                            runCatching { windowManager.updateViewLayout(row, params) }
                        }
                        updateDropHover((params.y + coverSize / 2).toFloat())
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!dragging) {
                        openExpandedPlayer()
                    } else {
                        val shouldClose = hoveringClose
                        hideDropTarget()
                        coverView?.apply {
                            animate().cancel()
                            animate().scaleX(1f).scaleY(1f).setDuration(160L).start()
                        }
                        if (shouldClose) {
                            row.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            dismissedForSession = true
                            hide()
                            cardLayout?.apply {
                                alpha = 1f
                                scaleX = 1f
                                scaleY = 1f
                                visibility = View.VISIBLE
                            }
                        } else {
                            dockToNearestEdge(row, params, coverSize, gap, marginH)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        rootRow = row
        coverView = cover
        cardLayout = card
        currentLineView = topLine
        nextLineView = bottomLine
        cardBackground = bg
        layoutParams = params
    }

    private fun dockToNearestEdge(
        row: LinearLayout,
        params: WindowManager.LayoutParams,
        coverSize: Int,
        gap: Int,
        marginH: Int,
    ) {
        val coverCenterX = params.x + coverSize / 2
        val snapRight = coverCenterX >= screenWidth / 2
        val fullW = coverSize + gap + bubbleWidthPx
        val targetX = if (snapRight) (screenWidth - fullW - marginH).coerceAtLeast(marginH) else marginH

        if (snapRight != dockedRight) {
            dockedRight = snapRight
            reorderRowForDock(row, coverSize, gap)
        }
        if (snapRight) {
            params.x = (params.x - (bubbleWidthPx + gap)).coerceIn(0, (screenWidth - fullW).coerceAtLeast(0))
        }

        cardLayout?.apply {
            visibility = View.VISIBLE
            alpha = 0f
            scaleX = 0.82f
            scaleY = 0.82f
            pivotX = if (snapRight) bubbleWidthPx.toFloat() else 0f
            pivotY = height.toFloat() / 2f
            animate().cancel()
            animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(220L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
        if (attached) {
            runCatching { windowManager.updateViewLayout(row, params) }
        }

        dockAnimator?.cancel()
        dockAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                if (attached) {
                    runCatching { windowManager.updateViewLayout(row, params) }
                }
            }
            start()
        }
    }

    private fun reorderRowForDock(row: LinearLayout, coverSize: Int, gap: Int) {
        val cover = coverView ?: return
        val card = cardLayout ?: return
        row.removeAllViews()
        val cardLp = (card.layoutParams as? LinearLayout.LayoutParams)
            ?: LinearLayout.LayoutParams(px(220f), LinearLayout.LayoutParams.WRAP_CONTENT)
        val coverLp = LinearLayout.LayoutParams(coverSize, coverSize)
        if (dockedRight) {
            cardLp.marginStart = 0
            cardLp.marginEnd = gap
            row.addView(card, cardLp)
            row.addView(cover, coverLp)
        } else {
            cardLp.marginEnd = 0
            cardLp.marginStart = gap
            row.addView(cover, coverLp)
            row.addView(card, cardLp)
        }
    }

    private fun showDropTarget() {
        ensureDropTarget()
        val scrim = dropScrim ?: return
        val params = dropParams ?: return
        hoveringClose = false
        updateDropPillStyle(false)
        if (!dropAttached) {
            runCatching {
                windowManager.addView(scrim, params)
                dropAttached = true
            }
        }
        scrim.alpha = 0f
        scrim.animate().cancel()
        scrim.animate().alpha(1f).setDuration(160L).start()
        dropPill?.apply {
            translationY = px(48f).toFloat()
            animate().cancel()
            animate().translationY(0f).setDuration(260L).setInterpolator(OvershootInterpolator(1.3f)).start()
        }
    }

    private fun updateDropHover(rawY: Float) {
        val closeThreshold = screenHeight - px(120f)
        val nextHover = rawY >= closeThreshold
        if (nextHover != hoveringClose) {
            hoveringClose = nextHover
            if (nextHover) dropPill?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            updateDropPillStyle(nextHover)
        }
    }

    private fun updateDropPillStyle(lit: Boolean) {
        val pill = dropPill ?: return
        val bg = pill.background as? GradientDrawable ?: return
        if (lit) {
            bg.setColor(0xFFE5484D.toInt())
            pill.setTextColor(Color.WHITE)
            pill.animate().scaleX(1.08f).scaleY(1.08f).setDuration(140L).start()
        } else {
            bg.setColor(0xF0242528.toInt())
            pill.setTextColor(Color.WHITE)
            pill.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
        }
    }

    private fun hideDropTarget() {
        hoveringClose = false
        if (!dropAttached) return
        val scrim = dropScrim ?: return
        runCatching { windowManager.removeViewImmediate(scrim) }
        dropAttached = false
    }

    private fun ensureDropTarget() {
        if (dropScrim != null) return
        val pillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 50f * density
            setColor(0xF0242528.toInt())
        }
        val pill = TextView(context).apply {
            text = "✕  ${context.getString(R.string.floating_lyrics_close)}"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = pillBg
            setPadding(px(20f), px(11f), px(20f), px(11f))
            elevation = 8f * density
        }
        val scrim = FrameLayout(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(0x8C000000.toInt(), Color.TRANSPARENT),
            )
            addView(
                pill,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                ).apply {
                    bottomMargin = px(36f)
                },
            )
        }
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            px(190f),
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }
        dropScrim = scrim
        dropPill = pill
        dropParams = params
    }

    private fun openExpandedPlayer() {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(PlayerDeepLink.EXTRA_OPEN_PLAYER, true)
        }
        runCatching { context.startActivity(launchIntent) }
    }

    private fun px(dp: Float): Int = (dp * density).roundToInt()

    private companion object {
        const val DEFAULT_CARD_COLOR = 0xFFE8EEF1.toInt()
        const val DARK_INK = 0xFF0D0D0E.toInt()
        const val DEFAULT_INK_COLOR = DARK_INK
        const val MIN_CONTRAST = 4.5
    }
}
