package io.github.d3x4.qrwallet.update

data class ReleaseInfo(
    val version: String,
    val tag: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val apkSizeBytes: Long
)

object AppVersion {
    /** Strips a leading "v"/"V" and whitespace from a release tag or version string. */
    fun normalize(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    /**
     * Returns true when [remoteTag] represents a strictly newer version than [currentVersion].
     * Handles semver tags like "v1.2.0", "1.10.0", and prereleases like "1.2.0-beta".
     */
    fun isNewer(remoteTag: String, currentVersion: String): Boolean {
        val r = parse(remoteTag) ?: return false
        val c = parse(currentVersion) ?: return false
        val maxLen = maxOf(r.numbers.size, c.numbers.size)
        for (i in 0 until maxLen) {
            val rv = r.numbers.getOrElse(i) { 0 }
            val cv = c.numbers.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        // Same numeric version: final release is newer than a prerelease
        if (r.isPrerelease != c.isPrerelease) return !r.isPrerelease
        return false
    }

    private data class Parsed(val numbers: List<Int>, val isPrerelease: Boolean)

    private fun parse(raw: String): Parsed? {
        val clean = normalize(raw)
        if (clean.isEmpty()) return null
        val dashIdx = clean.indexOf('-')
        val core = if (dashIdx >= 0) clean.substring(0, dashIdx) else clean
        val isPre = dashIdx >= 0
        val parts = core.split('.').mapNotNull { it.trim().toIntOrNull() }
        if (parts.isEmpty()) return null
        return Parsed(parts, isPre)
    }
}
