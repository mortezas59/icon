package com.example.engine

import androidx.compose.ui.graphics.Color

enum class IconShape(val labelFa: String, val key: String) {
    SQUIRCLE("اسکویرکل", "SQUIRCLE"),
    ROUNDED("گوشه‌گرد", "ROUNDED"),
    CIRCLE("دایره", "CIRCLE"),
    NONE("آزاد", "NONE");

    companion object {
        fun fromKey(key: String): IconShape =
            entries.firstOrNull { it.key == key } ?: SQUIRCLE
    }
}

enum class IconTexture(val labelFa: String) {
    LEATHER("چرم ریزدانه"),
    CLAY("خمیر مات"),
    SATIN("ساتن نرم")
}

enum class RawLogoRenderMode(val labelFa: String) {
    EMBOSSED_TINT("برجسته هم‌تم"),
    ORIGINAL_COLOR("رنگ اصلی لوگو")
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
    PalettePreset("charcoal", "مشکی زغالی", "#22211F", "#171614", "#8A8C91"),
    PalettePreset("forest", "سبز چمنی", "#2D7A17", "#1D560D"),
    PalettePreset("royal", "آبی رویال", "#1B75E8", "#0E4FB0", "#E23A2E"),
    PalettePreset("navy", "سرمه‌ای عمیق", "#14388F", "#0A2059"),
    PalettePreset("crimson", "قرمز یاقوتی", "#C92D21", "#8C1911"),
    PalettePreset("ivory", "کرم عاجی", "#F2E6D0", "#DECDB0", "#2A2622"),
    PalettePreset("sunset", "غروب اینستا", "#833AB4", "#F77737"),
    PalettePreset("espresso", "قهوه‌ای چرم", "#6B4226", "#422715"),
    PalettePreset("plum", "آلو مخملی", "#6D2E6F", "#431945")
)

val SymbolColorSwatches = listOf(
    "#F3E9D6" to "کرم عاجی",
    "#FFFFFF" to "سفید خالص",
    "#B6BBC2" to "فلزی برس‌خورده",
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
    SPARKLES("sparkles", "هوشمند")
}

data class StudioConfig(
    val appName: String = "آیکون جدید",
    val shape: IconShape = IconShape.SQUIRCLE,
    val texture: IconTexture = IconTexture.LEATHER,
    val bgPrimaryHex: String = "#22211F",
    val bgSecondaryHex: String? = "#171614",
    val symbolColorHex: String = "#F3E9D6",
    val accentDotEnabled: Boolean = false,
    val accentColorHex: String = "#E04232",
    val showStitchedSeam: Boolean = true,
    val bevelIntensity: Float = 0.75f,
    val tilePaddingFraction: Float = 0.08f,
    val symbolScale: Float = 0.56f,
    val glyph: BuiltInGlyph = BuiltInGlyph.CAMERA,
    val rawLogoMode: RawLogoRenderMode = RawLogoRenderMode.EMBOSSED_TINT,
    val autoRemoveAiBg: Boolean = true
)
