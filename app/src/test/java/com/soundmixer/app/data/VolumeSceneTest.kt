package com.soundmixer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeSceneTest {

    @Test
    fun iconKeyParsesAndFallsBackToTune() {
        SceneIconKey.entries.forEach { key ->
            assertEquals(key, SceneIconKey.fromKey(key.storageKey))
        }
        assertEquals(SceneIconKey.TUNE, SceneIconKey.fromKey("nonexistent"))
        assertEquals(SceneIconKey.TUNE, SceneIconKey.fromKey(null))
    }

    @Test
    fun builtInScenesContainExpectedThreeTemplates() {
        val builtIns = VolumeScene.builtInScenes("Stealth", "Night", "Restore")
        assertEquals(3, builtIns.size)
        assertTrue(builtIns.all { it.isBuiltIn })
        assertEquals(0, builtIns[0].mediaVolumePercent)
        assertTrue(builtIns[0].muteAllActive)
        assertEquals(25, builtIns[1].mediaVolumePercent)
        assertEquals(45, builtIns[1].activeAppVolumePercent)
        assertEquals(100, builtIns[2].activeAppVolumePercent)
    }
}
