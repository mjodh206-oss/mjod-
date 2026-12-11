package com.bilawr.app.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bilawr.app.MainViewModel
import com.bilawr.app.core.BgMode
import com.bilawr.app.core.Fonts
import com.bilawr.app.core.Style
import com.bilawr.app.core.VariantContract
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.data.Settings
import com.bilawr.app.ui.preview.WidgetPreview
import com.bilawr.app.ui.theme.BilawrColors
import com.bilawr.app.ui.theme.calligraphyFontFamily

private val PALETTE = listOf(
    BilawrColors.IvoryLong.toLong() to "عاجي",
    BilawrColors.GoldLong.toLong() to "ذهبي",
    BilawrColors.EmeraldLong.toLong() to "زمردي",
    BilawrColors.NightLong.toLong() to "ليلي",
    0xFFFFFFFFL to "أبيض",
    0xFFE57373L to "وردي",
    0xFF64B5F6L to "سماوي",
    0xFFFFB74DL to "كهرماني"
)

private val STYLE_OPTIONS = listOf(
    Style.MINIMAL to "بسيط",
    Style.GLASS to "زجاجي",
    Style.GOLD to "ذهبي",
    Style.NEON to "نيون",
    Style.ARABESQUE to "أرابيسك"
)

private val FREE_FONTS = setOf(Fonts.TAHAMA, Fonts.AMIRI, Fonts.AREF, Fonts.REEM, Fonts.TAJAWAL)

