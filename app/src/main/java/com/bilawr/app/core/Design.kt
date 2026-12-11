package com.bilawr.app.core

import com.bilawr.app.ui.theme.BilawrColors
import com.bilawr.app.ui.theme.Calligraphy
import org.json.JSONObject

/** أنواع الودجتس. */
enum class WidgetType { CLOCK, DATE, PRAYER, WEATHER, QUOTE, DHIKR, BATTERY, OCCASION, SHORTCUT }

/** تبويبات الشاشة الرئيسية. */
enum class Tab(val label: String) {
    ALL("الكل"),
    FREE("المجاني"),
    CLOCK("ساعة"),
    DIGITAL("رقمي"),
    DATE("تاريخ"),
    PRAYER("صلاة"),
    WEATHER("طقس"),
    QUOTES("اقتباسات"),
    BATTERY("بطارية"),
    DHIKR("أذكار"),
    OCCASION("مناسبات"),
    CUSTOM("مخصّص")
}

enum class BgMode { GLASS, SOLID, PATTERN, IMAGE }

/**
 * تصميم ودجت — كل عنصر قابل للتخصيص.
 * تُخزَّن نسخة كاملة من التصميم مع كل مثبَّت على الشاشة.
 */
data class WidgetDesign(
    val id: String,
    val name: String,
    val type: WidgetType,
    val analog: Boolean = true,
    val pro: Boolean = false,
    // الخط
    val style: Calligraphy = Calligraphy.NASKH,
    val fontScale: Float = 1f,
    val bold: Boolean = true,
    val letterSpacing: Float = 0f,
    val kashida: Boolean = false,
    // اللون
    val fg: Long = BilawrColors.IvoryLong,
    val accent: Long = BilawrColors.GoldLong,
    // الزجاج
    val cardColor: Long = 0x6607090AL,
    val glassAlpha: Float = 0.14f,
    val borderGlow: Float = 0.85f,
    val shadow: Boolean = true,
    // الشكل
    val cornerRadius: Float = 26f,
    val circle: Boolean = false,
    // الخلفية
    val bgMode: BgMode = BgMode.GLASS,
    val bgImageUri: String? = null,
    // المحتوى
    val showSeconds: Boolean = false,
    val showHijri: Boolean = true,
    val showGregorian: Boolean = true,
    val showWeekday: Boolean = true,
    val showCity: Boolean = true,
    val autoRotate: Boolean = true,
    val faceB: Boolean = false,
    /** نمط العرض داخل النوع (مثل: next / progress / table للصلاة). */
    val variant: String = "main",
    /** نص إضافي يكتبه المستخدم (اقتباس خاص، عنوان مناسبة). */
    val customText: String? = null,
    /** تاريخ مناسبة مخصّص (ميلادي، بالمللي ثانية). */
    val customDate: Long = 0L,
    val createdAt: Long = 0L,
    val userDesign: Boolean = false
) {
    val isPro: Boolean get() = pro

    fun tabOf(): Tab = when (type) {
        WidgetType.CLOCK -> if (analog) Tab.CLOCK else Tab.DIGITAL
        WidgetType.DATE -> Tab.DATE
        WidgetType.PRAYER -> Tab.PRAYER
        WidgetType.WEATHER -> Tab.WEATHER
        WidgetType.QUOTE -> Tab.QUOTES
        WidgetType.DHIKR -> Tab.DHIKR
        WidgetType.BATTERY -> Tab.BATTERY
        WidgetType.OCCASION -> Tab.OCCASION
        WidgetType.SHORTCUT -> Tab.CUSTOM
    }

    fun matches(tab: Tab): Boolean = when (tab) {
        Tab.ALL -> true
        Tab.FREE -> !pro
        Tab.CUSTOM -> userDesign
        else -> tab == tabOf() && !(type == WidgetType.SHORTCUT && tab != Tab.CUSTOM)
    }

    fun encode(): String = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("type", type.name)
        put("analog", analog)
        put("pro", pro)
        put("style", style.name)
        put("fontScale", fontScale.toDouble())
        put("bold", bold)
        put("letterSpacing", letterSpacing.toDouble())
        put("kashida", kashida)
        put("fg", fg)
        put("accent", accent)
        put("cardColor", cardColor)
        put("glassAlpha", glassAlpha.toDouble())
        put("borderGlow", borderGlow.toDouble())
        put("shadow", shadow)
        put("cornerRadius", cornerRadius.toDouble())
        put("circle", circle)
        put("bgMode", bgMode.name)
        if (bgImageUri != null) put("bgImageUri", bgImageUri)
        put("showSeconds", showSeconds)
        put("showHijri", showHijri)
        put("showGregorian", showGregorian)
        put("showWeekday", showWeekday)
        put("showCity", showCity)
        put("autoRotate", autoRotate)
        put("faceB", faceB)
        put("variant", variant)
        if (customText != null) put("customText", customText)
        if (customDate != 0L) put("customDate", customDate)
        put("createdAt", createdAt)
        put("userDesign", userDesign)
    }.toString()

    companion object {
        fun decode(raw: String?): WidgetDesign? = runCatching {
            if (raw.isNullOrEmpty()) return@runCatching null
            val o = JSONObject(raw)
            WidgetDesign(
                id = o.getString("id"),
                name = o.getString("name"),
                type = WidgetType.valueOf(o.getString("type")),
                analog = o.optBoolean("analog", true),
                pro = o.optBoolean("pro", false),
                style = Calligraphy.valueOf(o.optString("style", Calligraphy.NASKH.name)),
                fontScale = o.optDouble("fontScale", 1.0).toFloat(),
                bold = o.optBoolean("bold", true),
                letterSpacing = o.optDouble("letterSpacing", 0.0).toFloat(),
                kashida = o.optBoolean("kashida", false),
                fg = o.optLong("fg", BilawrColors.IvoryLong),
                accent = o.optLong("accent", BilawrColors.GoldLong),
                cardColor = o.optLong("cardColor", 0x6607090AL),
                glassAlpha = o.optDouble("glassAlpha", 0.14).toFloat(),
                borderGlow = o.optDouble("borderGlow", 0.85).toFloat(),
                shadow = o.optBoolean("shadow", true),
                cornerRadius = o.optDouble("cornerRadius", 26.0).toFloat(),
                circle = o.optBoolean("circle", false),
                bgMode = BgMode.valueOf(o.optString("bgMode", BgMode.GLASS.name)),
                bgImageUri = if (o.has("bgImageUri")) o.optString("bgImageUri") else null,
                showSeconds = o.optBoolean("showSeconds", false),
                showHijri = o.optBoolean("showHijri", true),
                showGregorian = o.optBoolean("showGregorian", true),
                showWeekday = o.optBoolean("showWeekday", true),
                showCity = o.optBoolean("showCity", true),
                autoRotate = o.optBoolean("autoRotate", true),
                faceB = o.optBoolean("faceB", false),
                variant = o.optString("variant", "main"),
                customText = if (o.has("customText")) o.optString("customText") else null,
                customDate = o.optLong("customDate", 0L),
                createdAt = o.optLong("createdAt", 0L),
                userDesign = o.optBoolean("userDesign", false)
            )
        }.getOrNull()
    }
}

