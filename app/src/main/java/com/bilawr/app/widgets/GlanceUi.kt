package com.bilawr.app.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.layout.height
import androidx.compose.ui.unit.dp
import com.bilawr.app.MainActivity
import com.bilawr.app.core.WidgetDesign
import android.util.LruCache
import kotlin.math.max

/**
 * أدوات عرض الودجت داخل Glance:
 * خلفية زجاجية كصورة (تعمل على كل إصدارات أندرويد) + نصوص كصور بالخط الحر.
 */
object GlanceUi {

    private val bgCache = object : LruCache<String, Bitmap>(24) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount / 1024
    }

    /** خلفية البطاقة الزجاجية: تدرّج + لمعة + حدّ + نمط اختياري. */
    fun cardBackground(context: Context, design: WidgetDesign, widthPx: Int, heightPx: Int): Bitmap {
        val w = max(24, widthPx)
        val h = max(24, heightPx)
        val key = "${design.encode()}|$w|$h"
        bgCache.get(key)?.let { return it }
        val density = context.resources.displayMetrics.density
        val radiusPx = if (design.circle) minOf(w, h) / 2f else design.cornerRadius * density

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = design.cardColor.toInt() }

        val shape = Path().apply {
            if (design.circle) addCircle(w / 2f, h / 2f, minOf(w, h) / 2f, Path.Direction.CW)
            else addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW)
        }
        canvas.drawPath(shape, card)

        // لمعة زجاجية علوية
        if (design.bgMode != com.bilawr.app.core.BgMode.SOLID) {
            val topAlpha = (design.glassAlpha * 0.55f * 255).toInt().coerceIn(0, 255)
            val sheen = android.graphics.LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                (topAlpha shl 24) or 0x00FFFFFF,
                0x00FFFFFF,
                android.graphics.Shader.TileMode.CLAMP
            )
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = sheen }
            canvas.drawPath(shape, sheenPaint)
        }

        // نمط أرابيسك
        if (design.bgMode == com.bilawr.app.core.BgMode.PATTERN) {
            val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = design.accent.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 2f * density
            }
            val cx = w / 2f; val cy = h / 2f
            val r = minOf(w, h) * 0.30f
            accent.alpha = 51
            canvas.drawRect(cx - r, cy - r, cx + r, cy + r, accent)
            canvas.save()
            canvas.rotate(45f, cx, cy)
            canvas.drawRect(cx - r, cy - r, cx + r, cy + r, accent)
            canvas.restore()
            accent.alpha = 33
            canvas.drawCircle(cx, cy, r * 1.18f, accent)
        }

        // الحدّ اللامع
        if (design.borderGlow > 0.01f) {
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = design.accent.toInt()
                alpha = (design.borderGlow * 217).toInt().coerceIn(0, 255)
                style = Paint.Style.STROKE
                strokeWidth = (1.5f * density).coerceAtLeast(1.5f)
            }
            if (design.circle) canvas.drawCircle(w / 2f, h / 2f, minOf(w, h) / 2f - border.strokeWidth / 2f, border)
            else canvas.drawRoundRect(
                RectF(border.strokeWidth / 2f, border.strokeWidth / 2f, w - border.strokeWidth / 2f, h - border.strokeWidth / 2f),
                radiusPx, radiusPx, border
            )
        }

        bgCache.put(key, bitmap)
        return bitmap
    }
}

/** نص داخل الودجت — يُرسم Bitmap بالخط المختار وحجمه يحسب من الكثافة. */
@androidx.compose.runtime.Composable
fun GText(
    text: String,
    design: WidgetDesign,
    sizeSp: Float,
    color: Long,
    maxWidthDp: Float? = null,
    maxLines: Int = Int.MAX_VALUE,
    modifier: GlanceModifier = GlanceModifier
) {
    val context = LocalContext.current
    val metrics = context.resources.displayMetrics
    val density = metrics.density
    val sizePx = sizeSp * metrics.scaledDensity
    val maxW = maxWidthDp ?: (LocalSize.current.width.value - 16f)
    val maxWPx = (maxW * density).toInt().coerceAtLeast(24)
    val bmp = TextBitmap.get(context, text, design, sizePx, color, maxWPx, maxLines)
    Image(
        provider = ImageProvider(bmp),
        contentDescription = text,
        modifier = modifier.width((bmp.width / density).dp).height((bmp.height / density).dp)
    )
}

/** بطاقة الودجت: خلفية زجاجية + محتوى في المنتصف + نقر يفتح التطبيق. */
@androidx.compose.runtime.Composable
fun GlanceCardBox(
    design: WidgetDesign,
    modifier: GlanceModifier = GlanceModifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @androidx.compose.runtime.Composable () -> Unit
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val density = context.resources.displayMetrics.density
    val wPx = (size.width.value * density).toInt()
    val hPx = (size.height.value * density).toInt()
    Box(modifier = modifier.fillMaxSize(), contentAlignment = contentAlignment) {
        Image(
            provider = ImageProvider(GlanceUi.cardBackground(context, design, wPx, hPx)),
            contentDescription = null,
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .clickable(actionStartActivity<MainActivity>())
        )
        content()
    }
}
