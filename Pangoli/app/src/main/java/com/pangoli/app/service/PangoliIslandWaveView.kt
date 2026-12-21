package com.pangoli.app.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Opensky-derived 2-layer smooth mountain-ridge voice waveform.
 * Stays flat when silent and rises smoothly only with real microphone energy.
 */
class PangoliIslandWaveView(
    context: Context,
    private var accentColor: Int
) : View(context) {

    private var targetLevel = 0f
    private var smoothLevel = 0f
    private var active = false
    private var startTimeMs = System.currentTimeMillis()
    private val backPath = Path()
    private val frontPath = Path()

    private val backPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(95, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
    }
    private val frontPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(242, 255, 255, 255)
    }

    fun setAccentColor(color: Int) {
        accentColor = color
        backPaint.color = Color.argb(95, Color.red(color), Color.green(color), Color.blue(color))
        invalidate()
    }

    fun setListening(isListening: Boolean) {
        active = isListening
        if (!isListening) {
            targetLevel = 0f
            smoothLevel = 0f
        } else {
            startTimeMs = System.currentTimeMillis()
        }
        invalidate()
    }

    fun setLevel(level: Float) {
        targetLevel = level.coerceIn(0f, 1f)
        if (active) postInvalidateOnAnimation()
    }

    private fun hash(n: Float): Float {
        val s = sin(n * 127.1f) * 43758.5453f
        return s - floor(s)
    }

    private fun noise(x: Float): Float {
        val i = floor(x)
        val f = x - i
        val u = f * f * (3f - 2f * f)
        return hash(i) * (1f - u) + hash(i + 1f) * u
    }

    private fun ridge(x: Float, seed: Float): Float {
        var value = 0f
        var size = 0.56f
        var rate = 1f
        repeat(5) { octave ->
            value += size * (1f - abs(2f * noise(x * rate + seed + octave * 17f) - 1f))
            size *= 0.46f
            rate *= 2.07f
        }
        return value
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        smoothLevel += (targetLevel - smoothLevel) * 0.24f
        val time = (System.currentTimeMillis() - startTimeMs) / 900f
        val base = h - 2f

        drawLayer(canvas, backPath, backPaint, w, h, base, time / 1.7f, 20.3f, 1.12f)
        drawLayer(canvas, frontPath, frontPaint, w, h, base, time, 14f, 0.85f)

        if (active) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawLayer(
        canvas: Canvas,
        path: Path,
        paint: Paint,
        w: Float,
        h: Float,
        base: Float,
        t: Float,
        seed: Float,
        stretch: Float
    ) {
        path.reset()
        path.moveTo(0f, base)
        val step = 6f
        var x = 0f
        while (x <= w) {
            val edge = sin((PI * x / w).toDouble()).toFloat()
            val amp = if (active && smoothLevel > 0.03f) {
                val peak = ridge((x / w) * 4.5f + t, seed)
                edge * (2f + peak * (4f + smoothLevel * 19f) * (h / 26f)) * stretch
            } else {
                edge * 1.6f * (h / 26f)
            }
            path.lineTo(x, base - amp)
            x += step
        }
        path.lineTo(w, base)
        path.close()
        canvas.drawPath(path, paint)
    }
}
