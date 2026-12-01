package com.aura.reader.data.model

import androidx.compose.runtime.Immutable

enum class ReaderThemeMode {
    LIGHT,          // Crisp Clean White
    DARK,           // Modern Dark Slate
    AMOLED,         // Pure Pitch Black
    SEPIA,          // Soft Warm Paper
    SYSTEM_DYNAMIC  // Legacy fallback
}

enum class ReaderFontFamily {
    SYSTEM_DEFAULT,
    SERIF,
    SANS_SERIF,
    MONOSPACE
}

enum class PageTurnAnimation {
    SLIDE,
    INSTANT,
    CURL
}

enum class TwoColumnMode {
    AUTO,
    OFF,
    ALWAYS
}

enum class AppDesignStyle {
    MATERIAL,       // Google Material 3 Expressive
    LIQUID_GLASS    // Apple-style Frosted Liquid Glass
}

enum class PageTurnSoundStyle {
    OFF,
    SOFT,
    NORMAL,
    OLD_BOOK
}

enum class ReaderTextAlign {
    JUSTIFY,
    START
}

@Immutable
data class ReaderSettings(
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.5f,
    val themeMode: ReaderThemeMode = ReaderThemeMode.SYSTEM_DYNAMIC,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val keepScreenOn: Boolean = true,
    val lightImageBackground: Boolean = true,
    val pagingMode: Boolean = false,
    val autoHyphenation: Boolean = true,
    val twoColumnMode: TwoColumnMode = TwoColumnMode.AUTO,
    val pageAnimation: PageTurnAnimation = PageTurnAnimation.SLIDE,
    val hapticFeedbackEnabled: Boolean = true,
    val fontName: String = "",
    val serifFontName: String = "",
    val sansSerifFontName: String = "",
    val monospaceFontName: String = "",
    val syncThemesWithApp: Boolean = false,
    val appThemeMode: ReaderThemeMode = ReaderThemeMode.SYSTEM_DYNAMIC,
    val appDesignStyle: AppDesignStyle = AppDesignStyle.LIQUID_GLASS,
    val glassClarity: Float = 0.85f,
    val bottomProgressMode: Int = 0,
    val mangaModeRtl: Boolean = false,
    val pageTurnSound: PageTurnSoundStyle = PageTurnSoundStyle.OFF,
    val paragraphSpacingDp: Float = 8f,
    val horizontalMarginDp: Float = 24f,
    val textAlign: ReaderTextAlign = ReaderTextAlign.JUSTIFY,
    val customFontPath: String = ""
)
