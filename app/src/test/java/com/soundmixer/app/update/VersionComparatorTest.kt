package com.soundmixer.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun comparesSemanticVersionsAccurately() {
        assertTrue(VersionComparator.isNewer("v2.0.1", "2.0.0"))
        assertTrue(VersionComparator.isNewer("2.1.0", "2.0.9"))
        assertTrue(VersionComparator.isNewer("v3.0", "2.9.9"))
        assertFalse(VersionComparator.isNewer("v2.0.0", "2.0.0"))
        assertFalse(VersionComparator.isNewer("v1.9.9", "2.0.0"))
        assertFalse(VersionComparator.isNewer("2.0.0", "2.0.0-debug"))
    }

    @Test
    fun normalizesPrefixAndSuffixes() {
        assertEquals("2.1.3", VersionComparator.normalize("v2.1.3"))
        assertEquals("2.1.3", VersionComparator.normalize("V2.1.3-beta1"))
        assertEquals(listOf(2, 1, 3), VersionComparator.parseParts("v2.1.3+build4"))
    }

    @Test
    fun updateManagerAcceptsOnlyValidHttpsUrls() {
        assertTrue(GitHubUpdateManager.isSafeHttpsUrl("https://api.github.com/repos/a/b/releases/latest"))
        assertTrue(GitHubUpdateManager.isSafeHttpsUrl("https://objects.githubusercontent.com/file.apk"))
        assertFalse(GitHubUpdateManager.isSafeHttpsUrl("http://github.com/evil.apk"))
        assertFalse(GitHubUpdateManager.isSafeHttpsUrl("javascript:alert(1)"))
        assertFalse(GitHubUpdateManager.isSafeHttpsUrl("file:///etc/passwd"))
        assertFalse(GitHubUpdateManager.isSafeHttpsUrl(""))
        assertFalse(GitHubUpdateManager.isSafeHttpsUrl(null))
    }
}
