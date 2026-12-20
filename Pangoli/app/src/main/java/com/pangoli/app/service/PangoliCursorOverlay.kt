package com.pangoli.app.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.PathInterpolator
import com.pangoli.app.R
import com.pangoli.app.data.PangoliPrefs
import com.pangoli.app.data.ThemeAccents
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class PangoliCursorOverlay(private val context: Context) {

    private var windowManager: WindowManager? = null
    private var cursorView: CursorPointerView? = null
    private var params: WindowManager.LayoutParams? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val tweenInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    private var currentX = 360f
    private var currentY = 800f

    private fun playClickSound() {
        Thread {
            runCatching {
                val sr = 22050
                val count = (sr * 0.032).toInt()
                val pcm = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toDouble() / sr
                    val env = exp(-t * 160.0)
                    val s = 0.65 * sin(2.0 * PI * 1180.0 * t) + 0.35 * sin(2.0 * PI * 2400.0 * t)
                    pcm[i] = (14000.0 * env * s).toInt().coerceIn(-32767, 32767).toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sr)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(55)
                track.release()
            }
        }.start()
    }

    fun showIdle() {
        if (!Settings.canDrawOverlays(context)) return
        val prefs = PangoliPrefs(context)
        if (!prefs.showCursorEnabled) return
        val accentInt = ThemeAccents.byId(prefs.accentColorId).hex.toInt()
        mainHandler.post {
            ensureOverlay(accentInt)
            cursorView?.visibility = View.VISIBLE
        }
    }

    fun showAndMoveTo(targetX: Int, targetY: Int, isClick: Boolean = true) {
        if (!Settings.canDrawOverlays(context)) return
        val prefs = PangoliPrefs(context)
        if (!prefs.showCursorEnabled) return

        val accentInt = ThemeAccents.byId(prefs.accentColorId).hex.toInt()

        mainHandler.post {
            ensureOverlay(accentInt)
            val lp = params ?: return@post
            val wm = windowManager ?: return@post
            val view = cursorView ?: return@post
            view.setAccentColor(accentInt)
            view.setClicking(false)
            view.visibility = View.VISIBLE

            val startX = currentX
            val startY = currentY
            val endX = targetX.toFloat()
            val endY = targetY.toFloat()

            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 340L
                interpolator = tweenInterpolator
                addUpdateListener { anim ->
                    val t = anim.animatedValue as Float
                    currentX = startX + (endX - startX) * t
                    currentY = startY + (endY - startY) * t
                    lp.x = (currentX - view.pivotOffset).toInt()
                    lp.y = (currentY - view.pivotOffset).toInt()
                    runCatching { wm.updateViewLayout(view, lp) }
                }
                start()
            }

            if (isClick) {
                mainHandler.postDelayed({
                    playClickSound()
                    view.setClicking(true)
                    view.triggerRipple()
                }, 320L)
                mainHandler.postDelayed({
                    view.setClicking(false)
                }, 740L)
            }
        }
    }

    fun hide() {
        mainHandler.post {
            cursorView?.let { v ->
                runCatching { windowManager?.removeView(v) }
            }
            cursorView = null
        }
    }

    private fun ensureOverlay(accentInt: Int) {
        if (cursorView != null) return
        windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = context.resources.displayMetrics.density
        val sizePx = (64 * density).toInt()

        val view = CursorPointerView(context, accentInt, density)
        val lp = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (currentX - view.pivotOffset).toInt()
            y = (currentY - view.pivotOffset).toInt()
        }
        runCatching {
            windowManager?.addView(view, lp)
            cursorView = view
            params = lp
        }
    }

    private class CursorPointerView(
        context: Context,
        accentInt: Int,
        private val density: Float
    ) : View(context) {

        val pivotOffset = 14f * density
        private var rippleProgress = 0f
        private var isClicking = false

        private val arrowBmp: Bitmap? = BitmapFactory.decodeResource(context.resources, R.drawable.cursor_arrow)
        private val handBmp: Bitmap? = BitmapFactory.decodeResource(context.resources, R.drawable.cursor_hand)
        private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)

        private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
        }

        fun setAccentColor(colorInt: Int) {
            ripplePaint.color = colorInt
        }

        fun setClicking(clicking: Boolean) {
            isClicking = clicking
            invalidate()
        }

        fun triggerRipple() {
            ValueAnimator.ofFloat(0.1f, 1f).apply {
                duration = 380L
                addUpdateListener {
                    rippleProgress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (rippleProgress in 0.05f..0.98f) {
                ripplePaint.alpha = ((1f - rippleProgress) * 230).toInt()
                canvas.drawCircle(pivotOffset, pivotOffset, rippleProgress * 22f * density, ripplePaint)
            }

            val bmp = if (isClicking) handBmp else arrowBmp
            if (bmp != null) {
                val drawW = (28 * density).toInt()
                val drawH = (bmp.height * drawW / bmp.width.coerceAtLeast(1))
                val left = (pivotOffset - 4f * density).toInt()
                val top = (pivotOffset - 2f * density).toInt()
                canvas.drawBitmap(bmp, null, Rect(left, top, left + drawW, top + drawH), bmpPaint)
            }
        }
    }
}
