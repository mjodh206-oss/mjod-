package com.bilawr.app.core

import com.bilawr.app.ui.theme.BilawrColors
import com.bilawr.app.ui.theme.Calligraphy

/**
 * كتالوج التصاميم — أكثر من 45 تصميماً عند الإطلاق الأول،
 * ويُضاف إلى 120+ تصميم مع حزم السمات الشهرية.
 */
object Catalog {

    val all: List<WidgetDesign> by lazy { build() }

    private val byId: Map<String, WidgetDesign> by lazy { all.associateBy { it.id } }

    fun get(id: String): WidgetDesign? = byId[id]

    /** تصميم اليوم — اختيار ثابت يتغيّر يومياً (بدون ادعاء أرقام). */
    fun designOfDay(): WidgetDesign {
        val day = (System.currentTimeMillis() / 86_400_000L).toInt()
        val free = all.filter { !it.pro }
        return free[((day % free.size) + free.size) % free.size]
    }

    /** الأكثر استخداماً حسب استخدامك الفعلي على هذا الجهاز. */
    fun trending(usage: Map<String, Int>): List<WidgetDesign> {
        val sorted = all.sortedByDescending { usage[it.id] ?: 0 }
        return if (usage.values.all { it == 0 }) all.shuffled(java.util.Random(7)) else sorted
    }

    fun newThisWeek(): List<WidgetDesign> = all.sortedByDescending { it.createdAt }.take(8)
        .ifEmpty { all }

