package com.closeallapps

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.WindowManager

/**
 * A calm full-screen cover (a soft green tick) shown while Recents is being cleared,
 * so you don't see the apps slide past. It ignores touches, so the swipes still
 * reach Recents underneath, and it always removes itself after a few seconds.
 */
class CalmCover(private val context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null

    fun show() {
        if (view != null) return
        val dark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val v = TickView(context, dark)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        try {
            wm.addView(v, params)
            view = v
            // Never let it stay on screen, whatever happens.
            handler.postDelayed({ hide() }, SAFETY_TIMEOUT_MS)
        } catch (e: Exception) {
            Log.w("CloseAll", "couldn't show the cover", e)
        }
    }

    fun hide(afterMs: Long = 0) {
        handler.removeCallbacksAndMessages(null)
        if (afterMs > 0) {
            handler.postDelayed({ hide() }, afterMs)
            return
        }
        val v = view ?: return
        view = null
        try {
            wm.removeView(v)
        } catch (e: Exception) {
            Log.w("CloseAll", "couldn't remove the cover", e)
        }
    }

    companion object {
        const val SAFETY_TIMEOUT_MS = 14_000L
    }

    private class TickView(context: Context, dark: Boolean) : View(context) {
        private val bg = if (dark) Color.rgb(16, 26, 20) else Color.rgb(242, 249, 244)
        private val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(76, 175, 125)
        }
        private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val path = Path()

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(bg)
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) * 0.16f
            canvas.drawCircle(cx, cy, r, circle)
            tick.strokeWidth = r * 0.16f
            path.reset()
            path.moveTo(cx - r * 0.45f, cy + r * 0.02f)
            path.lineTo(cx - r * 0.12f, cy + r * 0.34f)
            path.lineTo(cx + r * 0.48f, cy - r * 0.30f)
            canvas.drawPath(path, tick)
        }
    }
}
