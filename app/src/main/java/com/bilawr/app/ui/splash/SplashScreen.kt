package com.bilawr.app.ui.splash

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bilawr.app.ui.theme.BilawrColors
import com.bilawr.app.ui.theme.calligraphyFontFamily
import com.bilawr.app.ui.theme.Calligraphy
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private data class Particle(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float)

/**
 * الافتتاحية — أهم شاشة بالتطبيق:
 * غبار ذهبي + زخرفة أرابيسك تُرسم خطّاً خطّاً + بلّورة زجاجية بشعاع ضوء
 * + «بلّور» بخط حر + الوصفة والتنفيذ، ثم تلاشي هادئ. بدون فيديو — رسوم Canvas.
 */
@Composable
fun SplashScreen(
    full: Boolean,
    haptic: Boolean,
    sound: Boolean,
    onFinished: () -> Unit,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    val startAt = remember { System.currentTimeMillis() }
    var vibrated by remember { mutableStateOf(false) }
    var sounded by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    // نبضة 60fps لقياس الزمن
    val elapsed by produceState(initialValue = 0L) {
        while (true) {
            value = System.currentTimeMillis() - startAt
            kotlinx.coroutines.delay(16)
        }
    }

    val duration = if (full) 3500L else 1500L
    val t = if (full) elapsed else elapsed // المسار المختصر أدناه

    // تقدّم المراحل (ملّي ثانية)
    val starP: Float
    val orbP: Float
    val logoP: Float
    val taglineP: Float
    val creditP: Float
    val outroP: Float
    if (full) {
        starP = ((t - 300) / 700f).coerceIn(0f, 1f)
        orbP = ((t - 1000) / 500f).coerceIn(0f, 1f)
        logoP = ((t - 1150) / 450f).coerceIn(0f, 1f)
        taglineP = ((t - 1800) / 450f).coerceIn(0f, 1f)
        creditP = ((t - 2400) / 450f).coerceIn(0f, 1f)
        outroP = ((t - 3000) / 500f).coerceIn(0f, 1f)
    } else {
        starP = ((t - 60) / 400f).coerceIn(0f, 1f)
        orbP = ((t - 300) / 350f).coerceIn(0f, 1f)
        logoP = ((t - 350) / 350f).coerceIn(0f, 1f)
        taglineP = ((t - 650) / 350f).coerceIn(0f, 1f)
        creditP = ((t - 900) / 350f).coerceIn(0f, 1f)
        outroP = ((t - 1250) / 250f).coerceIn(0f, 1f)
    }

    LaunchedEffect(elapsed) {
        if (!finished && elapsed >= duration) {
            finished = true
            onFinished()
        }
        if (haptic && !vibrated && elapsed >= if (full) 1300L else 500L) {
            vibrated = true
            runCatching {
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= 26) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(28, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(28)
                }
            }
        }
        if (sound && !sounded && elapsed >= if (full) 1350L else 550L) {
            sounded = true
            GlassChime.play()
        }
    }

    // جسيمات غبار ذهبي
    val particles = remember {
        List(26) {
            val rnd = Random(it * 7919 + 13)
            Particle(
                x = rnd.nextFloat(),
                y = rnd.nextFloat(),
                speed = 0.00002f + rnd.nextFloat() * 0.000045f,
                size = 1.2f + rnd.nextFloat() * 2.6f,
                phase = rnd.nextFloat() * 6.28f
            )
        }
    }
    val shimmer by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
        label = "shimmer"
    )

    val ivory = Color(BilawrColors.IvoryLong)
    val gold = Color(BilawrColors.GoldLong)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(BilawrColors.InkLong))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onSkip() }
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val minDim = min(w, h)
        val cx = w / 2f
        val cy = h * 0.42f
        val logoShift = -h * 0.10f * outroP

        // ── الرسم: جسيمات + زخرفة + بلّورة + شعاع ──
        Canvas(Modifier.fillMaxSize()) {
            // غبار ذهبي
            particles.forEach { p ->
                val y = ((p.y - elapsed * p.speed) % 1f + 1f) % 1f
                val pulse = (sin(elapsed / 700.0 + p.phase).toFloat() + 1f) / 2f
                drawCircle(
                    color = gold.copy(alpha = (0.10f + pulse * 0.35f) * (1f - outroP * 0.85f)),
                    radius = p.size,
                    center = Offset(p.x * w + sin(elapsed / 1300.0 + p.phase).toFloat() * 14f, y * h)
                )
            }

            translate(0f, logoShift) {
                // زخرفة أرابيسك تُرسم خطّاً خطّاً (نجمة دمشقية + دائرة)
                if (starP > 0f) {
                    val r = minDim * 0.21f
                    val starStroke = gold.copy(alpha = 0.85f * (1f - outroP))
                    val sw = minDim * 0.006f
                    strokePartial(
                        listOf(Offset(cx - r, cy - r), Offset(cx + r, cy - r), Offset(cx + r, cy + r), Offset(cx - r, cy + r), Offset(cx - r, cy - r)),
                        starP, starStroke, sw
                    )
                    strokePartial(
                        listOf(Offset(cx, cy - r * 1.32f), Offset(cx + r * 1.32f, cy), Offset(cx, cy + r * 1.32f), Offset(cx - r * 1.32f, cy), Offset(cx, cy - r * 1.32f)),
                        starP, starStroke, sw
                    )
                    // دائرة البلّورة تُرسم تدريجياً مع النجمة
                    if (starP > 0.4f) {
                        val rr = minDim * 0.155f
                        val cp = ((starP - 0.4f) / 0.6f).coerceIn(0f, 1f)
                        val circ = (0..40).map { i ->
                            val a = i * 2f * kotlin.math.PI.toFloat() / 40f
                            Offset(cx + rr * kotlin.math.cos(a), cy + rr * kotlin.math.sin(a))
                        }
                        strokePartial(circ, cp, gold.copy(alpha = 0.9f * (1f - outroP)), minDim * 0.006f)
                    }
                }

                // البلّورة الزجاجية + الشعاع المار
                if (orbP > 0f) {
                    val rr = minDim * 0.155f
                    val alpha = orbP * (1f - outroP)
                    clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(cx - rr, cy - rr, cx + rr, cy + rr)) }) {
                        // لمعة علوية
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.White.copy(alpha = 0.22f * alpha), Color.Transparent),
                                start = Offset(cx - rr, cy - rr),
                                end = Offset(cx + rr, cy + rr)
                            )
                        )
                        // شعاع ضوء يمرّ من اليسار لليمين
                        val shineX = cx - rr * 2.2f + (rr * 4.4f) * shimmer
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.38f * alpha),
                                    Color.Transparent
                                ),
                                start = Offset(shineX - rr * 0.7f, cy - rr),
                                end = Offset(shineX + rr * 0.7f, cy + rr)
                            )
                        )
                    }
                    drawCircle(
                        color = gold.copy(alpha = 0.95f * alpha),
                        radius = rr,
                        center = Offset(cx, cy),
                        style = Stroke(width = minDim * 0.007f)
                    )
                }
            }
        }

        // ── النصوص ──
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height((h * 0.30f).dp / 1f * 0.001f)) // تخطيط مرن
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = (minDim * 0.40f).dp)) {
                    // «بلّور» بخط حر
                    Text(
                        text = "بلّور",
                        style = TextStyle(
                            fontFamily = calligraphyFontFamily(Calligraphy.RUQAA),
                            fontWeight = FontWeight.Bold,
                            fontSize = (minDim * 0.145f).sp,
                            color = ivory.copy(alpha = logoP * (1f - outroP)),
                            textAlign = TextAlign.Center,
                        )
                    )
                    Spacer(Modifier.height((minDim * 0.035f).dp))
                    // «ودجتس بروح الشام» بتدرّج ذهبي-عاجي
                    if (taglineP > 0f) {
                        Text(
                            text = gradientAnnotated("ودجتس بروح الشام", gold, ivory, taglineP * (1f - outroP)),
                            style = TextStyle(
                                fontFamily = calligraphyFontFamily(Calligraphy.NASKH),
                                fontSize = (minDim * 0.052f).sp,
                                textAlign = TextAlign.Center
                            )
                        )
                    }
                    Spacer(Modifier.height((minDim * 0.055f).dp))
                    // التنفيذ والتطوير + خط ذهبي
                    if (creditP > 0f) {
                        Text(
                            text = "تنفيذ وتطوير: أمجد حبيب",
                            style = TextStyle(
                                fontFamily = calligraphyFontFamily(Calligraphy.TAJAWAL),
                                fontWeight = FontWeight.Medium,
                                fontSize = (minDim * 0.036f).sp,
                                color = ivory.copy(alpha = 0.92f * creditP * (1f - outroP)),
                                textAlign = TextAlign.Center
                            )
                        )
                        Spacer(Modifier.height((minDim * 0.022f).dp))
                        Canvas(Modifier.size(width = (minDim * 0.34f).dp, height = 2.dp)) {
                            drawLine(
                                color = gold.copy(alpha = creditP * (1f - outroP)),
                                start = Offset(0f, 1f),
                                end = Offset(size.width * creditP, 1f),
                                strokeWidth = 2f
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        // تلميح التخطي
        Text(
            "تخطي",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(20.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onSkip() },
            style = TextStyle(
                color = ivory.copy(alpha = 0.45f),
                fontSize = 13.sp,
                fontFamily = calligraphyFontFamily(Calligraphy.TAJAWAL)
            )
        )

        // تلاشي خروج
        if (outroP > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(BilawrColors.InkLong).copy(alpha = outroP * 0.96f))
            )
        }
    }
}

