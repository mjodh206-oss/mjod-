package com.bilawr.app.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bilawr.app.core.BgMode
import com.bilawr.app.core.WidgetDesign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** شكل الودجت حسب التصميم. */
fun widgetShape(design: WidgetDesign) =
    if (design.circle) CircleShape else RoundedCornerShape(design.cornerRadius.dp)

/** حمولة صورة الخلفية من المعرض (عند اختيار «صورة»). */
@Composable
fun rememberImageBitmap(uri: String?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri) {
        if (uri.isNullOrEmpty()) {
            bitmap = null
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                    BitmapFactory.decodeStream(it)
                }?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bitmap
}

/**
 * البطاقة الزجاجية — أساس مظهر الودجت في التطبيق:
 * شفافية + تدرّج + حدّ لامع + ظل ناعم (بديل الBlur على أندرويد،
 * ويُنفَّذ «الزجاج المتقدم» بصورة ضبابية عند الحاجة).
 */
@Composable
fun GlassCard(
    design: WidgetDesign,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = widgetShape(design)
    val cardColor = Color(design.cardColor)
    val accent = Color(design.accent)
    val image = if (design.bgMode == BgMode.IMAGE) rememberImageBitmap(design.bgImageUri) else null

    Box(
        modifier = modifier
            .shadow(
                if (design.shadow) 16.dp else 0.dp,
                shape,
                clip = false,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(shape)
            .then(
                if (design.bgMode == BgMode.SOLID) Modifier.background(cardColor)
                else Modifier.background(
                    Brush.verticalGradient(
                        listOf(
                            cardColor.copy(alpha = (cardColor.alpha + design.glassAlpha * 0.35f).coerceAtMost(1f)),
                            cardColor.copy(alpha = (cardColor.alpha * 0.82f).coerceAtMost(1f))
                        )
                    )
                )
            )
    ) {
        // الطبقة الزجاجية: لمعة علوية بيضاء خفيفة
        if (design.bgMode != BgMode.SOLID) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = design.glassAlpha * 0.55f),
                                Color.White.copy(alpha = design.glassAlpha * 0.10f),
                                Color.Transparent
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(0f, 10_000f)
                        )
                    )
            )
        }

        // صورة من المعرض
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.85f)
            )
        }

        // نمط زخرفي سوري (نجمة أرابيسك)
        if (design.bgMode == BgMode.PATTERN) {
            Canvas(Modifier.matchParentSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = minOf(size.width, size.height) * 0.30f
                val stroke = Stroke(width = 2f)
                drawRect(
                    color = accent.copy(alpha = 0.20f),
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2, r * 2),
                    style = stroke
                )
                rotate(45f, pivot = c) {
                    drawRect(
                        color = accent.copy(alpha = 0.16f),
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2, r * 2),
                        style = stroke
                    )
                }
                drawCircle(
                    color = accent.copy(alpha = 0.12f),
                    radius = r * 1.18f,
                    center = c,
                    style = Stroke(width = 2f)
                )
            }
        }

        // الحدّ اللامع
        if (design.borderGlow > 0.01f) {
            Box(
                Modifier
                    .matchParentSize()
                    .border(
                        width = 1.dp,
                        color = accent.copy(alpha = (design.borderGlow * 0.85f).coerceIn(0f, 1f)),
                        shape = shape
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
