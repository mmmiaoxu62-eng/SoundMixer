package com.soundmixer.app.update

/**
 * Pure-Kotlin semantic version comparator handling tags like "v2.0.1", "2.0.0-debug", "2.1".
 */
object VersionComparator {

    fun normalize(raw: String): String {
        val trimmed = raw.trim().removePrefix("v").removePrefix("V")
        return trimmed.substringBefore('-').substringBefore('+').trim()
    }

    fun parseParts(raw: String): List<Int> {
        val clean = normalize(raw)
        if (clean.isEmpty()) return emptyList()
        return clean.split('.').map { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    /** Returns > 0 if [remote] is newer than [local], 0 if equal, < 0 if older. */
    fun compare(remote: String, local: String): Int {
        val rParts = parseParts(remote)
        val lParts = parseParts(local)
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val lv = lParts.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }

    fun isNewer(remote: String, local: String): Boolean = compare(remote, local) > 0
}