/** تدرّج لوني حرفياً عبر النص (بدون تبعيات إضافية). */
private fun gradientAnnotated(text: String, start: Color, mid: Color, alpha: Float): androidx.compose.ui.text.AnnotatedString =
    buildAnnotatedString {
        val n = text.length
        for ((i, ch) in text.withIndex()) {
            val f = if (n <= 1) 0.5f else i / (n - 1f)
            val color = if (f < 0.5f) {
                lerpColor(start, mid, f * 2f)
            } else {
                lerpColor(mid, start, (f - 0.5f) * 2f)
            }
            withStyle(SpanStyle(color = color.copy(alpha = alpha))) { append(ch) }
        }
    }

private fun lerpColor(a: Color, b: Color, f: Float): Color = Color(
    red = a.red + (b.red - a.red) * f,
    green = a.green + (b.green - a.green) * f,
    blue = a.blue + (b.blue - a.blue) * f
)

/** نغمة زجاج قصيرة (< ثانية) — معطّلة افتراضياً. */
private fun DrawScope.strokePartial(points: List<Offset>, progress: Float, color: Color, width: Float) {
    if (progress <= 0f || points.size < 2) return
    val lens = FloatArray(points.size - 1) { i -> (points[i + 1] - points[i]).getDistance() }
    val total = lens.sum().coerceAtLeast(0.001f)
    val target = total * progress.coerceIn(0f, 1f)
    var acc = 0f
    for (i in lens.indices) {
        val l = lens[i]
        if (acc + l <= target) {
            drawLine(color, points[i], points[i + 1], strokeWidth = width)
        } else {
            val f = ((target - acc) / l).coerceIn(0f, 1f)
            drawLine(color, points[i], points[i] + (points[i + 1] - points[i]) * f, strokeWidth = width)
            return
        }
        acc += l
    }
}

object GlassChime {
    fun play() {
        runCatching {
            val sampleRate = 22050
            val durationMs = 620
            val samples = sampleRate * durationMs / 1000
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(samples * 2)
                .build()
            val buffer = ShortArray(samples)
            for (i in 0 until samples) {
                val time = i / sampleRate.toFloat()
                val env = (1f - time / (durationMs / 1000f)).coerceIn(0f, 1f)
                val freq = 1180f + 420f * (time / 0.25f).coerceAtMost(1f)
                val value = sin(2.0 * Math.PI * freq * time).toFloat()
                // نغمة زجاجية: أساسية + توافقي خافت
                val sample = value * 0.24f + sin(2.0 * Math.PI * freq * 2.01 * time).toFloat() * 0.07f
                buffer[i] = (sample * env * Short.MAX_VALUE).toInt().toShort()
            }
            track.write(buffer, 0, buffer.size)
            track.play()
        }
    }
}
