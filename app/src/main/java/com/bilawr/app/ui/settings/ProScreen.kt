package com.bilawr.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bilawr.app.MainViewModel
import com.bilawr.app.Screen
import com.bilawr.app.ui.theme.BilawrColors
import com.bilawr.app.ui.theme.calligraphyFontFamily
import com.bilawr.app.ui.theme.Calligraphy

private val PRO_FEATURES = listOf(
    "كل خطوط التشكيل العربية الإضافية",
    "النقوش والأنماط للخلفيات (أرابيسك ونقش شامي)",
    "التدرجات الذهبية وتوهج الحدود",
    "صورك الخاصة كخلفية للواجهة",
    "الكشيدة وضبط تباعد النص بدقة",
    "تصاميم برو المميزة والتنويعات الكاملة",
    "أيقونات وأشكال إضافية"
)

/** صفحة برو: المزايا والباقات والتفعيل. */
@Composable
fun ProScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsState()
    var plan by remember { mutableStateOf("year") }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.open(Screen.Settings) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color(BilawrColors.IvoryLong))
                }
                Text("بلّور برو", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.headlineSmall)
            }
        }

        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.horizontalGradient(listOf(Color(BilawrColors.NightLong), Color(0xFF3A2E14))))
                    .border(1.dp, Color(BilawrColors.GoldLong), RoundedCornerShape(24.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("✦", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.displayMedium)
                Text(
                    "كل التخصيص، بلا حدود",
                    color = Color(BilawrColors.GoldLong),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = calligraphyFontFamily(Calligraphy.RUQAA)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "افتح الخطوط والنقوش والتدرجات والصور الخاصة",
                    color = Color(BilawrColors.IvoryLong),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }

        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.045f))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                PRO_FEATURES.forEach { feature ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("✓", color = Color(BilawrColors.GoldLong), fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                        Text(feature, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (!settings.pro) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlanCard(
                        title = "سنوي",
                        price = "١٤٩ ج.س / سنة",
                        note = "الأكثر توفيراً · ٤٠٪ أقل",
                        selected = plan == "year",
                        modifier = Modifier.weight(1f)
                    ) { plan = "year" }
                    PlanCard(
                        title = "شهري",
                        price = "٣٥ ج.س / شهر",
                        note = "مرونة كاملة",
                        selected = plan == "month",
                        modifier = Modifier.weight(1f)
                    ) { plan = "month" }
                }
            }

            item {
                Button(
                    onClick = { vm.buyPro() },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(BilawrColors.GoldLong)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("تفعيل برو تجريبي", color = Color(BilawrColors.InkLong), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "في هذه النسخة التجريبية التفعيل محلي على جهازك، وستُربط الفوترة الرسمية من متجر Google Play عند الإطلاق. " +
                        "التجديد تلقائي ويمكن إلغاؤه في أي وقت من إعدادات المتجر.",
                    color = Color.White.copy(alpha = 0.45f),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(BilawrColors.EmeraldLong).copy(alpha = 0.3f))
                        .border(1.dp, Color(BilawrColors.GoldLong), RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("✦ برو مفعّل ✦", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text("كل المزايا مفتوحة على هذا الجهاز", color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "إلغاء التفعيل التجريبي",
                        color = Color(0xFFE57373),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clickable { vm.buyProToggle(false) }.padding(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanCard(title: String, price: String, note: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color(BilawrColors.GoldLong).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
            .border(1.5.dp, if (selected) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(14.dp)
    ) {
        Text(title, color = if (selected) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(price, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(note, color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
    }
}
