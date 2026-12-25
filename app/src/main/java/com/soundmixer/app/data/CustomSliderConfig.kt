package com.soundmixer.app.data

import org.json.JSONObject

enum class CustomSliderShape(val storageKey: String) {
    ROUNDED("rounded"),
    CHAMFER("chamfer"),
    WAVY("wavy"),
    PILL_NOTCH("notch");

    companion object {
        fun fromKey(key: String?): CustomSliderShape =
            entries.firstOrNull { it.storageKey == key } ?: ROUNDED
    }
}

enum class CustomSliderIndicator(val storageKey: String) {
    GLOW_BAR("glow_bar"),
    GAUGE_TICKS("gauge_ticks"),
    KNOB("knob"),
    NONE("none");

    companion object {
        fun fromKey(key: String?): CustomSliderIndicator =
            entries.firstOrNull { it.storageKey == key } ?: GLOW_BAR
    }
}

enum class CustomImageMode(val storageKey: String) {
    /** Revealed cleanly inside the active volume level without stretching or squashing. */
    FILL_REVEAL("fill_reveal"),
    /** Spans the full slider background behind a translucent level overlay. */
    FULL_BACKDROP("backdrop");

    companion object {
        fun fromKey(key: String?): CustomImageMode =
            entries.firstOrNull { it.storageKey == key } ?: FILL_REVEAL
    }
}

/** Normalized vector stroke point (0f..1f in both X and Y relative to canvas bounds). */
data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

/** Single finger-drawn stroke on the custom slider studio canvas. */
data class DrawingStroke(
    val points: List<NormalizedPoint>,
    val colorArgb: Long,
    /** Brush width as fraction of canvas width (e.g. 0.04f). */
    val widthRatio: Float,
    val isEraser: Boolean = false,
)

/**
 * Full user-customizable slider configuration persisted in DataStore.
 * Associated photo and hand-drawing bitmaps are saved as compact PNGs in app-private storage
 * and loaded on demand with immediate memory eviction when the overlay closes.
 */
data class CustomSliderConfig(
    val widthDp: Int = 46,
    val cornerRadiusDp: Int = 22,
    val shape: CustomSliderShape = CustomSliderShape.ROUNDED,
    val indicator: CustomSliderIndicator = CustomSliderIndicator.GLOW_BAR,
    val fillTopArgb: Long = 0xFF38BDF8,
    val fillBottomArgb: Long = 0xFF8B5CF6,
    val trackArgb: Long = 0xFF1A1E28,
    val trackAlpha: Float = 0.84f,
    val borderWidthDp: Float = 1.0f,
    val borderArgb: Long = 0x88FFFFFF,
    val photoEnabled: Boolean = false,
    val photoMode: CustomImageMode = CustomImageMode.FILL_REVEAL,
    val photoAlpha: Float = 0.94f,
    val photoVersion: Long = 0L,
    val drawingEnabled: Boolean = false,
    val drawingMode: CustomImageMode = CustomImageMode.FILL_REVEAL,
    val drawingAlpha: Float = 1.0f,
    val drawingVersion: Long = 0L,
) {
    val clampedWidthDp: Int get() = widthDp.coerceIn(24, 58)
    val clampedCornerDp: Int get() = cornerRadiusDp.coerceIn(0, 29)
    val clampedBorderDp: Float get() = borderWidthDp.coerceIn(0f, 3.0f)
    val clampedTrackAlpha: Float get() = trackAlpha.coerceIn(0.15f, 1.0f)
    val clampedPhotoAlpha: Float get() = photoAlpha.coerceIn(0.25f, 1.0f)
    val clampedDrawingAlpha: Float get() = drawingAlpha.coerceIn(0.25f, 1.0f)
}

object CustomSliderCodec {

    fun encode(config: CustomSliderConfig): String {
        return JSONObject().apply {
            put("widthDp", config.clampedWidthDp)
            put("cornerRadiusDp", config.clampedCornerDp)
            put("shape", config.shape.storageKey)
            put("indicator", config.indicator.storageKey)
            put("fillTopArgb", config.fillTopArgb)
            put("fillBottomArgb", config.fillBottomArgb)
            put("trackArgb", config.trackArgb)
            put("trackAlpha", config.clampedTrackAlpha.toDouble())
            put("borderWidthDp", config.clampedBorderDp.toDouble())
            put("borderArgb", config.borderArgb)
            put("photoEnabled", config.photoEnabled)
            put("photoMode", config.photoMode.storageKey)
            put("photoAlpha", config.clampedPhotoAlpha.toDouble())
            put("photoVersion", config.photoVersion)
            put("drawingEnabled", config.drawingEnabled)
            put("drawingMode", config.drawingMode.storageKey)
            put("drawingAlpha", config.clampedDrawingAlpha.toDouble())
            put("drawingVersion", config.drawingVersion)
        }.toString()
    }

    fun decode(raw: String?): CustomSliderConfig {
        if (raw.isNullOrBlank()) return CustomSliderConfig()
        return runCatching {
            val obj = JSONObject(raw)
            CustomSliderConfig(
                widthDp = obj.optInt("widthDp", 46).coerceIn(24, 58),
                cornerRadiusDp = obj.optInt("cornerRadiusDp", 22).coerceIn(0, 29),
                shape = CustomSliderShape.fromKey(obj.optString("shape")),
                indicator = CustomSliderIndicator.fromKey(obj.optString("indicator")),
                fillTopArgb = obj.optLong("fillTopArgb", 0xFF38BDF8),
                fillBottomArgb = obj.optLong("fillBottomArgb", 0xFF8B5CF6),
                trackArgb = obj.optLong("trackArgb", 0xFF1A1E28),
                trackAlpha = obj.optDouble("trackAlpha", 0.84).toFloat().coerceIn(0.15f, 1.0f),
                borderWidthDp = obj.optDouble("borderWidthDp", 1.0).toFloat().coerceIn(0f, 3.0f),
                borderArgb = obj.optLong("borderArgb", 0x88FFFFFF),
                photoEnabled = obj.optBoolean("photoEnabled", false),
                photoMode = CustomImageMode.fromKey(obj.optString("photoMode")),
                photoAlpha = obj.optDouble("photoAlpha", 0.94).toFloat().coerceIn(0.25f, 1.0f),
                photoVersion = obj.optLong("photoVersion", 0L),
                drawingEnabled = obj.optBoolean("drawingEnabled", false),
                drawingMode = CustomImageMode.fromKey(obj.optString("drawingMode")),
                drawingAlpha = obj.optDouble("drawingAlpha", 1.0).toFloat().coerceIn(0.25f, 1.0f),
                drawingVersion = obj.optLong("drawingVersion", 0L),
            )
        }.getOrDefault(CustomSliderConfig())
    }
}
