package com.example.engine

import androidx.compose.ui.graphics.Color

enum class IconShape(val labelFa: String, val key: String) {
    SQUIRCLE("اسکویرکل", "SQUIRCLE"),
    ROUNDED("گوشه‌گرد", "ROUNDED"),
    CIRCLE("دایره", "CIRCLE"),
    TEARDROP("قطره‌اشک", "TEARDROP"),
    HEXAGON("شش‌ضلعی", "HEXAGON"),
    NONE("آزاد", "NONE");

    companion object {
        fun fromKey(key: String): IconShape =
            entries.firstOrNull { it.key == key } ?: SQUIRCLE
    }
}

enum class IconTexture(val labelFa: String) {
    LEATHER("چرم طبیعی"),
    CLAY("خمیر مات"),
    SATIN("ساتن نرم"),
    FROSTED("شیشه مات")
}

enum class RawLogoRenderMode(val labelFa: String) {
    EMBOSSED_IVORY("کرم برجسته"),
    BRUSHED_METAL("فلزی برس‌خورده"),
    ORIGINAL_RELIEF("رنگ اصلی + سایه")
}

data class PalettePreset(
    val id: String,
    val labelFa: String,
    val primaryHex: String,
    val secondaryHex: String? = null,
    val defaultAccentHex: String? = null
) {
    val primaryColor: Color get() = Color(android.graphics.Color.parseColor(primaryHex))
    val secondaryColor: Color? get() = secondaryHex?.let { Color(android.graphics.Color.parseColor(it)) }
}

val LeatherPalettePresets = listOf(
    PalettePreset("charcoal", "مشکی زغالی", "#232220", "#161513", "#8A8C91"),
    PalettePreset("forest", "سبز چمنی", "#2F7D18", "#1B520B"),
    PalettePreset("royal", "آبی رویال", "#1B75E8", "#0D4BA6", "#E23A2E"),
    PalettePreset("navy", "سرمه‌ای عمیق", "#163B94", "#091E54"),
    PalettePreset("crimson", "قرمز یاقوتی", "#CC2E22", "#881810"),
    PalettePreset("ivory", "کرم عاجی", "#F3E8D3", "#DECBA9", "#2A2622"),
    PalettePreset("sunset", "غروب اینستا", "#833AB4", "#F77737"),
    PalettePreset("espresso", "قهوه‌ای چرم", "#6B4226", "#402412"),
    PalettePreset("plum", "آلو مخملی", "#6D2E6F", "#411743")
)

val SymbolColorSwatches = listOf(
    "#F3E9D6" to "کرم عاجی",
    "#FFFFFF" to "سفید خالص",
    "#BCC2C9" to "فولادی",
    "#E04232" to "قرمز تأکید",
    "#26231F" to "ذغالی تیره",
    "#E2A842" to "طلایی مات"
)

enum class BuiltInGlyph(val id: String, val labelFa: String) {
    CAMERA("camera", "دوربین"),
    PHONE("phone", "تلفن"),
    MESSAGE("message", "پیام"),
    CALENDAR("calendar", "تقویم"),
    SETTINGS("settings", "تنظیمات"),
    COMPASS("compass", "قطب‌نما"),
    MAIL("mail", "ایمیل"),
    MUSIC("music", "موسیقی"),
    GALLERY("gallery", "گالری"),
    TELEGRAM("telegram", "پیام‌رسان"),
    INSTAGRAM("instagram", "عکاسی"),
    MAP("map", "نقشه"),
    WALLET("wallet", "کیف پول"),
    BANK("bank", "بانک"),
    CALCULATOR("calculator", "ماشین‌حساب"),
    CLOCK("clock", "ساعت"),
    NOTES("notes", "یادداشت"),
    SHOPPING("shopping", "خرید"),
    VIDEO("video", "ویدیو"),
    WEATHER("weather", "آب‌وهوا"),
    CLOUD("cloud", "ابری"),
    BOOK("book", "کتاب"),
    SEARCH("search", "جستجو"),
    BOLT("bolt", "انرژی"),
    SHIELD("shield", "امنیت"),
    HEART("heart", "علاقه"),
    STAR("star", "ستاره"),
    SPARKLES("sparkles", "ستاره‌چهارپر")
}

data class StudioConfig(
    val appName: String = "دوربین",
    val shape: IconShape = IconShape.SQUIRCLE,
    val texture: IconTexture = IconTexture.LEATHER,
    val bgPrimaryHex: String = "#232220",
    val bgSecondaryHex: String? = "#161513",
    val topBandEnabled: Boolean = false,
    val topBandColorHex: String = "#C92D21",
    val symbolColorHex: String = "#F3E9D6",
    val accentDotEnabled: Boolean = false,
    val accentColorHex: String = "#E04232",
    val showStitchedSeam: Boolean = true,
    val bevelIntensity: Float = 0.85f,
    val tilePaddingFraction: Float = 0.11f, // Calibrated for Smart Launcher safe zone
    val symbolScale: Float = 0.58f,
    val glyph: BuiltInGlyph = BuiltInGlyph.CAMERA,
    val rawLogoMode: RawLogoRenderMode = RawLogoRenderMode.EMBOSSED_IVORY,
    val autoRemoveLogoBg: Boolean = true,
    val bgRemovalTolerance: Int = 46,
    val showSafeZoneGuide: Boolean = false
)
