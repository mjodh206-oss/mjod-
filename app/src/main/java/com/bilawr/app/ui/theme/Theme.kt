package com.bilawr.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

private val Scheme = darkColorScheme(
    primary = Color(BilawrColors.GoldLong),
    onPrimary = Color(BilawrColors.InkLong),
    secondary = Color(BilawrColors.EmeraldLong),
    onSecondary = Color(BilawrColors.IvoryLong),
    background = Color(BilawrColors.InkLong),
    onBackground = Color(BilawrColors.IvoryLong),
    surface = Color(BilawrColors.NightLong),
    onSurface = Color(BilawrColors.IvoryLong),
    surfaceVariant = Color(0xFF0E1614),
    onSurfaceVariant = Color(0xFFBDB6A4),
    outline = Color(0x66D4AF6A),
    outlineVariant = Color(0x33D4AF6A),
    error = Color(0xFFE57373),
    onError = Color(BilawrColors.InkLong)
)

private val BilawrTypography = Typography(
    displayLarge = TextStyle(fontFamily = DISPLAY_FONT, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 56.sp),
    displayMedium = TextStyle(fontFamily = DISPLAY_FONT, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontFamily = DISPLAY_FONT, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = DISPLAY_FONT, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = UI_FONT, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

/**
 * سمة بلّور: داكنة افتراضياً، واجهة عربية RTL دائماً.
 */
@Composable
fun BilawrTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = Scheme, typography = BilawrTypography, content = content)
    }
}
