package com.bilawr.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bilawr.app.MainViewModel
import com.bilawr.app.Screen
import com.bilawr.app.ui.theme.BilawrColors

private val STEPS = listOf(
    "أضف واجهة للشاشة" to "من الكتالوج اضغط زر ‹+› على أي تصميم، أو «أضف للشاشة» من المحرر — ثم اختر بلّور من قائمة الودجتس في شاشتك الرئيسية.",
    "خصّص كل شيء" to "اضغط أي تصميم لفتح المحرر: الخط، الألوان، الزجاج، الشكل، الحواف، الخلفية، وعناصر النص — كل تغيير يظهر فوراً في المعاينة مع زرَّي تراجع وإعادة.",
    "العدّاد والوجهان" to "فعّل العدّاد من عناصر الواجهة لتسبيح بنقرة واحدة، واقلب وجه الساعة بالنقر عليها إذا كان التصميم بوجهين.",
    "دقّة مواقيتك" to "من الإعدادات اختر مدينتك وطريقة الحساب (١٠ طرق) والعصر (شافعي/حنفي) وتعديل التاريخ الهجري، وستُحدَّث الواجهات فوراً.",
    "الاختصارات والطقس" to "واجهة الاختصارات تفتح الاتصال والخريطة والبريد والمنزل بنقرة، وواجهة الطقس تعرض ٥ أيام بتحديث كل ٣٠ دقيقة.",
    "المزيد من المساعدة" to "راسلنا على تيليجرام @bilawr_support وسنرد عليك بأسرع وقت."
)

/** شاشة المساعدة: خطوات استخدام التطبيق. */
@Composable
fun HelpScreen(vm: MainViewModel) {
    val context = LocalContext.current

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
                Text("مساعدة", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.headlineSmall)
            }
        }

        items(STEPS.size) { i ->
            val (title, body) = STEPS[i]
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.045f))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                    .padding(14.dp)
            ) {
                Text(
                    "${i + 1}",
                    color = Color(BilawrColors.InkLong),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(BilawrColors.GoldLong))
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                )
                Spacer(Modifier.padding(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(body, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            Text(
                "تحتاج مساعدة أخرى؟ راسلنا على تيليجرام",
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text(
                    "فتح تيليجرام @bilawr_support",
                    color = Color(BilawrColors.GoldLong),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(BilawrColors.GoldLong).copy(alpha = 0.12f))
                        .border(1.dp, Color(BilawrColors.GoldLong).copy(alpha = 0.5f), RoundedCornerShape(50))
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://t.me/bilawr_support")
                                    )
                                )
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }
}
