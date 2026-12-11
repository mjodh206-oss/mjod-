package com.bilawr.app.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import com.bilawr.app.R
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.ui.theme.Calligraphy
import kotlin.math.ceil
import kotlin.math.max

/**
 * نصوص الودجت بالخط الحر تُرسم كصورة (Bitmap) بالخط المختار،
 * وتُخزَّن مؤقتاً (Cache) لتوفير البطارية — كما في المتطلبات التقنية.
 */
object TextBitmap {

    private val cache = object : LruCache<String, Bitmap>(96) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount / 1024
    }

    fun fontResFor(style: Calligraphy, bold: Boolean): Int = when (style) {
        Calligraphy.RUQAA -> if (bold) R.font.aref_ruqaa_bold else R.font.aref_ruqaa_regular
        Calligraphy.KUFI -> R.font.reem_kufi
        Calligraphy.NASKH, Calligraphy.THULTH, Calligraphy.DIYWANI ->
            if (bold) R.font.amiri_bold else R.font.amiri_regular
        Calligraphy.FARSI -> R.font.nastaliq_urdu
        Calligraphy.TAJAWAL -> if (bold) R.font.tajawal_bold else R.font.tajawal_regular
        Calligraphy.PLEX -> if (bold) R.font.plex_arabic_semibold else R.font.plex_arabic
    }

    /**
     * @param sizePx حجم الخط بالبكسل (يُحسب من الـ sp × كثافة الشاشة)
     * @param maxWidthPx أقصى عرض للسطر (يُلتفّ داخله)
     */
    fun get(
        context: Context,
        text: String,
        design: WidgetDesign,
        sizePx: Float,
        color: Long,
        maxWidthPx: Int,
        maxLines: Int = Int.MAX_VALUE
    ): Bitmap {
        val fontRes = fontResFor(design.style, design.bold)
        val letterSpacingEm = (design.letterSpacing + if (design.kashida) 1.5f else 0f) /
            (sizePx / context.resources.displayMetrics.scaledDensity).coerceAtLeast(1f)
        val key = "$text|$fontRes|$sizePx|${color}|$maxWidthPx|$maxLines|${design.letterSpacing}|${design.kashida}"
        cache.get(key)?.let { return it }
        val bmp = render(context, text, fontRes, sizePx, color, maxWidthPx, maxLines, letterSpacingEm)
        cache.put(key, bmp)
        return bmp
    }

    private fun render(
        context: Context,
        text: String,
        fontRes: Int,
        sizePx: Float,
        color: Long,
        maxWidthPx: Int,
        maxLines: Int,
        letterSpacingEm: Float
    ): Bitmap {
        val safeWidth = max(24, maxWidthPx)
        if (text.isEmpty()) {
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }
        val typeface = ResourcesCompat.getFont(context, fontRes)
            ?: android.graphics.Typeface.DEFAULT
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = sizePx
            this.color = color.toInt()
            letterSpacing = letterSpacingEm
        }
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.32f)
            .setIncludePad(false)
        if (maxLines != Int.MAX_VALUE) {
            builder.setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
        }
        val layout = builder.build()

        var maxWidth = 0f
        for (i in 0 until layout.lineCount) maxWidth = max(maxWidth, layout.getLineWidth(i))
        val outWidth = ceil(maxWidth.toDouble()).toInt().coerceIn(1, safeWidth)
        val outHeight = layout.height.coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // الأسطر موسّطة داخل safeWidth؛ نزحزحها لتناسب العرض الفعلي للرسمة
        canvas.translate(-(safeWidth - outWidth) / 2f, 0f)
        layout.draw(canvas)
        return bitmap
    }
}