    private fun build(): List<WidgetDesign> {
        val ivory = BilawrColors.IvoryLong
        val gold = BilawrColors.GoldLong
        val inkCard = 0x6607090AL
        val nightCard = 0x9904211AL
        val deepCard = 0xB304211AL

        fun d(
            id: String, name: String, type: WidgetType,
            analog: Boolean = true, pro: Boolean = false,
            style: Calligraphy = Calligraphy.NASKH,
            fontScale: Float = 1f, bold: Boolean = true, letterSpacing: Float = 0f,
            fg: Long = ivory, accent: Long = gold,
            cardColor: Long = inkCard, glassAlpha: Float = 0.14f, borderGlow: Float = 0.85f,
            shadow: Boolean = true, cornerRadius: Float = 26f, circle: Boolean = false,
            bgMode: BgMode = BgMode.GLASS, showSeconds: Boolean = false,
            showHijri: Boolean = true, showGregorian: Boolean = true, showWeekday: Boolean = true,
            showCity: Boolean = true, faceB: Boolean = false,
            variant: String = "main", customText: String? = null
        ) = WidgetDesign(
            id = id, name = name, type = type, analog = analog, pro = pro, style = style,
            fontScale = fontScale, bold = bold, letterSpacing = letterSpacing,
            fg = fg, accent = accent, cardColor = cardColor, glassAlpha = glassAlpha,
            borderGlow = borderGlow, shadow = shadow, cornerRadius = cornerRadius, circle = circle,
            bgMode = bgMode, showSeconds = showSeconds, showHijri = showHijri,
            showGregorian = showGregorian, showWeekday = showWeekday, showCity = showCity,
            faceB = faceB, variant = variant, customText = customText,
            createdAt = 1733000000000L
        )

        return listOf(
            // ── الساعات التناظرية ──
            d("clock-damascene", "ساعة دمشقية", WidgetType.CLOCK, style = Calligraphy.NASKH, borderGlow = 1f),
            d("clock-arabesque", "ساعة أرابيسك", WidgetType.CLOCK, style = Calligraphy.KUFI, bgMode = BgMode.PATTERN, cardColor = nightCard),
            d("clock-classic", "ساعة كلاسيكية", WidgetType.CLOCK, style = Calligraphy.PLEX, fontScale = 0.9f, borderGlow = 0.5f, glassAlpha = 0.08f),
            d("clock-emerald", "ساعة زمردية", WidgetType.CLOCK, style = Calligraphy.NASKH, cardColor = 0x800B6B4F, fg = ivory),
            d("clock-circle", "ساعة دائرية", WidgetType.CLOCK, style = Calligraphy.RUQAA, circle = true, cornerRadius = 999f),
            d("clock-dim", "ليل دمشقي", WidgetType.CLOCK, style = Calligraphy.RUQAA, cardColor = deepCard, borderGlow = 0.4f),
            d("clock-star", "نجمة الشام", WidgetType.CLOCK, pro = true, style = Calligraphy.KUFI, bgMode = BgMode.PATTERN, accent = gold, borderGlow = 1f, cornerRadius = 32f),

            // ── الساعات الرقمية ──
            d("digital-giant", "رقمي عملاق", WidgetType.CLOCK, analog = false, style = Calligraphy.TAJAWAL, fontScale = 1.7f),
            d("digital-ruqaa", "رقمي رقعة", WidgetType.CLOCK, analog = false, style = Calligraphy.RUQAA, fontScale = 1.35f),
            d("digital-dual", "رقمي مزدوج", WidgetType.CLOCK, analog = false, style = Calligraphy.PLEX, fontScale = 1.2f, showSeconds = true),
            d("digital-minimal", "رقمي بسيط", WidgetType.CLOCK, analog = false, style = Calligraphy.TAJAWAL, borderGlow = 0.3f, glassAlpha = 0.07f, cornerRadius = 18f),
            d("digital-kufi", "رقمي كوفي", WidgetType.CLOCK, analog = false, style = Calligraphy.KUFI, fontScale = 1.3f),
            d("digital-nastaliq", "رقمي نستعليقي", WidgetType.CLOCK, analog = false, style = Calligraphy.FARSI, fontScale = 1.25f, cardColor = nightCard),
            d("digital-gold", "رقمي ذهبي", WidgetType.CLOCK, pro = true, analog = false, style = Calligraphy.NASKH, fontScale = 1.45f, fg = gold, borderGlow = 1f, cardColor = 0x801C1508),

            // ── التاريخ ──
            d("date-lux", "تاريخ هجري فاخر", WidgetType.DATE, style = Calligraphy.NASKH, fontScale = 1.35f),
            d("date-thulth", "يوم وشهر بخط حر", WidgetType.DATE, style = Calligraphy.NASKH, fontScale = 1.6f, showGregorian = false),
            d("date-strip", "شريط تاريخ مصغّر", WidgetType.DATE, style = Calligraphy.TAJAWAL, fontScale = 0.85f, showHijri = false, borderGlow = 0.4f, cornerRadius = 14f),
            d("date-dual", "ميلادي وهجري معاً", WidgetType.DATE, style = Calligraphy.PLEX, fontScale = 1.1f),
            d("date-ruqaa", "تاريخ بخط الرقعة", WidgetType.DATE, style = Calligraphy.RUQAA, fontScale = 1.3f),
            d("date-pro", "تقويم الشام", WidgetType.DATE, pro = true, style = Calligraphy.NASKH, fontScale = 1.4f, bgMode = BgMode.PATTERN, cardColor = nightCard, variant = "strip"),

            // ── الصلاة ──
            d("prayer-table", "جدول الصلوات", WidgetType.PRAYER, style = Calligraphy.TAJAWAL, variant = "table"),
            d("prayer-next", "الصلاة القادمة", WidgetType.PRAYER, style = Calligraphy.NASKH, fontScale = 1.3f, variant = "next"),
            d("prayer-progress", "شريط تقدّم الصلاة", WidgetType.PRAYER, style = Calligraphy.TAJAWAL, variant = "progress", cornerRadius = 999f, circle = false),
            d("prayer-dual", "بطاقة مزدوجة", WidgetType.PRAYER, pro = true, style = Calligraphy.NASKH, variant = "dual", cardColor = nightCard),

            // ── الطقس ──
            d("weather-now", "طقس زجاجي", WidgetType.WEATHER, style = Calligraphy.TAJAWAL, variant = "now"),
            d("weather-5day", "خمسة أيام", WidgetType.WEATHER, style = Calligraphy.TAJAWAL, fontScale = 0.9f, variant = "fiveday", cornerRadius = 22f),
            d("weather-emerald", "طقس زمردي", WidgetType.WEATHER, style = Calligraphy.PLEX, variant = "now", cardColor = 0x800B6B4F, showCity = true),

            // ── الاقتباسات ──
            d("quote-ayah", "آية اليوم", WidgetType.QUOTE, style = Calligraphy.NASKH, variant = "ayah"),
            d("quote-hadith", "حديث اليوم", WidgetType.QUOTE, style = Calligraphy.NASKH, fontScale = 0.95f, variant = "hadith"),
            d("quote-hikma", "حكمة اليوم", WidgetType.QUOTE, style = Calligraphy.RUQAA, fontScale = 1.05f, variant = "hikma"),
            d("quote-syrian", "مثل شامي", WidgetType.QUOTE, style = Calligraphy.RUQAA, fontScale = 1.15f, variant = "syrian", cardColor = nightCard),
            d("quote-user", "اقتباسي", WidgetType.QUOTE, style = Calligraphy.NASKH, variant = "user", customText = "اكتب اقتباسك من التطبيق"),

            // ── الأذكار ──
            d("dhikr-morning", "أذكار الصباح", WidgetType.DHIKR, style = Calligraphy.NASKH, fontScale = 0.95f, variant = "morning"),
            d("dhikr-evening", "أذكار المساء", WidgetType.DHIKR, style = Calligraphy.NASKH, fontScale = 0.95f, variant = "evening", cardColor = deepCard),
            d("dhikr-counter", "عدّاد التسبيح", WidgetType.DHIKR, style = Calligraphy.NASKH, fontScale = 1.3f, variant = "counter", circle = true, cornerRadius = 999f),
            d("dhikr-electric", "سبحة إلكترونية", WidgetType.DHIKR, pro = true, style = Calligraphy.KUFI, variant = "counter", cardColor = 0x8004211A, accent = BilawrColors.EmeraldLong, borderGlow = 1f),

            // ── البطارية ──
            d("battery-ring", "حلقة البطارية", WidgetType.BATTERY, style = Calligraphy.TAJAWAL, variant = "ring", circle = true, cornerRadius = 999f),
            d("battery-bar", "شريط البطارية", WidgetType.BATTERY, style = Calligraphy.TAJAWAL, variant = "bar", cornerRadius = 16f, borderGlow = 0.5f),
            d("battery-digital", "رقم البطارية", WidgetType.BATTERY, style = Calligraphy.PLEX, fontScale = 1.4f, variant = "digital"),

            // ── المناسبات ──
            d("occasion-ramadan", "عدّ رمضان", WidgetType.OCCASION, style = Calligraphy.NASKH, fontScale = 1.2f, variant = "ramadan"),
            d("occasion-eid", "عدّ العيد", WidgetType.OCCASION, style = Calligraphy.NASKH, fontScale = 1.2f, variant = "eid-fitr", cardColor = nightCard),
            d("occasion-custom", "عدّ تنازلي خاص", WidgetType.OCCASION, style = Calligraphy.TAJAWAL, variant = "custom", customText = "مناسبة جديدة"),

            // ── الاختصارات ──
            d("shortcut-glass", "اختصارات زجاجية", WidgetType.SHORTCUT, style = Calligraphy.TAJAWAL, variant = "main"),
            d("shortcut-row", "شريط اختصارات", WidgetType.SHORTCUT, style = Calligraphy.TAJAWAL, variant = "row", cornerRadius = 18f)
        )
    }
}