/** محرر التصميم: معاينة حية + تحكم كامل + تراجع/إعادة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: MainViewModel) {
    val draft by vm.editorDraft.collectAsState()
    val design = draft ?: return
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    val shareLayer = rememberGraphicsLayer()
    val undoStack = remember { mutableStateListOf<WidgetDesign>() }
    val redoStack = remember { mutableStateListOf<WidgetDesign>() }
    val snackbarHostState = remember { SnackbarHostState() }

    fun update(transform: (WidgetDesign) -> WidgetDesign) {
        undoStack.add(design)
        if (undoStack.size > 60) undoStack.removeAt(0)
        redoStack.clear()
        vm.updateEditor(transform(design))
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeAt(undoStack.size - 1)
        redoStack.add(design)
        vm.updateEditor(prev)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeAt(redoStack.size - 1)
        undoStack.add(design)
        vm.updateEditor(next)
    }

    fun gatePro(enabled: Boolean, action: () -> Unit) {
        if (enabled) action()
        else vm.snack("هذه الميزة ضمن باقة برو ✦ متاحة للتجربة من صفحة برو")
    }

    LaunchedEffect(vm.snackbar) {
        vm.snackbar?.let {
            snackbarHostState.showSnackbar(it)
            vm.dismissSnack()
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        update { it.copy(bgImageUri = uri.toString(), bgMode = BgMode.IMAGE) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(design.name, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = { vm.open(com.bilawr.app.Screen.Home) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color(BilawrColors.IvoryLong))
                    }
                },
                actions = {
                    TextButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                        Text("تراجع", color = if (undoStack.isNotEmpty()) Color(BilawrColors.IvoryLong) else Color.White.copy(alpha = 0.3f), style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
                        Text("إعادة", color = if (redoStack.isNotEmpty()) Color(BilawrColors.IvoryLong) else Color.White.copy(alpha = 0.3f), style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            runCatching {
                                val bitmap = shareLayer.toImageBitmap()
                                val bytes = ByteArrayOutputStream()
                                bitmap.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bytes)
                                val dir = File(context.cacheDir, "share").apply { mkdirs() }
                                val file = File(dir, "bilawr_${design.id}.png")
                                file.writeBytes(bytes.toByteArray())
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context, "${context.packageName}.fileprovider", file
                                )
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(android.content.Intent.createChooser(send, "مشاركة التصميم"))
                            }.onFailure {
                                vm.snack("تعذّرت المشاركة، حاول مجدداً")
                            }
                        }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "مشاركة", tint = Color(BilawrColors.GoldLong))
                    }
                    IconButton(onClick = { vm.saveCurrentDesign() }) {
                        Icon(Icons.Default.Check, contentDescription = "حفظ", tint = Color(BilawrColors.GoldLong))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { vm.pinToHome(design) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(BilawrColors.GoldLong))
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color(BilawrColors.InkLong), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("أضف للشاشة الرئيسية", color = Color(BilawrColors.InkLong), fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── المعاينة الحية ──
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
                        .drawWithContent {
                            shareLayer.record {
                                this@drawWithContent.drawContent()
                            }
                        }
                ) {
                    WidgetPreview(design, Modifier.fillMaxSize().padding(14.dp))
                }
            }

            // ── بانر برو ──
            if (design.pro && !settings.pro) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(BilawrColors.GoldLong).copy(alpha = 0.15f))
                            .border(1.dp, Color(BilawrColors.GoldLong), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "تصميم برو — علامته تظهر على الشاشة حتى تفعّل برو",
                            color = Color(BilawrColors.GoldLong),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { vm.open(com.bilawr.app.Screen.Pro) }) {
                            Text("تفعيل", color = Color(BilawrColors.GoldLong), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // ── النص الخاص ──
            if (design.type in setOf("QUOTE", "DHIKR", "CLOCK", "DATE", "OCCASION")) {
                item {
                    SectionCard(title = design.type.let {
                        when (it) {
                            "QUOTE" -> "النص"
                            "DHIKR" -> "ذكرك الخاص"
                            "CLOCK" -> "العبارة فوق الساعة"
                            "DATE" -> "التاريخ الخاص"
                            else -> "المناسبة"
                        }
                    }) {
                        OutlinedTextField(
                            value = when (design.type) {
                                "QUOTE" -> design.customText ?: ""
                                "DHIKR" -> design.customText ?: ""
                                "DATE" -> design.customDate ?: ""
                                "CLOCK" -> design.customText ?: ""
                                else -> design.customDate ?: ""
                            },
                            onValueChange = { v ->
                                update {
                                    if (design.type == "DATE" || design.type == "OCCASION")
                                        it.copy(customDate = v.ifBlank { null })
                                    else it.copy(customText = v.ifBlank { null })
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    when (design.type) {
                                        "QUOTE" -> "اكتب آية أو حكمة…"
                                        "DHIKR" -> "ذكرك الخاص…"
                                        "CLOCK" -> "مثال: وكل يوم يمر اقتربنا من الخير"
                                        "DATE" -> "مثال: منهج البناء التربوي"
                                        else -> "اكتب اسم المناسبة…"
                                    },
                                    color = Color.White.copy(alpha = 0.35f)
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(BilawrColors.IvoryLong),
                                unfocusedTextColor = Color(BilawrColors.IvoryLong),
                                cursorColor = Color(BilawrColors.GoldLong),
                                focusedBorderColor = Color(BilawrColors.GoldLong).copy(alpha = 0.6f),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                focusedContainerColor = Color.White.copy(alpha = 0.06f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.04f)
                            ),
                            maxLines = 3
                        )
                    }
                }
            }

            // ── التنويع ──
            val variants = VariantContract(design.type)
            item {
                SectionCard(title = "الشكل (التنويع)") {
                    ChipRow(variants.entries.toList()) { (key, label) ->
                        Chip(label, design.variant == key) { update { it.copy(variant = key) } }
                    }
                }
            }

            // ── الخطوط ──
            item {
                SectionCard(title = "الخط") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Fonts.entries.forEach { f ->
                            val isPro = f !in FREE_FONTS
                            val selected = design.font == f.id
                            Column(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) Color(BilawrColors.GoldLong).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, if (selected) Color(BilawrColors.GoldLong) else if (isPro) Color(BilawrColors.GoldLong).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                    .clickable { gatePro(!isPro || settings.pro) { update { it.copy(font = f.id) } } }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "أ",
                                    fontSize = MaterialTheme.typography.titleLarge.fontSize,
                                    fontFamily = calligraphyFontFamily(f),
                                    color = if (selected) Color(BilawrColors.GoldLong) else Color(BilawrColors.IvoryLong)
                                )
                                Text(
                                    f.label + if (isPro) " ✦" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }

            // ── الأسلوب ──
            item {
                SectionCard(title = "الأسلوب") {
                    ChipRow(STYLE_OPTIONS) { (style, label) ->
                        val isPro = style == Style.GOLD
                        Chip(label, design.style == style) {
                            gatePro(!isPro || settings.pro) { update { it.copy(style = style) } }
                        }
                    }
                }
            }

            // ── الألوان ──
            item {
                SectionCard(title = "لون النص") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PALETTE.forEach { (color, label) ->
                            ColorDot(Color(color), design.fg == color.toULong(), label) {
                                update { it.copy(fg = color.toULong()) }
                            }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "لون التمييز") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PALETTE.forEach { (color, label) ->
                            ColorDot(Color(color), design.accent == color.toULong(), label) {
                                update { it.copy(accent = color.toULong()) }
                            }
                        }
                    }
                }
            }

            // ── الخلفية ──
            item {
                SectionCard(title = "الخلفية") {
                    ChipRow(
                        listOf(
                            BgMode.GLASS to "زجاجي",
                            BgMode.SOLID to "ملون",
                            BgMode.PATTERN to "نقش",
                            BgMode.IMAGE to "صورة"
                        )
                    ) { (mode, label) ->
                        val isPro = mode == BgMode.PATTERN
                        Chip(label, design.bgMode == mode) {
                            when {
                                isPro -> gatePro(settings.pro) { update { it.copy(bgMode = mode) } }
                                mode == BgMode.IMAGE -> imagePicker.launch(arrayOf("image/*"))
                                else -> update { it.copy(bgMode = mode) }
                            }
                        }
                    }
                    if (design.bgMode == BgMode.SOLID) {
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PALETTE.forEach { (color, label) ->
                                ColorDot(Color(color), design.cardColor == color, label) {
                                    update { it.copy(cardColor = color) }
                                }
                            }
                        }
                    }
                    if (design.bgMode == BgMode.IMAGE && design.bgImageUri != null) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = { update { it.copy(bgImageUri = null, bgMode = BgMode.GLASS) } }) {
                            Text("إزالة الصورة", color = Color(0xFFE57373))
                        }
                    }
                }
            }

            // ── الشكل الهندسي ──
            item {
                SectionCard(title = "الزوايا والاستدارة") {
                    SliderRow("استدارة الحواف", design.cornerRadius.toFloat(), 0f, 44f) { v ->
                        update { it.copy(cornerRadius = v.toInt()) }
                    }
                    SwitchRow("دائرة كاملة", design.circle) { update { it.copy(circle = it.circle.not()) } }
                }
            }

            // ── النص: الحجم والوزن ──
            item {
                SectionCard(title = "النص") {
                    SliderRow("حجم الخط", design.fontScale, 0.75f, 1.5f) { v -> update { it.copy(fontScale = v) } }
                    SwitchRow("عريض", design.bold) { update { it.copy(bold = it.bold.not()) } }
                    SliderRow("تباعد الأحرف", design.letterSpacing, -0.04f, 0.14f) { v -> update { it.copy(letterSpacing = v) } }
                    SliderRow("كشيدة (تمديد)", design.kashida, 0f, 1f, pro = !settings.pro) { v ->
                        gatePro(settings.pro) { update { it.copy(kashida = v) } }
                    }
                }
            }

            // ── المؤثرات ──
            item {
                SectionCard(title = "المؤثرات") {
                    SwitchRow("ظل", design.shadow) { update { it.copy(shadow = it.shadow.not()) } }
                    SwitchRow("توهج الحدود ✦", design.borderGlow, pro = !settings.pro) {
                        gatePro(settings.pro) { update { it.copy(borderGlow = it.borderGlow.not()) } }
                    }
                }
            }

            // ── عناصر معروضة ──
            item {
                SectionCard(title = "عناصر معروضة") {
                    when (design.type) {
                        "CLOCK" -> {
                            SwitchRow("إظهار الثواني", design.showSeconds) { update { it.copy(showSeconds = it.showSeconds.not()) } }
                            SwitchRow("تدوير الوجه كل دقيقة", design.autoRotate) { update { it.copy(autoRotate = it.autoRotate.not()) } }
                        }
                        "DATE" -> {
                            SwitchRow("التاريخ الهجري", design.showHijri) { update { it.copy(showHijri = it.showHijri.not()) } }
                            SwitchRow("التاريخ الميلادي", design.showGregorian) { update { it.copy(showGregorian = it.showGregorian.not()) } }
                            SwitchRow("اليوم", design.showWeekday) { update { it.copy(showWeekday = it.showWeekday.not()) } }
                        }
                        "WEATHER" -> SwitchRow("إظهار المدينة", design.showCity) { update { it.copy(showCity = it.showCity.not()) } }
                        "PRAYER" -> SwitchRow("إظهار الهجري", design.showHijri) { update { it.copy(showHijri = it.showHijri.not()) } }
                    }
                    if (design.type == "QUOTE") {
                        SwitchRow("إظهار المصدر", design.showGregorian) { update { it.copy(showGregorian = it.showGregorian.not()) } }
                    }
                    SwitchRow("وجهان (اقلب بالنقر)", design.faceB) { update { it.copy(faceB = it.faceB.not()) } }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Text(
            title,
            color = Color(BilawrColors.GoldLong),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        content()
    }
}

@Composable
private fun ChipRow(items: List<Pair<String, String>>, content: @Composable (Pair<String, String>) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { content(it) }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color(BilawrColors.EmeraldLong).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (selected) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp)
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
private fun ColorDot(color: Color, selected: Boolean, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
                .border(
                    2.dp,
                    if (selected) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.25f),
                    RoundedCornerShape(50)
                )
                .clickable { onClick() }
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.55f))
    }
}

@Composable
private fun SliderRow(label: String, value: Float, min: Float, max: Float, pro: Boolean = false, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium)
            if (pro) Text(" ✦", color = Color(BilawrColors.GoldLong))
            Spacer(Modifier.weight(1f))
            Text(
                String.format(java.util.Locale.US, "%.2f", value),
                color = Color.White.copy(alpha = 0.5f),
                style = MaterialTheme.typography.labelSmall
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = min..max,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = Color(BilawrColors.GoldLong),
                activeTrackColor = Color(BilawrColors.GoldLong),
                inactiveTrackColor = Color.White.copy(alpha = 0.15f)
            )
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, pro: Boolean = false, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (pro) Text("✦ ", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.labelMedium)
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(BilawrColors.GoldLong),
                checkedTrackColor = Color(BilawrColors.EmeraldLong),
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.15f)
            )
        )
    }
}
