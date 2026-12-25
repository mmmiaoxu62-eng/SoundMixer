package com.soundmixer.app.data

import android.media.AudioManager
import org.json.JSONArray
import org.json.JSONObject

enum class SceneIconKey(val storageKey: String) {
    TUNE("tune"),
    GAME("game"),
    MUSIC("music"),
    BEDTIME("bedtime"),
    MUTE("mute"),
    WORK("work");

    companion object {
        fun fromKey(key: String?): SceneIconKey =
            entries.firstOrNull { it.storageKey == key } ?: TUNE
    }
}

/**
 * One-tap volume scene preset capable of adjusting system Media volume, Ringer mode,
 * active apps, and saved per-app rules (volume, mute, simultaneous audio focus) in one tap.
 */
data class VolumeScene(
    val id: String,
    val name: String,
    val iconKey: SceneIconKey = SceneIconKey.TUNE,
    /** Optional target system Media volume percent (0..100). Null = leave untouched. */
    val mediaVolumePercent: Int? = null,
    /** Optional AudioManager.RINGER_MODE_* value. Null = leave untouched. */
    val ringerMode: Int? = null,
    /** When true, mutes every currently active audio app immediately. */
    val muteAllActive: Boolean = false,
    /** Optional uniform volume percent (0..100) applied to all currently active apps. */
    val activeAppVolumePercent: Int? = null,
    /** Explicit per-app audio rules saved inside this scene (for custom user snapshots). */
    val appRules: Map<String, AppAudioRule> = emptyMap(),
    val isBuiltIn: Boolean = false,
) {
    companion object {
        const val ID_STEALTH = "builtin_stealth"
        const val ID_NIGHT = "builtin_night"
        const val ID_RESTORE_ACTIVE = "builtin_restore_active"

        fun builtInScenes(
            stealthName: String,
            nightName: String,
            restoreName: String,
        ): List<VolumeScene> = listOf(
            VolumeScene(
                id = ID_STEALTH,
                name = stealthName,
                iconKey = SceneIconKey.MUTE,
                mediaVolumePercent = 0,
                ringerMode = AudioManager.RINGER_MODE_VIBRATE,
                muteAllActive = true,
                isBuiltIn = true,
            ),
            VolumeScene(
                id = ID_NIGHT,
                name = nightName,
                iconKey = SceneIconKey.BEDTIME,
                mediaVolumePercent = 25,
                activeAppVolumePercent = 45,
                isBuiltIn = true,
            ),
            VolumeScene(
                id = ID_RESTORE_ACTIVE,
                name = restoreName,
                iconKey = SceneIconKey.TUNE,
                activeAppVolumePercent = 100,
                isBuiltIn = true,
            ),
        )
    }
}

object VolumeSceneCodec {

    fun encodeList(scenes: List<VolumeScene>): String {
        val arr = JSONArray()
        for (scene in scenes) {
            if (scene.isBuiltIn) continue
            val obj = JSONObject().apply {
                put("id", scene.id)
                put("name", scene.name)
                put("iconKey", scene.iconKey.storageKey)
                if (scene.mediaVolumePercent != null) put("mediaVolumePercent", scene.mediaVolumePercent)
                if (scene.ringerMode != null) put("ringerMode", scene.ringerMode)
                put("muteAllActive", scene.muteAllActive)
                if (scene.activeAppVolumePercent != null) put("activeAppVolumePercent", scene.activeAppVolumePercent)
                val rulesObj = JSONObject()
                for ((pkg, rule) in scene.appRules) {
                    rulesObj.put(
                        pkg,
                        JSONObject().apply {
                            put("volumePercent", rule.normalizedVolumePercent)
                            put("isMuted", rule.isMuted)
                            put("ignoreAudioFocus", rule.ignoreAudioFocus)
                            put("useDynamicsFallback", rule.useDynamicsFallback)
                        },
                    )
                }
                put("appRules", rulesObj)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeList(raw: String?): List<VolumeScene> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = ArrayList<VolumeScene>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                val mediaPct = if (obj.has("mediaVolumePercent") && !obj.isNull("mediaVolumePercent")) {
                    obj.optInt("mediaVolumePercent").coerceIn(0, 100)
                } else {
                    null
                }
                val ringer = if (obj.has("ringerMode") && !obj.isNull("ringerMode")) {
                    obj.optInt("ringerMode")
                } else {
                    null
                }
                val activePct = if (obj.has("activeAppVolumePercent") && !obj.isNull("activeAppVolumePercent")) {
                    obj.optInt("activeAppVolumePercent").coerceIn(0, 100)
                } else {
                    null
                }
                val rulesMap = LinkedHashMap<String, AppAudioRule>()
                val rulesObj = obj.optJSONObject("appRules")
                if (rulesObj != null) {
                    val keys = rulesObj.keys()
                    while (keys.hasNext()) {
                        val pkg = keys.next()
                        val rObj = rulesObj.optJSONObject(pkg) ?: continue
                        rulesMap[pkg] = AppAudioRule(
                            packageName = pkg,
                            volumePercent = rObj.optInt("volumePercent", 100).coerceIn(0, 100),
                            isMuted = rObj.optBoolean("isMuted", false),
                            ignoreAudioFocus = rObj.optBoolean("ignoreAudioFocus", false),
                            useDynamicsFallback = rObj.optBoolean("useDynamicsFallback", false),
                        )
                    }
                }
                result.add(
                    VolumeScene(
                        id = id,
                        name = name,
                        iconKey = SceneIconKey.fromKey(obj.optString("iconKey")),
                        mediaVolumePercent = mediaPct,
                        ringerMode = ringer,
                        muteAllActive = obj.optBoolean("muteAllActive", false),
                        activeAppVolumePercent = activePct,
                        appRules = rulesMap,
                        isBuiltIn = false,
                    ),
                )
            }
            result
        }.getOrDefault(emptyList())
    }
}
