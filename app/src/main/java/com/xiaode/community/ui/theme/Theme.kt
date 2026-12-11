package com.xiaode.community.ui.theme
import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.xiaode.community.XiaodeApp

val BrandBlue = Color(0xFF7C5CFF)
val BrandDark = Color(0xFF1B2545)
val VipGold = Color(0xFFFFB300)

// ===== StarFree 风格色板 =====
val SFMint = Color(0xFF3CC9A4)        // 主色：薄荷绿
val SFMintLight = Color(0xFF6BDDBE)   // 浅薄荷
val SFMintDark = Color(0xFF2BAF8C)    // 深薄荷
val SFBg = Color(0xFFF7F8FA)          // 页面底色：极浅灰
val SFCard = Color(0xFFFFFFFF)        // 卡片白
val SFTextMain = Color(0xFF1F2937)    // 主文字
val SFTextSub = Color(0xFF9CA3AF)     // 次文字
val SFDivider = Color(0xFFF0F1F3)     // 分割线
val SFTagBg = Color(0xFFF0FBF7)       // 标签底色
val SFTagText = Color(0xFF3CC9A4)     // 标签文字

data class ThemePreset(val key: String, val label: String, val color: Color)
val THEME_PRESETS = listOf(
    ThemePreset("mint", "薄荷（默认）", Color(0xFF3CC9A4)),
    ThemePreset("teal", "青碧", Color(0xFF00A3A3)),
    ThemePreset("indigo", "紫罗兰", Color(0xFF7C5CFF)),
    ThemePreset("green", "森绿", Color(0xFF2E9E5B)),
    ThemePreset("purple", "深紫", Color(0xFF6C4CE0)),
    ThemePreset("orange", "暖橙", Color(0xFFFF7A29)),
    ThemePreset("pink", "桃粉", Color(0xFFE8508C)),
    ThemePreset("red", "朱红", Color(0xFFE53935)),
    ThemePreset("graphite", "石墨", Color(0xFF4A5568)),
)
object ThemeState {
    var presetKey by mutableStateOf(XiaodeApp.store.themePreset)
    var darkMode by mutableStateOf(XiaodeApp.store.themeDark)
    var navAlpha by mutableStateOf(XiaodeApp.store.navBarAlpha)
    var navCapsule by mutableStateOf(XiaodeApp.store.navBarCapsule)
    var revision by mutableStateOf(0)
    fun applyTheme(key: String) { presetKey = key; XiaodeApp.store.themePreset = key; revision++ }
    fun applyDark(mode: Int) { darkMode = mode; XiaodeApp.store.themeDark = mode; revision++ }
    fun applyNavAlpha(v: Float) { navAlpha = v; XiaodeApp.store.navBarAlpha = v; revision++ }
    fun applyNavCapsule(v: Boolean) { navCapsule = v; XiaodeApp.store.navBarCapsule = v; revision++ }
    // FONT_LANG_V1: 字体与语言
    var fontFamily by mutableStateOf(XiaodeApp.store.fontFamily)
    var appLang by mutableStateOf(XiaodeApp.store.appLang)
    fun applyFont(key: String) { fontFamily = key; XiaodeApp.store.fontFamily = key; revision++ }
    fun applyLang(code: String) { appLang = code; XiaodeApp.store.appLang = code; revision++ }
    val current: ThemePreset get() = THEME_PRESETS.firstOrNull { it.key == presetKey } ?: THEME_PRESETS[0]
}
@Composable
fun XiaodeTheme(
    darkTheme: Boolean = when (ThemeState.darkMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() },
    content: @Composable () -> Unit,
) {
    val _rev = ThemeState.revision
    val primary = ThemeState.current.color
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = SFTextSub,
            background = Color(0xFF12151A),
            surface = Color(0xFF1A1E25),
            surfaceVariant = Color(0xFF232830),
            onSurface = Color(0xFFEDEFF5),
            onSurfaceVariant = Color(0xFF8A93A3),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = SFTextSub,
            background = SFBg,
            surface = SFCard,
            surfaceVariant = SFTagBg,
            onSurface = SFTextMain,
            onSurfaceVariant = SFTextSub,
        )
    }
    val view = LocalView.current
    if (view.isInEditMode == false) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colors.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = (darkTheme == false)
        }
    }
    // StarFree 风格：更圆润
    val appShapes = androidx.compose.material3.Shapes(
        extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
        small = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    )
    // FONT_LANG_V1: 全局字体，可由设置页切换（默认宋体）
    // 全部使用系统内置字体族，不打包字体文件，APK 零增长
    val _fontRev = ThemeState.revision
    val serif = when (ThemeState.fontFamily) {
        "sans" -> androidx.compose.ui.text.font.FontFamily.SansSerif
        "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
        "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive
        else -> androidx.compose.ui.text.font.FontFamily.Serif
    }
    val base = androidx.compose.material3.Typography()
    val appTypography = androidx.compose.material3.Typography(
        displayLarge = base.displayLarge.copy(fontFamily = serif),
        displayMedium = base.displayMedium.copy(fontFamily = serif),
        displaySmall = base.displaySmall.copy(fontFamily = serif),
        headlineLarge = base.headlineLarge.copy(fontFamily = serif),
        headlineMedium = base.headlineMedium.copy(fontFamily = serif),
        headlineSmall = base.headlineSmall.copy(fontFamily = serif),
        titleLarge = base.titleLarge.copy(fontFamily = serif),
        titleMedium = base.titleMedium.copy(fontFamily = serif),
        titleSmall = base.titleSmall.copy(fontFamily = serif),
        bodyLarge = base.bodyLarge.copy(fontFamily = serif),
        bodyMedium = base.bodyMedium.copy(fontFamily = serif),
        bodySmall = base.bodySmall.copy(fontFamily = serif),
        labelLarge = base.labelLarge.copy(fontFamily = serif),
        labelMedium = base.labelMedium.copy(fontFamily = serif),
        labelSmall = base.labelSmall.copy(fontFamily = serif),
    )
    // COLOR_TOKENS_V1: 注入语义色令牌
    val appColor = if (darkTheme) darkAppColor(primary) else lightAppColor(primary)
    // 同时覆盖 LocalTextStyle，让未指定样式的 Text 也走宋体
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppColors provides appColor,
        androidx.compose.material3.LocalTextStyle provides
            androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = serif)
    ) {
        MaterialTheme(
            colorScheme = colors,
            shapes = appShapes,
            typography = appTypography,
            content = content,
        )
    }
}


