package com.bilawr.app.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import com.bilawr.app.core.WidgetDesign
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * رسمات الودجت غير النصية (الساعة التناظرية، الأشرطة، الحلقة)
 * كصور Bitmap — لأن Glance لا يوفّر Canvas.
 */
object Bitmaps {

    private val cache = object : LruCache<String, Bitmap>(48) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount / 1024
    }

    /** وجه ساعة تناظرية: علامات + عقارب (تُحدَّث كل دقيقة). */
    fun clockFace(context: Context, design: WidgetDesign, widthPx: Int, heightPx: Int, hour: Int, minute: Int, second: Int, withSeconds: Boolean): Bitmap {
        val w = widthPx.coerceAtLeast(48)
        val h = heightPx.coerceAtLeast(48)
        val key = "face|${design.id}|$w|$h|$hour|$minute|$second|$withSeconds"
        cache.get(key)?.let { return it }

        val density = context.resources.displayMetrics.density
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = w / 2f
        val cy = h / 2f
        val r = min(w, h) / 2f - 4f * density

        val tickGold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = design.accent.toInt() }
        val tickFg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = design.fg.toInt(); alpha = 140 }

        for (i in 0 until 12) {
            val a = Math.toRadians((i * 30 - 90).toDouble())
            val outerX = cx + r * 0.94f * cos(a).toFloat()
            val outerY = cy + r * 0.94f * sin(a).toFloat()
            val innerR = if (i % 3 == 0) 0.80f else 0.87f
            val innerX = cx + r * innerR * cos(a).toFloat()
            val innerY = cy + r * innerR * sin(a).toFloat()
            val paint = if (i % 3 == 0) tickGold else tickFg
            paint.strokeWidth = if (i % 3 == 0) r * 0.045f else r * 0.022f
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(innerX, innerY, outerX, outerY, paint)
        }

        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = design.fg.toInt()
            strokeCap = Paint.Cap.ROUND
        }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = design.accent.toInt()
            strokeCap = Paint.Cap.ROUND
        }

        fun hand(angleDeg: Float, len: Float, paint: Paint, width: Float) {
            val a = Math.toRadians((angleDeg - 90).toDouble())
            paint.strokeWidth = width
            canvas.drawLine(
                cx, cy,
                cx + len * cos(a).toFloat(),
                cy + len * sin(a).toFloat(),
                paint
            )
        }
        val minuteF = minute + second / 60f
        val hourF = (hour % 12) + minuteF / 60f
        hand(hourF * 30f, r * 0.48f, fgPaint, r * 0.055f)
        hand(minuteF * 6f, r * 0.72f, fgPaint, r * 0.040f)
        if (withSeconds) hand(second * 6f, r * 0.80f, goldPaint, r * 0.018f)

        goldPaint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, r * 0.055f, goldPaint)
        fgPaint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, r * 0.022f, fgPaint)

        cache.put(key, bmp)
        return bmp
    }

    /** شريط تقدّم بزوايا دائرية. */
    fun progressBar(context: Context, fraction: Float, widthPx: Int, heightPx: Int, color: Long, trackColor: Long): Bitmap {
        val w = widthPx.coerceAtLeast(8)
        val h = heightPx.coerceAtLeast(4)
        val key = "bar|$w|$h|$fraction|$color|$trackColor"
        cache.get(key)?.let { return it }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = trackColor.toInt()
            style = Paint.Style.FILL
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toInt()
            style = Paint.Style.FILL
        }
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        canvas.drawRoundRect(rect, h / 2f, h / 2f, track)
        val fw = (w * fraction.coerceIn(0f, 1f))
        if (fw > 1f) canvas.drawRoundRect(RectF(0f, 0f, fw, h.toFloat()), h / 2f, h / 2f, fill)
        cache.put(key, bmp)
        return bmp
    }

    /** حلقة البطارية. */
    fun batteryRing(context: Context, percent: Int, widthPx: Int, heightPx: Int, color: Long, trackColor: Long): Bitmap {
        val w = widthPx.coerceAtLeast(48)
        val h = heightPx.coerceAtLeast(48)
        val key = "ring|$w|$h|$percent|$color"
        cache.get(key)?.let { return it }
        val density = context.resources.displayMetrics.density
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = 7f * density
        val pad = stroke + 2f * density
        val rect = RectF(pad, pad, w - pad, h - pad)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = trackColor.toInt()
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = stroke
        }
        val fill = Paint(track).apply { this.color = color.toInt() }
        canvas.drawArc(rect, 135f, 270f, false, track)
        canvas.drawArc(rect, 135f, 270f * percent.coerceIn(0, 100) / 100f, false, fill)
        cache.put(key, bmp)
        return bmp
    }
}
