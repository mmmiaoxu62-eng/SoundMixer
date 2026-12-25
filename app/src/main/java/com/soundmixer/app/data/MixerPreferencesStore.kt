package com.soundmixer.app.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.mixerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sound_mixer_preferences",
)

/**
 * Local DataStore persistence for per-app volume presets and an audit set of packages
 * whose TAKE_AUDIO_FOCUS appop was modified (so Reset All leaves zero system residue).
 */
class MixerPreferencesStore(private val context: Context) {

    val rulesFlow: Flow<Map<String, AppAudioRule>> = context.mixerDataStore.data.map { prefs ->
        parseRulesJson(prefs[KEY_RULES_JSON])
    }

    val focusModifiedPackagesFlow: Flow<Set<String>> = context.mixerDataStore.data.map { prefs ->
        prefs[KEY_FOCUS_MODIFIED_PACKAGES].orEmpty()
    }

    /**
     * Controls whether VolumeKeyAccessibilityService intercepts hardware volume keys
     * (even when the system accessibility service itself is enabled). Defaults to true.
     */
    val volumeKeyOverlayEnabledFlow: Flow<Boolean> = context.mixerDataStore.data.map { prefs ->
        prefs[KEY_VOLUME_KEY_OVERLAY_ENABLED] ?: true
    }

    /**
     * When true, hardware volume keys adjust the foreground audio-playing app's volume first
     * (leaving background music untouched); falls back to system Media if foreground app is silent.
     */
    val volumeKeyForegroundAppFlow: Flow<Boolean> = context.mixerDataStore.data.map { prefs ->
        prefs[KEY_VOLUME_KEY_FOREGROUND_APP] ?: false
    }

