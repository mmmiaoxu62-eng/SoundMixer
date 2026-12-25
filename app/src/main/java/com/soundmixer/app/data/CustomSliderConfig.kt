package com.soundmixer.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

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

enum class CustomThumbStyle(val storageKey: String) {
    NONE("none"),
    KNOB("knob"),
    METAL_CAP("metal_cap"),
    PILL_HANDLE("pill_handle"),
    DIAMOND("diamond"),
    HEART("heart"),
    STAR("star"),
    MUSIC_NOTE("music_note"),
    PAW("paw"),
    PHOTO("photo"),
    DRAWING("drawing");

    companion object {
        fun fromKey(key: String?): CustomThumbStyle =
            entries.firstOrNull { it.storageKey == key } ?: NONE
    }
}

enum class CustomFillSurface(val storageKey: String) {
    FLAT("flat"),
    WAVE("wave"),
    LASER("laser"),
    SEGMENTS("segments"),
    DOTS("dots");

    companion object {
        fun fromKey(key: String?): CustomFillSurface =
            entries.firstOrNull { it.storageKey == key } ?: FLAT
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
 * Supports shapes, HSV colors, 5 liquid surface FX, glass/neon polish, 11 custom thumb styles
 * (including photo avatar & finger-drawn charm), photo pinch-zoom/pan framing, and full finger drawing.
 */
data class CustomSliderConfig(
    val widthDp: Int = 46,
    val cornerRadiusDp: Int = 22,
    val shape: CustomSliderShape = CustomSliderShape.ROUNDED,
    val indicator: CustomSliderIndicator = CustomSliderIndicator.GLOW_BAR,
    val fillSurface: CustomFillSurface = CustomFillSurface.FLAT,
    val glassHighlight: Boolean = false,
    val neonGlow: Boolean = false,
    val fillTopArgb: Long = 0xFF38BDF8,
    val fillBottomArgb: Long = 0xFF8B5CF6,
    val trackArgb: Long = 0xFF1A1E28,
    val trackAlpha: Float = 0.84f,
    val borderWidthDp: Float = 1.0f,
    val borderArgb: Long = 0x88FFFFFF,
    // Photo layer + interactive pan/zoom framing + vignette
    val photoEnabled: Boolean = false,
    val photoMode: CustomImageMode = CustomImageMode.FILL_REVEAL,
    val photoAlpha: Float = 0.94f,
    val photoScale: Float = 1.0f,
    val photoOffsetX: Float = 0f,
    val photoOffsetY: Float = 0f,
    val photoVignette: Float = 0f,
    val photoVersion: Long = 0L,
    // Hand-drawn slider body artwork layer
    val drawingEnabled: Boolean = false,
    val drawingMode: CustomImageMode = CustomImageMode.FILL_REVEAL,
    val drawingAlpha: Float = 1.0f,
    val drawingVersion: Long = 0L,
    // Customizable Thumb / Handle (推杆)
    val thumbStyle: CustomThumbStyle = CustomThumbStyle.NONE,
    val thumbSizeDp: Int = 24,
    val thumbArgb: Long = 0xFFFFFFFF,
    val thumbGlow: Boolean = true,
    val thumbPhotoVersion: Long = 0L,
    val thumbDrawingVersion: Long = 0L,
) {
    val clampedWidthDp: Int get() = widthDp.coerceIn(24, 58)
    val clampedCornerDp: Int get() = cornerRadiusDp.coerceIn(0, 29)
    val clampedBorderDp: Float get() = borderWidthDp.coerceIn(0f, 3.0f)
    val clampedTrackAlpha: Float get() = trackAlpha.coerceIn(0.15f, 1.0f)
    val clampedPhotoAlpha: Float get() = photoAlpha.coerceIn(0.25f, 1.0f)
    val clampedPhotoScale: Float get() = photoScale.coerceIn(1.0f, 3.0f)
    val clampedPhotoOffsetX: Float get() = photoOffsetX.coerceIn(-1f, 1f)
    val clampedPhotoOffsetY: Float get() = photoOffsetY.coerceIn(-1f, 1f)
    val clampedPhotoVignette: Float get() = photoVignette.coerceIn(0f, 0.65f)
    val clampedDrawingAlpha: Float get() = drawingAlpha.coerceIn(0.25f, 1.0f)
    val clampedThumbSizeDp: Int get() = thumbSizeDp.coerceIn(16, 38)

    /** Resolves effective thumb style, gracefully upgrading legacy v2.1.0 indicator=KNOB configs. */
    val effectiveThumbStyle: CustomThumbStyle
        get() = if (thumbStyle != CustomThumbStyle.NONE) {
            thumbStyle
        } else if (indicator == CustomSliderIndicator.KNOB) {
            CustomThumbStyle.KNOB
        } else {
            CustomThumbStyle.NONE
        }
}

/** Named user-saved DIY slider skin in the multi-skin library. */
data class CustomSliderSkin(
    val id: String,
    val name: String,
    val config: CustomSliderConfig = CustomSliderConfig(),
) {
    companion object {
        const val DEFAULT_SKIN_ID = "default"
    }
}

/**
 * Helper encoding/decoding per-app slider style references stored inside [AppAudioRule.sliderStyleRef]:
 * - null -> follow global style
 * - "style:<storageKey>" -> built-in style
 * - "skin:<skinId>" -> specific saved DIY skin
 */
sealed interface ResolvedAppSliderStyle {
    data object FollowGlobal : ResolvedAppSliderStyle
    data class BuiltIn(val style: OverlaySliderStyle) : ResolvedAppSliderStyle
    data class CustomSkin(val skinId: String) : ResolvedAppSliderStyle
}

object AppSliderStyleRef {
    private const val PREFIX_STYLE = "style:"
    private const val PREFIX_SKIN = "skin:"

    fun forBuiltIn(style: OverlaySliderStyle): String = "$PREFIX_STYLE${style.storageKey}"

    fun forSkin(skinId: String): String = "$PREFIX_SKIN$skinId"

    fun parse(raw: String?): ResolvedAppSliderStyle {
        if (raw.isNullOrBlank()) return ResolvedAppSliderStyle.FollowGlobal
        return when {
            raw.startsWith(PREFIX_SKIN) -> {
                val id = raw.removePrefix(PREFIX_SKIN).trim()
                if (id.isNotEmpty()) ResolvedAppSliderStyle.CustomSkin(id) else ResolvedAppSliderStyle.FollowGlobal
            }
            raw.startsWith(PREFIX_STYLE) -> {
                val key = raw.removePrefix(PREFIX_STYLE).trim()
                val match = OverlaySliderStyle.entries.firstOrNull { it.storageKey == key }
                if (match != null) ResolvedAppSliderStyle.BuiltIn(match) else ResolvedAppSliderStyle.FollowGlobal
            }
            else -> ResolvedAppSliderStyle.FollowGlobal
        }
    }
}

/** Curated one-tap inspiration templates to jumpstart DIY customization inside the Studio. */
object CustomSliderTemplates {
    fun crystalPaw(): CustomSliderConfig = CustomSliderConfig(
        widthDp = 48,
        cornerRadiusDp = 24,
        shape = CustomSliderShape.ROUNDED,
        indicator = CustomSliderIndicator.NONE,
        fillSurface = CustomFillSurface.WAVE,
        glassHighlight = true,
        neonGlow = false,
        fillTopArgb = 0xFFFF9EC4,
        fillBottomArgb = 0xFFA78BFA,
        trackArgb = 0xFF1F1B2E,
        trackAlpha = 0.72f,
        borderWidthDp = 1.2f,
        borderArgb = 0xB8FFFFFF,
        thumbStyle = CustomThumbStyle.PAW,
        thumbSizeDp = 28,
        thumbArgb = 0xFFFFF1F6,
        thumbGlow = true,
    )

    fun cyberLaser(): CustomSliderConfig = CustomSliderConfig(
        widthDp = 44,
        cornerRadiusDp = 12,
        shape = CustomSliderShape.CHAMFER,
        indicator = CustomSliderIndicator.NONE,
        fillSurface = CustomFillSurface.LASER,
        glassHighlight = false,
        neonGlow = true,
        fillTopArgb = 0xFF00F0FF,
        fillBottomArgb = 0xFFFF2E97,
        trackArgb = 0xFF0B0E18,
        trackAlpha = 0.90f,
        borderWidthDp = 1.4f,
        borderArgb = 0xCC00F0FF,
        thumbStyle = CustomThumbStyle.DIAMOND,
        thumbSizeDp = 22,
        thumbArgb = 0xFF00F0FF,
        thumbGlow = true,
    )

    fun blackGoldFader(): CustomSliderConfig = CustomSliderConfig(
        widthDp = 46,
        cornerRadiusDp = 14,
        shape = CustomSliderShape.ROUNDED,
        indicator = CustomSliderIndicator.GAUGE_TICKS,
        fillSurface = CustomFillSurface.FLAT,
        glassHighlight = false,
        neonGlow = false,
        fillTopArgb = 0xFFF59E0B,
        fillBottomArgb = 0xFFB45309,
        trackArgb = 0xFF12141A,
        trackAlpha = 0.94f,
        borderWidthDp = 1.0f,
        borderArgb = 0x88F59E0B,
        thumbStyle = CustomThumbStyle.METAL_CAP,
        thumbSizeDp = 28,
        thumbArgb = 0xFFFDE68A,
        thumbGlow = true,
    )

    fun ledCrystal(): CustomSliderConfig = CustomSliderConfig(
        widthDp = 46,
        cornerRadiusDp = 20,
        shape = CustomSliderShape.PILL_NOTCH,
        indicator = CustomSliderIndicator.NONE,
        fillSurface = CustomFillSurface.SEGMENTS,
        glassHighlight = true,
        neonGlow = true,
        fillTopArgb = 0xFF34D399,
        fillBottomArgb = 0xFF38BDF8,
        trackArgb = 0xFF101824,
        trackAlpha = 0.85f,
        borderWidthDp = 1.1f,
        borderArgb = 0x9934D399,
        thumbStyle = CustomThumbStyle.STAR,
        thumbSizeDp = 24,
        thumbArgb = 0xFFFFFFFF,
        thumbGlow = true,
    )
}

object CustomSliderCodec {

    fun toJson(config: CustomSliderConfig): JSONObject {
        return JSONObject().apply {
            put("widthDp", config.clampedWidthDp)
            put("cornerRadiusDp", config.clampedCornerDp)
            put("shape", config.shape.storageKey)
            put("indicator", config.indicator.storageKey)
            put("fillSurface", config.fillSurface.storageKey)
            put("glassHighlight", config.glassHighlight)
            put("neonGlow", config.neonGlow)
            put("fillTopArgb", config.fillTopArgb)
            put("fillBottomArgb", config.fillBottomArgb)
            put("trackArgb", config.trackArgb)
            put("trackAlpha", config.clampedTrackAlpha.toDouble())
            put("borderWidthDp", config.clampedBorderDp.toDouble())
            put("borderArgb", config.borderArgb)
            put("photoEnabled", config.photoEnabled)
            put("photoMode", config.photoMode.storageKey)
            put("photoAlpha", config.clampedPhotoAlpha.toDouble())
            put("photoScale", config.clampedPhotoScale.toDouble())
            put("photoOffsetX", config.clampedPhotoOffsetX.toDouble())
            put("photoOffsetY", config.clampedPhotoOffsetY.toDouble())
            put("photoVignette", config.clampedPhotoVignette.toDouble())
            put("photoVersion", config.photoVersion)
            put("drawingEnabled", config.drawingEnabled)
            put("drawingMode", config.drawingMode.storageKey)
            put("drawingAlpha", config.clampedDrawingAlpha.toDouble())
            put("drawingVersion", config.drawingVersion)
            put("thumbStyle", config.thumbStyle.storageKey)
            put("thumbSizeDp", config.clampedThumbSizeDp)
            put("thumbArgb", config.thumbArgb)
            put("thumbGlow", config.thumbGlow)
            put("thumbPhotoVersion", config.thumbPhotoVersion)
            put("thumbDrawingVersion", config.thumbDrawingVersion)
        }
    }

    fun fromJson(obj: JSONObject): CustomSliderConfig {
        return CustomSliderConfig(
            widthDp = obj.optInt("widthDp", 46).coerceIn(24, 58),
            cornerRadiusDp = obj.optInt("cornerRadiusDp", 22).coerceIn(0, 29),
            shape = CustomSliderShape.fromKey(obj.optString("shape")),
            indicator = CustomSliderIndicator.fromKey(obj.optString("indicator")),
            fillSurface = CustomFillSurface.fromKey(obj.optString("fillSurface")),
            glassHighlight = obj.optBoolean("glassHighlight", false),
            neonGlow = obj.optBoolean("neonGlow", false),
            fillTopArgb = obj.optLong("fillTopArgb", 0xFF38BDF8),
            fillBottomArgb = obj.optLong("fillBottomArgb", 0xFF8B5CF6),
            trackArgb = obj.optLong("trackArgb", 0xFF1A1E28),
            trackAlpha = obj.optDouble("trackAlpha", 0.84).toFloat().coerceIn(0.15f, 1.0f),
            borderWidthDp = obj.optDouble("borderWidthDp", 1.0).toFloat().coerceIn(0f, 3.0f),
            borderArgb = obj.optLong("borderArgb", 0x88FFFFFF),
            photoEnabled = obj.optBoolean("photoEnabled", false),
            photoMode = CustomImageMode.fromKey(obj.optString("photoMode")),
            photoAlpha = obj.optDouble("photoAlpha", 0.94).toFloat().coerceIn(0.25f, 1.0f),
            photoScale = obj.optDouble("photoScale", 1.0).toFloat().coerceIn(1.0f, 3.0f),
            photoOffsetX = obj.optDouble("photoOffsetX", 0.0).toFloat().coerceIn(-1f, 1f),
            photoOffsetY = obj.optDouble("photoOffsetY", 0.0).toFloat().coerceIn(-1f, 1f),
            photoVignette = obj.optDouble("photoVignette", 0.0).toFloat().coerceIn(0f, 0.65f),
            photoVersion = obj.optLong("photoVersion", 0L),
            drawingEnabled = obj.optBoolean("drawingEnabled", false),
            drawingMode = CustomImageMode.fromKey(obj.optString("drawingMode")),
            drawingAlpha = obj.optDouble("drawingAlpha", 1.0).toFloat().coerceIn(0.25f, 1.0f),
            drawingVersion = obj.optLong("drawingVersion", 0L),
            thumbStyle = CustomThumbStyle.fromKey(obj.optString("thumbStyle")),
            thumbSizeDp = obj.optInt("thumbSizeDp", 24).coerceIn(16, 38),
            thumbArgb = obj.optLong("thumbArgb", 0xFFFFFFFF),
            thumbGlow = obj.optBoolean("thumbGlow", true),
            thumbPhotoVersion = obj.optLong("thumbPhotoVersion", 0L),
            thumbDrawingVersion = obj.optLong("thumbDrawingVersion", 0L),
        )
    }

    fun encode(config: CustomSliderConfig): String = toJson(config).toString()

    fun decode(raw: String?): CustomSliderConfig {
        if (raw.isNullOrBlank()) return CustomSliderConfig()
        return runCatching { fromJson(JSONObject(raw)) }.getOrDefault(CustomSliderConfig())
    }

    fun encodeSkins(skins: List<CustomSliderSkin>): String {
        val arr = JSONArray()
        for (skin in skins) {
            arr.put(
                JSONObject().apply {
                    put("id", skin.id)
                    put("name", skin.name)
                    put("config", toJson(skin.config))
                },
            )
        }
        return arr.toString()
    }

    fun decodeSkins(raw: String?, legacySingleRaw: String? = null, defaultName: String = "My Slider"): List<CustomSliderSkin> {
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching {
                val arr = JSONArray(raw)
                val list = ArrayList<CustomSliderSkin>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name").takeIf { it.isNotBlank() } ?: defaultName
                    val cfgObj = obj.optJSONObject("config") ?: JSONObject()
                    list.add(CustomSliderSkin(id = id, name = name, config = fromJson(cfgObj)))
                }
                list
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }
        val migratedConfig = decode(legacySingleRaw)
        return listOf(
            CustomSliderSkin(
                id = CustomSliderSkin.DEFAULT_SKIN_ID,
                name = defaultName,
                config = migratedConfig,
            ),
        )
    }

    private const val RECIPE_PREFIX = "SM2:"

    /**
     * Encodes a portable, privacy-safe DIY slider recipe string (`SM2:...`) containing
     * shape, colors, fill FX, glass/neon, and vector thumb style (never includes personal photos).
     */
    fun encodeRecipe(name: String, config: CustomSliderConfig): String {
        val portableThumb = when (config.effectiveThumbStyle) {
            CustomThumbStyle.PHOTO,
            CustomThumbStyle.DRAWING,
            -> CustomThumbStyle.KNOB
            else -> config.effectiveThumbStyle
        }
        val clean = config.copy(
            photoEnabled = false,
            photoVersion = 0L,
            drawingEnabled = false,
            drawingVersion = 0L,
            thumbStyle = portableThumb,
            thumbPhotoVersion = 0L,
            thumbDrawingVersion = 0L,
        )
        val payload = JSONObject().apply {
            put("v", 2)
            put("name", name.trim().take(16).ifBlank { "Shared Skin" })
            put("cfg", toJson(clean))
        }.toString()
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.toByteArray(Charsets.UTF_8))
        return "$RECIPE_PREFIX$encoded"
    }

    /** Decodes a shared `SM2:...` recipe string into (skinName, config), or null if malformed. */
    fun decodeRecipe(raw: String?): Pair<String, CustomSliderConfig>? {
        val trimmed = raw?.trim().orEmpty()
        if (!trimmed.startsWith(RECIPE_PREFIX, ignoreCase = false)) return null
        val b64 = trimmed.removePrefix(RECIPE_PREFIX).trim()
        if (b64.isEmpty() || b64.length > 4096) return null
        return runCatching {
            val jsonStr = String(Base64.getUrlDecoder().decode(b64), Charsets.UTF_8)
            val root = JSONObject(jsonStr)
            val cfgObj = root.optJSONObject("cfg") ?: return null
            val name = root.optString("name").trim().take(16).ifBlank { "Shared Skin" }
            val parsed = fromJson(cfgObj).copy(
                photoEnabled = false,
                photoVersion = 0L,
                drawingEnabled = false,
                drawingVersion = 0L,
                thumbPhotoVersion = 0L,
                thumbDrawingVersion = 0L,
            )
            name to parsed
        }.getOrNull()
    }
}
