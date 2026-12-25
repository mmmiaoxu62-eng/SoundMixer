package com.soundmixer.app.data

enum class OverlaySliderStyle(val storageKey: String) {
    /** User-crafted DIY slider: custom shape, colors, imported photo, and finger drawing. */
    CUSTOM("custom"),
    /** Flagship studio console fader with dB tick scale & brushed metallic concave cap. */
    MIXER_CONSOLE("mixer_console"),
    /** SoundMixer signature dual-tone gradient liquid fader with 25/50/75% gauge ticks. */
    SIGNATURE("signature"),
    /** Living animated dual-sine liquid wave surface inside a frosted capsule. */
    LIQUID_WAVE("liquid_wave"),
    /** Wide plush iOS Control Center squircle with embedded icon & rubber-band stretch. */
    IOS_CONTROL("ios_control"),
    /** Android 15 / Material You stadium pill. */
    PIXEL("pixel"),
    /** Xiaomi HyperOS tall capsule with embedded auto-inverting bottom icon. */
    HYPEROS("hyperos"),
    /** Samsung One UI slim rail track with floating circular knob thumb. */
    ONEUI("oneui"),
    /** Minimalist 3dp ultra-slim vertical line + luminous indicator dot. */
    ULTRA_SLIM("ultra_slim"),
    /** Soft vertical 11-dot matrix capsule. */
    DOT_MATRIX("dot_matrix"),
    /** 10-segment Hi-Fi LED equalizer level meter bars. */
    LED_EQUALIZER("equalizer"),
    /** Translucent crystal glass cylinder with specular rim & vertical highlight stripe. */
    CRYSTAL_GLASS("crystal"),
    /** Control-Center inspired smoky frosted tube with crisp white fill & embedded icon. */
    FROSTED_PILL("frosted_pill"),
    /** Dark obsidian frame with neon gradient core & glowing laser cap. */
    CYBER_NEON("cyber_neon");

    val embedsBottomIcon: Boolean
        get() = this == HYPEROS || this == FROSTED_PILL || this == IOS_CONTROL

    val preferredBarWidthDp: Int
        get() = when (this) {
            IOS_CONTROL -> 52
            ULTRA_SLIM -> 32
            else -> 46
        }

    companion object {
        fun fromKey(key: String?): OverlaySliderStyle =
            entries.firstOrNull { it.storageKey == key } ?: MIXER_CONSOLE
    }
}

enum class OverlayEdgeSide(val storageKey: String) {
    RIGHT("right"),
    LEFT("left");

    companion object {
        fun fromKey(key: String?): OverlayEdgeSide =
            entries.firstOrNull { it.storageKey == key } ?: RIGHT
    }
}

enum class OverlayThemeMode(val storageKey: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromKey(key: String?): OverlayThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

enum class AppThemeMode(val storageKey: String) {
    SYSTEM("system"),
    DARK("dark"),
    AMOLED("amoled"),
    LIGHT("light");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

enum class OverlayAccentPreset(
    val storageKey: String,
    val primaryArgb: Long?,
    val secondaryArgb: Long?,
) {
    WALLPAPER("wallpaper", null, null),
    OCEAN_BLUE("ocean_blue", 0xFF3B82F6, 0xFF06B6D4),
    CORAL_PINK("coral_pink", 0xFFF43F5E, 0xFFFB7185),
    EMERALD("emerald", 0xFF10B981, 0xFF34D399),
    AMBER_GOLD("amber_gold", 0xFFF59E0B, 0xFFFB923C),
    VIOLET("violet", 0xFF8B5CF6, 0xFFEC4899),
    MONOCHROME("monochrome", 0xFFE2E8F0, 0xFF94A3B8);

    companion object {
        fun fromKey(key: String?): OverlayAccentPreset =
            entries.firstOrNull { it.storageKey == key } ?: WALLPAPER
    }
}

data class OverlayAppearanceConfig(
    val style: OverlaySliderStyle = OverlaySliderStyle.MIXER_CONSOLE,
    val side: OverlayEdgeSide = OverlayEdgeSide.RIGHT,
    /** Vertical anchor percent from top (10) to bottom (90); 50 = centered. */
    val verticalPositionPercent: Int = 50,
    val excludeFromRecents: Boolean = false,
    val themeMode: OverlayThemeMode = OverlayThemeMode.SYSTEM,
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentPreset: OverlayAccentPreset = OverlayAccentPreset.WALLPAPER,
    val useAppIconAccent: Boolean = true,
    val enableHaptics: Boolean = true,
    val autoDismissDelayMs: Long = DEFAULT_AUTO_DISMISS_MS,
) {
    val clampedVerticalPercent: Int
        get() = verticalPositionPercent.coerceIn(10, 90)

    val clampedAutoDismissMs: Long
        get() = autoDismissDelayMs.coerceIn(MIN_AUTO_DISMISS_MS, MAX_AUTO_DISMISS_MS)

    companion object {
        const val MIN_AUTO_DISMISS_MS = 1_500L
        const val DEFAULT_AUTO_DISMISS_MS = 4_500L
        const val MAX_AUTO_DISMISS_MS = 12_000L
        val AUTO_DISMISS_PRESETS_MS = listOf(2_000L, 3_000L, 4_500L, 6_000L, 8_000L)
    }
}