/** تنويعات العرض لكل نوع: (المفتاح، الاسم العربي). */
fun VariantContract(type: WidgetType): List<Pair<String, String>> = when (type) {
    WidgetType.PRAYER -> listOf(
        "table" to "جدول", "next" to "القادمة", "progress" to "شريط", "dual" to "مزدوج"
    )
    WidgetType.WEATHER -> listOf("now" to "الآن", "fiveday" to "خمسة أيام")
    WidgetType.QUOTE -> listOf(
        "ayah" to "آية", "hadith" to "حديث", "hikma" to "حكمة", "syrian" to "شامي"
    )
    WidgetType.DHIKR -> listOf("morning" to "صباح", "evening" to "مساء", "counter" to "عدّاد")
    WidgetType.OCCASION -> listOf(
        "ramadan" to "رمضان", "eid-fitr" to "عيد الفطر", "eid-adha" to "عيد الأضحى",
        "new-year" to "رأس السنة", "milad" to "المولد", "custom" to "مخصص"
    )
    WidgetType.BATTERY -> listOf("ring" to "حلقة", "bar" to "شريط", "digital" to "رقمي")
    WidgetType.DATE -> listOf("main" to "رئيسي", "strip" to "شريط")
    WidgetType.SHORTCUT -> listOf("main" to "رئيسي", "row" to "صف")
    WidgetType.CLOCK -> emptyList() // التنويع عبر analog
}