    suspend fun setVolumeKeyForegroundApp(enabled: Boolean) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_VOLUME_KEY_FOREGROUND_APP] = enabled
        }
    }

    suspend fun setVolumeKeyOverlayEnabled(enabled: Boolean) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_VOLUME_KEY_OVERLAY_ENABLED] = enabled
        }
    }

    val overlayAppearanceFlow: Flow<OverlayAppearanceConfig> = context.mixerDataStore.data.map { prefs ->
        OverlayAppearanceConfig(
            style = OverlaySliderStyle.fromKey(prefs[KEY_OVERLAY_STYLE]),
            side = OverlayEdgeSide.fromKey(prefs[KEY_OVERLAY_SIDE]),
            verticalPositionPercent = (prefs[KEY_OVERLAY_VERTICAL_POS] ?: 50).coerceIn(10, 90),
            excludeFromRecents = prefs[KEY_EXCLUDE_FROM_RECENTS] ?: false,
            themeMode = OverlayThemeMode.fromKey(prefs[KEY_OVERLAY_THEME_MODE]),
            appThemeMode = AppThemeMode.fromKey(prefs[KEY_APP_THEME_MODE]),
            accentPreset = OverlayAccentPreset.fromKey(prefs[KEY_OVERLAY_ACCENT_PRESET]),
            useAppIconAccent = prefs[KEY_OVERLAY_APP_ICON_ACCENT] ?: true,
            enableHaptics = prefs[KEY_OVERLAY_HAPTICS] ?: true,
            autoDismissDelayMs = (prefs[KEY_OVERLAY_AUTO_DISMISS_MS]
                ?: OverlayAppearanceConfig.DEFAULT_AUTO_DISMISS_MS)
                .coerceIn(
                    OverlayAppearanceConfig.MIN_AUTO_DISMISS_MS,
                    OverlayAppearanceConfig.MAX_AUTO_DISMISS_MS,
                ),
        )
    }

    val customScenesFlow: Flow<List<VolumeScene>> = context.mixerDataStore.data.map { prefs ->
        VolumeSceneCodec.decodeList(prefs[KEY_CUSTOM_SCENES_JSON])
    }

    val customSkinsFlow: Flow<List<CustomSliderSkin>> = context.mixerDataStore.data.map { prefs ->
        CustomSliderCodec.decodeSkins(
            raw = prefs[KEY_CUSTOM_SKINS_JSON],
            legacySingleRaw = prefs[KEY_CUSTOM_SLIDER_JSON],
        )
    }

    val activeCustomSkinIdFlow: Flow<String> = context.mixerDataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_CUSTOM_SKIN_ID] ?: CustomSliderSkin.DEFAULT_SKIN_ID
    }

    val autoCheckUpdatesFlow: Flow<Boolean> = context.mixerDataStore.data.map { prefs ->
        prefs[KEY_AUTO_CHECK_UPDATES] ?: true
    }

    val lastUpdateCheckMsFlow: Flow<Long> = context.mixerDataStore.data.map { prefs ->
        prefs[KEY_LAST_UPDATE_CHECK_MS] ?: 0L
    }

    val ignoredUpdateVersionFlow: Flow<String> = context.mixerDataStore.data.map { prefs ->
        prefs[KEY_IGNORED_UPDATE_VERSION].orEmpty()
    }

    suspend fun setOverlayStyle(style: OverlaySliderStyle) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_STYLE] = style.storageKey
        }
    }

    suspend fun setOverlaySide(side: OverlayEdgeSide) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_SIDE] = side.storageKey
        }
    }

    suspend fun setOverlayVerticalPercent(percent: Int) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_VERTICAL_POS] = percent.coerceIn(10, 90)
        }
    }

    suspend fun setExcludeFromRecents(exclude: Boolean) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_EXCLUDE_FROM_RECENTS] = exclude
        }
    }

    suspend fun setOverlayThemeMode(mode: OverlayThemeMode) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_THEME_MODE] = mode.storageKey
        }
    }

    suspend fun setAppThemeMode(mode: AppThemeMode) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_APP_THEME_MODE] = mode.storageKey
        }
    }

    suspend fun setOverlayAccentPreset(preset: OverlayAccentPreset) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_ACCENT_PRESET] = preset.storageKey
        }
    }

    suspend fun setUseAppIconAccent(enabled: Boolean) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_APP_ICON_ACCENT] = enabled
        }
    }

    suspend fun setEnableHaptics(enabled: Boolean) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_HAPTICS] = enabled
        }
    }

    suspend fun setOverlayAutoDismissMs(delayMs: Long) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_OVERLAY_AUTO_DISMISS_MS] = delayMs.coerceIn(
                OverlayAppearanceConfig.MIN_AUTO_DISMISS_MS,
                OverlayAppearanceConfig.MAX_AUTO_DISMISS_MS,
            )
        }
    }

    suspend fun upsertCustomScene(scene: VolumeScene) {
        context.mixerDataStore.edit { prefs ->
            val current = VolumeSceneCodec.decodeList(prefs[KEY_CUSTOM_SCENES_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == scene.id }
            val clean = scene.copy(isBuiltIn = false)
            if (idx >= 0) {
                current[idx] = clean
            } else {
                current.add(clean)
            }
            prefs[KEY_CUSTOM_SCENES_JSON] = VolumeSceneCodec.encodeList(current)
        }
    }

    suspend fun deleteCustomScene(sceneId: String) {
        context.mixerDataStore.edit { prefs ->
            val updated = VolumeSceneCodec.decodeList(prefs[KEY_CUSTOM_SCENES_JSON])
                .filterNot { it.id == sceneId }
            prefs[KEY_CUSTOM_SCENES_JSON] = VolumeSceneCodec.encodeList(updated)
        }
    }

    suspend fun setCustomSkins(skins: List<CustomSliderSkin>) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_CUSTOM_SKINS_JSON] = CustomSliderCodec.encodeSkins(skins)
        }
    }

    suspend fun setActiveCustomSkinId(skinId: String) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_ACTIVE_CUSTOM_SKIN_ID] = skinId
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_AUTO_CHECK_UPDATES] = enabled
        }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_LAST_UPDATE_CHECK_MS] = timestampMs
        }
    }

    suspend fun setIgnoredUpdateVersion(versionName: String) {
        context.mixerDataStore.edit { prefs ->
            prefs[KEY_IGNORED_UPDATE_VERSION] = versionName
        }
    }

    suspend fun upsertRule(
        packageName: String,
        transform: (AppAudioRule) -> AppAudioRule,
    ): AppAudioRule {
        var resulting = AppAudioRule(packageName = packageName)
        context.mixerDataStore.edit { prefs ->
            val map = parseRulesJson(prefs[KEY_RULES_JSON]).toMutableMap()
            val current = map[packageName] ?: AppAudioRule(packageName = packageName)
            val transformed = transform(current)
            val updated = transformed.copy(
                packageName = packageName,
                volumePercent = transformed.volumePercent.coerceIn(0, 100),
            )
            resulting = updated
            if (updated.isDefault) {
                map.remove(packageName)
            } else {
                map[packageName] = updated
            }
            prefs[KEY_RULES_JSON] = encodeRulesJson(map)

            val focusSet = prefs[KEY_FOCUS_MODIFIED_PACKAGES].orEmpty().toMutableSet()
            if (updated.ignoreAudioFocus) {
                focusSet.add(packageName)
            } else {
                focusSet.remove(packageName)
            }
            prefs[KEY_FOCUS_MODIFIED_PACKAGES] = focusSet
        }
        return resulting
    }

    suspend fun removeRule(packageName: String, keepFocusAudit: Boolean = false) {
        context.mixerDataStore.edit { prefs ->
            val map = parseRulesJson(prefs[KEY_RULES_JSON]).toMutableMap()
            map.remove(packageName)
            prefs[KEY_RULES_JSON] = encodeRulesJson(map)

            if (!keepFocusAudit) {
                val focusSet = prefs[KEY_FOCUS_MODIFIED_PACKAGES].orEmpty().toMutableSet()
                focusSet.remove(packageName)
                prefs[KEY_FOCUS_MODIFIED_PACKAGES] = focusSet
            }
        }
    }

    suspend fun clearAll(remainingPendingFocusPackages: Set<String> = emptySet()) {
        context.mixerDataStore.edit { prefs ->
            prefs.remove(KEY_RULES_JSON)
            if (remainingPendingFocusPackages.isEmpty()) {
                prefs.remove(KEY_FOCUS_MODIFIED_PACKAGES)
            } else {
                prefs[KEY_FOCUS_MODIFIED_PACKAGES] = remainingPendingFocusPackages
            }
        }
    }

    private fun parseRulesJson(raw: String?): Map<String, AppAudioRule> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val map = LinkedHashMap<String, AppAudioRule>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val obj = root.optJSONObject(pkg) ?: continue
                map[pkg] = AppAudioRule(
                    packageName = pkg,
                    volumePercent = obj.optInt("volumePercent", 100).coerceIn(0, 100),
                    isMuted = obj.optBoolean("isMuted", false),
                    ignoreAudioFocus = obj.optBoolean("ignoreAudioFocus", false),
                    useDynamicsFallback = obj.optBoolean("useDynamicsFallback", false),
                    sliderStyleRef = obj.optString("sliderStyleRef").takeIf { it.isNotBlank() },
                )
            }
            map
        }.onFailure {
            Log.w(TAG, "Failed to parse stored rules JSON, falling back to empty", it)
        }.getOrDefault(emptyMap())
    }

    private fun encodeRulesJson(rules: Map<String, AppAudioRule>): String {
        val root = JSONObject()
        for ((pkg, rule) in rules) {
            val obj = JSONObject().apply {
                put("volumePercent", rule.normalizedVolumePercent)
                put("isMuted", rule.isMuted)
                put("ignoreAudioFocus", rule.ignoreAudioFocus)
                put("useDynamicsFallback", rule.useDynamicsFallback)
                if (!rule.sliderStyleRef.isNullOrBlank()) {
                    put("sliderStyleRef", rule.sliderStyleRef)
                }
            }
            root.put(pkg, obj)
        }
        return root.toString()
    }

    companion object {
        private const val TAG = "MixerPreferencesStore"
        private val KEY_RULES_JSON = stringPreferencesKey("app_audio_rules_json")
        private val KEY_FOCUS_MODIFIED_PACKAGES = stringSetPreferencesKey("focus_modified_packages")
        private val KEY_VOLUME_KEY_OVERLAY_ENABLED = booleanPreferencesKey("volume_key_overlay_enabled")
        private val KEY_VOLUME_KEY_FOREGROUND_APP = booleanPreferencesKey("volume_key_foreground_app")
        private val KEY_OVERLAY_STYLE = stringPreferencesKey("overlay_slider_style")
        private val KEY_OVERLAY_SIDE = stringPreferencesKey("overlay_edge_side")
        private val KEY_OVERLAY_VERTICAL_POS = intPreferencesKey("overlay_vertical_position")
        private val KEY_EXCLUDE_FROM_RECENTS = booleanPreferencesKey("exclude_from_recents")
        private val KEY_OVERLAY_THEME_MODE = stringPreferencesKey("overlay_theme_mode")
        private val KEY_APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        private val KEY_OVERLAY_ACCENT_PRESET = stringPreferencesKey("overlay_accent_preset")
        private val KEY_OVERLAY_APP_ICON_ACCENT = booleanPreferencesKey("overlay_app_icon_accent")
        private val KEY_OVERLAY_HAPTICS = booleanPreferencesKey("overlay_haptics")
        private val KEY_OVERLAY_AUTO_DISMISS_MS = longPreferencesKey("overlay_auto_dismiss_ms")
        private val KEY_CUSTOM_SCENES_JSON = stringPreferencesKey("custom_volume_scenes_json")
        private val KEY_CUSTOM_SLIDER_JSON = stringPreferencesKey("custom_slider_config_json")
        private val KEY_CUSTOM_SKINS_JSON = stringPreferencesKey("custom_slider_skins_json")
        private val KEY_ACTIVE_CUSTOM_SKIN_ID = stringPreferencesKey("active_custom_skin_id")
        private val KEY_AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        private val KEY_LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        private val KEY_IGNORED_UPDATE_VERSION = stringPreferencesKey("ignored_update_version")
    }
}
