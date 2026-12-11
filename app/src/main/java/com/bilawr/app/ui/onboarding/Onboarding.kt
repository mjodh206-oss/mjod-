package com.bilawr.app.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bilawr.app.core.Catalog
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.ui.preview.WidgetPreview
import com.bilawr.app.ui.theme.BilawrColors
import com.bilawr.app.ui.theme.calligraphyFontFamily
import com.bilawr.app.ui.theme.Calligraphy
import kotlinx.coroutines.launch

private val STEPS = listOf("اختر ستايلك", "خصّصه بإيدك", "ضيفه لشاشتك", "أذونات لطيفة")

/**
 * شاشات الترحيب التفاعلية (أول تشغيل فقط) — معاينة حيّة فعلاً.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pagerState = rememberPagerState { STEPS.size }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var stepDesign by remember { mutableStateOf(Catalog.get("clock-damascene") ?: Catalog.all.first()) }
    var pinned by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun next() {
        if (pagerState.currentPage < STEPS.lastIndex) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
        } else onDone()
    }

    Column(Modifier.fillMaxSize().background(Color(BilawrColors.InkLong))) {
        // نقاط التقدّم
        Row(
            Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            STEPS.forEachIndexed { i, _ ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (i == pagerState.currentPage) 10.dp else 7.dp)
                        .clip(CircleShape)
                        .background(
                            if (i == pagerState.currentPage) Color(BilawrColors.GoldLong)
                            else Color.White.copy(alpha = 0.25f)
                        )
                )
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            when (page) {
                0 -> ChooseStyleStep(stepDesign) { stepDesign = it }
                1 -> CustomizeStep(stepDesign) { stepDesign = it }
                2 -> AddWidgetStep(stepDesign, pinned) {
                    pinned = com.bilawr.app.widgets.WidgetPinner.pin(context, stepDesign.type, stepDesign)
                }
                else -> PermissionsStep(
                    onNotifications = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onLocation = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDone) { Text("تخطي", color = Color.White.copy(alpha = 0.6f)) }
            Button(
                onClick = { if (pagerState.currentPage == 2 && !pinned) next() else next() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(BilawrColors.GoldLong),
                    contentColor = Color(BilawrColors.InkLong)
                ),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    if (pagerState.currentPage == STEPS.lastIndex) "ابدأ" else "التالي",
                    fontFamily = calligraphyFontFamily(Calligraphy.TAJAWAL),
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = Color(BilawrColors.IvoryLong),
            fontFamily = calligraphyFontFamily(Calligraphy.NASKH)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.65f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ChooseStyleStep(selected: WidgetDesign, onSelect: (WidgetDesign) -> Unit) {
    val options = listOfNotNull(
        Catalog.get("clock-damascene"),
        Catalog.get("date-lux"),
        Catalog.get("quote-ayah")
    )
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        StepTitle("اختر ستايلك", "ثلاثة ودجتس جاهزة — كلها حيّة الآن")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            options.forEach { d ->
                val active = d.id == selected.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(104.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (active) Color(BilawrColors.EmeraldLong).copy(alpha = 0.25f)
                            else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            if (active) 1.5.dp else 1.dp,
                            if (active) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelect(d) }
                        .padding(10.dp)
                ) {
                    Box(Modifier.height(96.dp).fillMaxWidth()) {
                        WidgetPreview(d, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(d.name, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun CustomizeStep(design: WidgetDesign, onChange: (WidgetDesign) -> Unit) {
    var transparency by remember(design.id) { mutableFloatStateOf(design.glassAlpha) }
    var goldAccent by remember(design.id) { mutableStateOf(design.accent == BilawrColors.GoldLong) }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        StepTitle("خصّصه بإيدك", "الشفافية واللون — فوراً وبمعاينة حيّة")
        Box(Modifier.height(180.dp).fillMaxWidth().padding(horizontal = 48.dp)) {
            WidgetPreview(design.copy(glassAlpha = transparency), Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(24.dp))
        Column(Modifier.padding(horizontal = 40.dp)) {
            Text("الشفافية", color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.labelLarge)
            Slider(
                value = transparency,
                onValueChange = { transparency = it; onChange(design.copy(glassAlpha = it)) },
                valueRange = 0f..0.45f
            )
            Text("لون التمييز", color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                listOf(BilawrColors.GoldLong, BilawrColors.EmeraldLong, BilawrColors.IvoryLong, 0xFF7FC4FF).forEach { c ->
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(
                                2.dp,
                                if (design.accent == c) Color.White else Color.Transparent,
                                CircleShape
                            )
                            .clickable {
                                goldAccent = c == BilawrColors.GoldLong
                                onChange(design.copy(accent = c))
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddWidgetStep(design: WidgetDesign, pinned: Boolean, onPin: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        StepTitle("ضيفه لشاشتك", "نقرة واحدة — ونتولّى الباقي")
        Box(Modifier.height(170.dp).fillMaxWidth().padding(horizontal = 56.dp)) {
            WidgetPreview(design, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onPin,
            enabled = !pinned,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(BilawrColors.EmeraldLong),
                contentColor = Color(BilawrColors.IvoryLong)
            ),
            shape = RoundedCornerShape(50)
        ) {
            Text(if (pinned) "تمت الإضافة ✓" else "أضف أول ودجت", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (pinned) "اختر بلّور من قائمة الودجتس على شاشتك إن لم يظهر تلقائياً"
            else "اضغط الزر ثم اختر «بلّور» من قائمة ودجتس الشاشة",
            color = Color.White.copy(alpha = 0.55f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp)
        )
    }
}

@Composable
private fun PermissionsStep(onNotifications: () -> Unit, onLocation: () -> Unit) {
    val context = LocalContext.current
    val notifGranted = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val locGranted = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        StepTitle("أذونات لطيفة", "نطلبها بوضوح وبرأي مسبق — ويمكنك الرفض بلا مشكلة")
        PermissionCard(
            title = "الإشعارات",
            body = "إشعار لطيف مرة باليوم بتصميم جديد، ويمكن إيقافه بسهولة من الإعدادات",
            granted = notifGranted,
            onClick = onNotifications
        )
        Spacer(Modifier.height(12.dp))
        PermissionCard(
            title = "الموقع",
            body = "اختياري تماماً — لعرض الطقس ومواقيت مديتك دون إدخالها يدوياً. لا نجمع أي بيانات شخصية",
            granted = locGranted,
            onClick = onLocation
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "يمكنك تغيير هذه الأذونات لاحقاً من إعدادات الجهاز",
            color = Color.White.copy(alpha = 0.45f),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun PermissionCard(title: String, body: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(body, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp))
        if (granted) {
            Text("مسموح ✓", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.labelLarge)
        } else {
            TextButton(onClick = onClick) {
                Text("السماح", color = Color(BilawrColors.GoldLong), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }
        }
    }
}