// ==================== COLOR_TOKENS_V1 ====================
// 语义色令牌：所有页面统一从这里取色，不再硬编码
// 浅色/深色两套值，由 LocalAppColors 注入
data class AppColor(
    val primary: Color,          // 主色（跟随主题预设）
    val primaryLight: Color,     // 主色浅
    val primaryDark: Color,      // 主色深
    val primarySoft: Color,      // 主色极浅底（标签背景等）
    val onPrimary: Color,        // 主色上的文字

    val bg: Color,               // 页面底色
    val card: Color,             // 卡片
    val cardAlt: Color,          // 次级卡片 / 输入框底
    val divider: Color,          // 分割线

    val textMain: Color,         // 主文字
    val textSub: Color,          // 次要文字
    val textHint: Color,         // 提示文字

    val danger: Color,           // 错误 / 删除
    val success: Color,          // 成功
    val warning: Color,          // 警告
    val info: Color,             // 信息
    val like: Color,             // 点赞 / 喜欢
    val vipGold: Color,          // VIP 金色

    val mask: Color,             // 半透明遮罩
)

/** 浅色令牌：主色由主题预设决定 */
fun lightAppColor(primary: Color): AppColor = AppColor(
    primary = primary,
    primaryLight = lighten(primary, 0.18f),
    primaryDark = darken(primary, 0.12f),
    primarySoft = lighten(primary, 0.90f),
    onPrimary = Color.White,

    bg = Color(0xFFF7F8FA),
    card = Color.White,
    cardAlt = Color(0xFFF3F4F6),
    divider = Color(0xFFF0F1F3),

    textMain = Color(0xFF1F2937),
    textSub = Color(0xFF9CA3AF),
    textHint = Color(0xFFB6BEC7),

    danger = Color(0xFFEF4444),
    success = Color(0xFF34C759),
    warning = Color(0xFFF59E0B),
    info = Color(0xFF007AFF),
    like = Color(0xFFF06292),
    vipGold = Color(0xFFFFB300),

    mask = Color(0x66000000),
)

/** 深色令牌：底色加深，文字反白，主色提亮一档保证对比度 */
fun darkAppColor(primary: Color): AppColor = AppColor(
    primary = lighten(primary, 0.10f),
    primaryLight = lighten(primary, 0.24f),
    primaryDark = darken(primary, 0.05f),
    primarySoft = Color(0xFF1E2A28),
    onPrimary = Color(0xFF0E1513),

    bg = Color(0xFF12151A),
    card = Color(0xFF1A1E25),
    cardAlt = Color(0xFF232830),
    divider = Color(0xFF2A3038),

    textMain = Color(0xFFEDEFF5),
    textSub = Color(0xFF8A93A3),
    textHint = Color(0xFF616B7A),

    danger = Color(0xFFF87171),
    success = Color(0xFF4ADE80),
    warning = Color(0xFFFBBF24),
    info = Color(0xFF60A5FA),
    like = Color(0xFFF9A8C4),
    vipGold = Color(0xFFFBBF24),

    mask = Color(0x99000000),
)

/** 提亮 */
private fun lighten(c: Color, amount: Float): Color = Color(
    red = c.red + (1f - c.red) * amount,
    green = c.green + (1f - c.green) * amount,
    blue = c.blue + (1f - c.blue) * amount,
    alpha = c.alpha,
)

/** 加深 */
private fun darken(c: Color, amount: Float): Color = Color(
    red = c.red * (1f - amount),
    green = c.green * (1f - amount),
    blue = c.blue * (1f - amount),
    alpha = c.alpha,
)

/** 全局令牌，Composable 里用 AppColors.primary 取 */
val LocalAppColors = androidx.compose.runtime.staticCompositionLocalOf<AppColor> {
    lightAppColor(Color(0xFF3CC9A4))
}

object AppColors {
    val primary: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.primary

    val primaryLight: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.primaryLight

    val primaryDark: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.primaryDark

    val primarySoft: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.primarySoft

    val onPrimary: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.onPrimary

    val bg: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.bg

    val card: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.card

    val cardAlt: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.cardAlt

    val divider: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.divider

    val textMain: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.textMain

    val textSub: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.textSub

    val textHint: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.textHint

    val danger: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.danger

    val success: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.success

    val warning: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.warning

    val info: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.info

    val like: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.like

    val vipGold: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.vipGold

    val mask: Color
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current.mask
}

// ==================== /COLOR_TOKENS_V1 ====================
