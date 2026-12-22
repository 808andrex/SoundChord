package com.music.bitchord.playback

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.music.bitchord.MainActivity
import com.music.bitchord.data.settings.AppSettings
import kotlin.math.abs

/**
 * Lightweight system-overlay pill that displays the active synced lyric line
 * over other apps when [AppSettings.floatingLyrics] is enabled and
 * `SYSTEM_ALERT_WINDOW` has been granted.
 *
 * Driven directly by [PlaybackService]'s existing lyric ticker so no extra
 * network lookups or timers are created.
 */
internal class FloatingLyricsOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var container: LinearLayout? = null
    private var lyricView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var attached = false
    private var lastLine: String? = null

    fun showLine(text: String) {
        if (!Settings.canDrawOverlays(context)) {
            hide()
            return
        }
        ensureView()
        if (text != lastLine) {
            lastLine = text
            lyricView?.text = text
        }
        if (!attached) {
            val view = container ?: return
            val params = layoutParams ?: return
            runCatching {
                windowManager.addView(view, params)
                attached = true
            }
        }
    }

    fun hide() {
        lastLine = null
        if (!attached) return
        val view = container ?: return
        runCatching {
            windowManager.removeViewImmediate(view)
        }
        attached = false
    }

    fun dismiss() {
        hide()
        container = null
        lyricView = null
        layoutParams = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureView() {
        if (container != null) return

        val padH = (16 * density).toInt()
        val padV = (10 * density).toInt()
        val radius = 24f * density
        val maxWidth = (context.resources.displayMetrics.widthPixels * 0.88f).toInt()

        val pillBackground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.argb(214, 18, 18, 22))
            setStroke((1 * density).toInt().coerceAtLeast(1), Color.argb(56, 255, 255, 255))
        }

        val textView = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(0, 0, (10 * density).toInt(), 0)
        }

        val closeView = TextView(context).apply {
            text = "✕"
            setTextColor(Color.argb(190, 255, 255, 255))
            textSize = 13f
            gravity = Gravity.CENTER
            val closePad = (6 * density).toInt()
            setPadding(closePad, closePad, closePad, closePad)
            setOnClickListener {
                AppSettings.setFloatingLyrics(false)
                hide()
            }
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBackground
            setPadding(padH, padV, (10 * density).toInt(), padV)
            elevation = 10f * density
            addView(
                textView,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            addView(
                closeView,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            maxWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (96 * density).toInt()
        }

        var startY = 0
        var touchStartY = 0f
        var dragging = false

        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = params.y
                    touchStartY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - touchStartY
                    if (!dragging && abs(dy) > touchSlop) {
                        dragging = true
                    }
                    if (dragging) {
                        val maxY = (context.resources.displayMetrics.heightPixels - (80 * density)).toInt()
                        params.y = (startY + dy.toInt()).coerceIn((24 * density).toInt(), maxY.coerceAtLeast(100))
                        if (attached) {
                            runCatching { windowManager.updateViewLayout(root, params) }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        val launchIntent = Intent(context, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        runCatching { context.startActivity(launchIntent) }
                    }
                    true
                }
                else -> false
            }
        }

        container = root
        lyricView = textView
        layoutParams = params
    }
}
