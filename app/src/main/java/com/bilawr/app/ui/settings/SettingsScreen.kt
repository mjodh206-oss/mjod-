package com.bilawr.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bilawr.app.MainViewModel
import com.bilawr.app.Screen
import com.bilawr.app.data.AsrFactor
import com.bilawr.app.data.CalcMethod
import com.bilawr.app.data.Cities
import com.bilawr.app.ui.theme.BilawrColors

private data class IconOpt(val id: String, val label: String, val color: Color)

private val ICON_OPTS = listOf(
    IconOpt("default", "زمردي", Color(BilawrColors.EmeraldLong)),
    IconOpt("gold", "ذهبي", Color(BilawrColors.GoldLong)),
    IconOpt("emerald", "عقيق", Color(0xFF065E45)),
    IconOpt("black", "ليلي", Color(BilawrColors.InkLong))
)

/** الإعدادات: المواقيت، المظهر، الإشعارات، الأيقونة، حول التطبيق. */
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsState()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.open(Screen.Home) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color(BilawrColors.IvoryLong))
                }
                Text(
                    "الإعدادات",
                    color = Color(BilawrColors.GoldLong),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }

        // ── المواقيت ──
        item {
            Card(title = "مواقيت الصلاة") {
                Text("المدينة", color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Cities.all.forEach { c ->
                        Pill(c.name, settings.cityId == c.id) { vm.updateSettings { it.copy(cityId = c.id) } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("طريقة الحساب", color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CalcMethod.entries.forEach { m ->
                        Pill(m.arabic, settings.method == m.id) { vm.updateSettings { it.copy(method = m.id) } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("العصر: ", color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium)
                    Pill("شافعي", settings.asr == AsrFactor.SHAFII) { vm.updateSettings { it.copy(asr = AsrFactor.SHAFII) } }
                    Spacer(Modifier.width(8.dp))
                    Pill("حنفي", settings.asr == AsrFactor.HANAFI) { vm.updateSettings { it.copy(asr = AsrFactor.HANAFI) } }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("تعديل الهجري: ", color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium)
                    (-1..2).forEach { d ->
                        Pill(
                            if (d == 0) "0" else if (d > 0) "+$d" else "$d",
                            settings.hijriAdjust == d
                        ) { vm.updateSettings { it.copy(hijriAdjust = d) } }
                        Spacer(Modifier.width(6.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Toggle("نظام 24 ساعة", settings.hour24) { vm.updateSettings { it.copy(hour24 = it.hour24.not()) } }
                Toggle("إظهار الثواني بالساعة", settings.showSeconds) { vm.updateSettings { it.copy(showSeconds = it.showSeconds.not()) } }
            }
        }

        // ── المظهر ──
        item {
            Card(title = "المظهر") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("داكن", settings.theme == "dark") { vm.updateSettings { it.copy(theme = "dark") } }
                    Pill("فاتح", settings.theme == "light") { vm.updateSettings { it.copy(theme = "light") } }
                    Pill("حسب النظام", settings.theme == "system") { vm.updateSettings { it.copy(theme = "system") } }
                    Pill("تلقائي ليلي", settings.theme == "auto") { vm.updateSettings { it.copy(theme = "auto") } }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "الثيم الفاتح يعيد التصميمات الزجاجية إلى خلفية داكنة موحّدة للوضوح.",
                    color = Color.White.copy(alpha = 0.45f), style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // ── الإشعارات ──
        item {
            Card(title = "الإشعارات") {
                Toggle("تصميم يومي جديد", settings.dailyNotice) { vm.updateSettings { it.copy(dailyNotice = it.dailyNotice.not()) } }
                Toggle("تنبيهات مواقيت دقيقة (إنذار)", settings.exactAlarms) {
                    vm.updateSettings { it.copy(exactAlarms = it.exactAlarms.not()) }
                    vm.applyExactAlarmPref()
                }
                Text(
                    "إشعار المواقيت يُرسل عند وقت الصلاة القادمة مع بطاقة زجاجية.",
                    color = Color.White.copy(alpha = 0.45f), style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // ── أيقونة التطبيق ──
        item {
            Card(title = "أيقونة التطبيق") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ICON_OPTS.forEach { opt ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(opt.color)
                                    .border(
                                        2.dp,
                                        if (settings.altIcon == opt.id) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.2f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { vm.setAltIcon(opt.id) }
                            )
                            Text(opt.label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        // ── عام ──
        item {
            Card(title = "عام") {
                NavRow("بلّور برو ✦", "كل التخصيص بلا حدود") { vm.open(Screen.Pro) }
                NavRow("عن بلّور", "الإصدار والเครดات والترخيص") { vm.open(Screen.About) }
                NavRow("مساعدة", "كيف تضيف واجهاتك وتخصّصها") { vm.open(Screen.Help) }
            }
        }

        // ── الخصوصية ──
        item {
            Card(title = "الخصوصية") {
                Text(
                    "بلّور يعمل بالكامل على جهازك: لا حسابات، لا تتبّع، لا إعلانات داخل الواجهات. " +
                        "الموقع يُستخدم محلياً لاختيار المدينة المحددة، وبيانات الطقس تُحفظ على جهازك فقط.",
                    color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall
                )
            }
        }

        item {
            Text(
                "بلّور · الإصدار ١٫٠ · تنفيذ وتطوير: أمجد حبيب",
                color = Color.White.copy(alpha = 0.35f),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Text(title, color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 10.dp))
        content()
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color(BilawrColors.EmeraldLong).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (selected) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.7f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = { onChange() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(BilawrColors.GoldLong),
                checkedTrackColor = Color(BilawrColors.EmeraldLong),
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.15f)
            )
        )
    }
}

@Composable
private fun NavRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, color = Color.White.copy(alpha = 0.45f), style = MaterialTheme.typography.labelSmall)
        }
        Text("‹", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.titleLarge)
    }
}
