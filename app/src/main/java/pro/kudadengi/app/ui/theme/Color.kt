package pro.kudadengi.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// --- Светлая палитра (тёплый премиум, согласовано с лендингом) ---
val BgLight = Color(0xFFF7F5F2)
val SurfaceLight = Color(0xFFFFFFFF)
val InkLight = Color(0xFF1C1C1E)
val InkSoftLight = Color(0xFF57544F)
val LineLight = Color(0xFFEAE6DF)
val GreenBrandLight = Color(0xFF00C566)
val GreenInkLight = Color(0xFF0A7D40)
val GreenDeep = Color(0xFF00381D)
val OrangeLight = Color(0xFFFF7A3D)

// --- Тёмная палитра ---
val BgDark = Color(0xFF14140F)
val Bg2Dark = Color(0xFF1A1A17)
val SurfaceDark = Color(0xFF232320)
val InkDark = Color(0xFFF3F1EC)
val InkSoftDark = Color(0xFFB4B0A8)
val LineDark = Color(0xFF33332E)
val GreenBrandDark = Color(0xFF22D67C)
val GreenInkDark = Color(0xFF34D07F)
val OrangeDark = Color(0xFFFF8A52)

/**
 * Брендовые токены, которых нет в стандартной Material3 ColorScheme
 * (акценты, вердикты категорий, цвета «здоровья бюджета», предупреждения).
 * Достаются через LocalBrand.current.
 */
data class BrandColors(
    val brand: Color,          // яркий бренд-зелёный (индикаторы, точки)
    val brandInk: Color,       // доступный зелёный для текста/ссылок/кнопок
    val brandDeep: Color,
    val orange: Color,
    val ink: Color,
    val inkSoft: Color,
    val line: Color,
    val card: Color,
    val cardAlt: Color,        // мягкая подложка для вложенных строк
    val healthGood: Color,     // score >= 70
    val healthMid: Color,      // 40..69
    val healthBad: Color,      // < 40
    val verdictOk: Color,
    val verdictWatch: Color,
    val verdictHigh: Color,
    val warnBg: Color,
    val warnBorder: Color,
    val warnInk: Color,
    val consentBg: Color,
    val consentBorder: Color
)

val LightBrand = BrandColors(
    brand = GreenBrandLight,
    brandInk = GreenInkLight,
    brandDeep = GreenDeep,
    orange = OrangeLight,
    ink = InkLight,
    inkSoft = InkSoftLight,
    line = LineLight,
    card = SurfaceLight,
    cardAlt = Color(0xFFF3F0EB),
    healthGood = GreenInkLight,
    healthMid = Color(0xFFC06A1E),
    healthBad = Color(0xFFC23A2B),
    verdictOk = GreenInkLight,
    verdictWatch = Color(0xFFC06A1E),
    verdictHigh = Color(0xFFC23A2B),
    warnBg = Color(0xFFFFF4EE),
    warnBorder = Color(0xFFFFD9C4),
    warnInk = Color(0xFF8A3D16),
    consentBg = Color(0xFFEEF9F1),
    consentBorder = Color(0xFFCDEBD7)
)

val DarkBrand = BrandColors(
    brand = GreenBrandDark,
    brandInk = GreenInkDark,
    brandDeep = Color(0xFF0E9A55),
    orange = OrangeDark,
    ink = InkDark,
    inkSoft = InkSoftDark,
    line = LineDark,
    card = SurfaceDark,
    cardAlt = Color(0xFF2C2C27),
    healthGood = GreenInkDark,
    healthMid = Color(0xFFE6A24E),
    healthBad = Color(0xFFF06A5A),
    verdictOk = GreenInkDark,
    verdictWatch = Color(0xFFE6A24E),
    verdictHigh = Color(0xFFF06A5A),
    warnBg = Color(0xFF2E211A),
    warnBorder = Color(0xFF5A3A28),
    warnInk = Color(0xFFF3C4A6),
    consentBg = Color(0xFF19271E),
    consentBorder = Color(0xFF2E4A38)
)

val LocalBrand = staticCompositionLocalOf { LightBrand }
