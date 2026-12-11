package com.bilawr.app.ui.settings

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bilawr.app.MainViewModel
import com.bilawr.app.R
import com.bilawr.app.Screen
import com.bilawr.app.ui.theme.BilawrColors
import com.bilawr.app.ui.theme.Calligraphy
import com.bilawr.app.ui.theme.calligraphyFontFamily

private const val TELEGRAM_URL = "https://t.me/bilawr_support"
private const val WHATSAPP_URL = "https://wa.me/?text=%D8%A8%D9%84%D9%91%D9%88%D8%B1%20%E2%9C%A6%20%D9%88%D8%AF%D8%AC%D8%AA%D8%B3%20%D8%A8%D8%B1%D9%88%D8%AD%20%D8%A7%D9%84%D8%B4%D8%A7%D9%85"
private const val EMAIL_ADDR = "amjad.habib.bilawr@gmail.com"
private const val PRIVACY_URL = "https://bilawr.app/privacy"

/** شاشة «عن بلّور»: الهوية والاعتمادات والروابط. */
@Composable
fun AboutScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        }.getOrDefault("1.0")
    }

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
                Text("عن بلّور", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.headlineSmall)
            }
        }

        item {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher),
                    contentDescription = "بلّور",
                    modifier = Modifier.size(88.dp).clip(RoundedCornerShape(22.dp))
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "بلّور",
                    color = Color(BilawrColors.GoldLong),
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = calligraphyFontFamily(Calligraphy.RUQAA)
                )
                Text(
                    "ودجتس بروح الشام",
                    color = Color(BilawrColors.IvoryLong),
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = calligraphyFontFamily(Calligraphy.NASKH)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "زجاجي عربي بروح دمشق: واجهات زجاجية شفافة بحواف مذهّبة، " +
                        "خطوط عربية أصيلة، مواقيت صلاة دقيقة، وتقويم هجري — كلها تعمل دون إنترنت.",
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "الإصدار $version",
                    color = Color.White.copy(alpha = 0.4f),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(BilawrColors.EmeraldLong).copy(alpha = 0.25f))
                    .border(1.dp, Color(BilawrColors.GoldLong).copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("الفكرة والتصميم والتنفيذ", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "تنفيذ وتطوير: أمجد حبيب",
                    color = Color(BilawrColors.GoldLong),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = calligraphyFontFamily(Calligraphy.RUQAA)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinkChip("تيليجرام") { openUrl(context, TELEGRAM_URL) }
                    LinkChip("واتساب") { openUrl(context, WHATSAPP_URL) }
                    LinkChip("بريد") {
                        context.startActivity(
                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$EMAIL_ADDR"))
                        )
                    }
                }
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
                Text("الخطوط والترخيص", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    "تُستخدم خطوط عربية مرخّصة بترخيص الخط المفتوح (OFL): أميري، عارف رقعة، " +
                        "ريم كوفي، طاجو، نوتو نسخ عربي، IBM Plex Arabic. جميع الرسومات الأصلية مرسومة داخل التطبيق.",
                    color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                LinkChip("سياسة الخصوصية") { openUrl(context, PRIVACY_URL) }
                Spacer(Modifier.height(8.dp))
                Text(
                    "© ٢٠٢٦ أمجد حبيب — جميع الحقوق محفوظة. " +
                        "التطبيق دون إعلانات داخل الواجهات ودون اجمع بيانات شخصية.",
                    color = Color.White.copy(alpha = 0.4f), style = MaterialTheme.typography.labelSmall
                )
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                LinkChip("مشاركة التطبيق") {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "بلّور ✦ واجهات زجاجية بروح الشام — جرّبه: https://bilawr.app/d")
                    }
                    context.startActivity(Intent.createChooser(send, "مشاركة"))
                }
            }
        }
    }
}

@Composable
private fun LinkChip(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Color(BilawrColors.GoldLong),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(BilawrColors.GoldLong).copy(alpha = 0.12f))
            .border(1.dp, Color(BilawrColors.GoldLong).copy(alpha = 0.5f), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp)
    )
}

private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
