package com.example.ota

import org.json.JSONObject
import java.net.URI
import kotlin.math.abs

object OtaManifestParser {
    private val sha256Regex = Regex("^[A-Fa-f0-9]{64}$")

    fun parse(jsonText: String): Result<OtaManifest> {
        if (jsonText.isBlank()) {
            return Result.failure(IllegalArgumentException("Manifest response is empty"))
        }
        return runCatching {
            val root = JSONObject(jsonText)
            val versionName = root.optString("versionName", "").trim()
            val versionCode = root.optLong("versionCode", -1L)
            val apkDownloadUrl = root.optString("apkDownloadUrl", "").trim()
            val apkSha256 = root.optString("apkSha256", "").trim().uppercase()
            val fileSize = root.optLong("fileSize", -1L)
            val releaseNotes = root.optString("releaseNotes", "").trim()
            val releaseDate = root.optString("releaseDate", "").trim()
            val minimumSupportedVersion = root.optString("minimumSupportedVersion", "").trim()
            val mandatoryUpdate = root.optBoolean("mandatoryUpdate", false)
            val rolloutPercentage = root.optInt("rolloutPercentage", 100)

            require(versionName.isNotEmpty()) { "Manifest missing versionName" }
            require(versionCode > 0L) { "Manifest versionCode must be > 0" }
            require(isValidHttpsUrl(apkDownloadUrl)) { "apkDownloadUrl must be a valid HTTPS URL" }
            require(sha256Regex.matches(apkSha256)) { "apkSha256 must be a valid 64-character hex SHA-256" }
            require(fileSize > 0L) { "Manifest fileSize must be > 0" }
            require(releaseDate.isNotEmpty()) { "Manifest missing releaseDate" }
            require(minimumSupportedVersion.isNotEmpty()) { "Manifest missing minimumSupportedVersion" }
            require(rolloutPercentage in 0..100) { "rolloutPercentage must be between 0 and 100" }

            OtaManifest(
                versionName = versionName,
                versionCode = versionCode,
                apkDownloadUrl = apkDownloadUrl,
                apkSha256 = apkSha256,
                fileSizeBytes = fileSize,
                releaseNotes = releaseNotes.ifEmpty { "Stability and security improvements." },
                releaseDate = releaseDate,
                minimumSupportedVersion = minimumSupportedVersion,
                mandatoryUpdate = mandatoryUpdate,
                rolloutPercentage = rolloutPercentage,
            )
        }
    }

    fun serialize(manifest: OtaManifest): String {
        return JSONObject().apply {
            put("versionName", manifest.versionName)
            put("versionCode", manifest.versionCode)
            put("apkDownloadUrl", manifest.apkDownloadUrl)
            put("apkSha256", manifest.apkSha256)
            put("fileSize", manifest.fileSizeBytes)
            put("releaseNotes", manifest.releaseNotes)
            put("releaseDate", manifest.releaseDate)
            put("minimumSupportedVersion", manifest.minimumSupportedVersion)
            put("mandatoryUpdate", manifest.mandatoryUpdate)
            put("rolloutPercentage", manifest.rolloutPercentage)
        }.toString()
    }

    fun isValidHttpsUrl(url: String): Boolean {
        if (url.isBlank()) return false
        return runCatching {
            val uri = URI(url)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }
}

object VersionComparator {
    fun isUpdateAvailable(installedVersionCode: Long, manifest: OtaManifest): Boolean {
        return manifest.versionCode > installedVersionCode
    }

    /**
     * Compares dotted semantic version strings (e.g. "1.0", "1.2.0", "2.0.1-rc1").
     * Returns < 0 if v1 < v2, 0 if equal, > 0 if v1 > v2.
     */
    fun compareSemanticVersions(v1: String, v2: String): Int {
        val parts1 = extractNumericParts(v1)
        val parts2 = extractNumericParts(v2)
        val maxLen = maxOf(parts1.size, parts2.size)
        for (i in 0 until maxLen) {
            val a = parts1.getOrElse(i) { 0 }
            val b = parts2.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    fun isMandatoryUpdate(installedVersionName: String, manifest: OtaManifest): Boolean {
        if (manifest.mandatoryUpdate) return true
        return compareSemanticVersions(installedVersionName, manifest.minimumSupportedVersion) < 0
    }

    fun isEligibleForRollout(
        rolloutSeed: String,
        manifest: OtaManifest,
        installedVersionName: String,
    ): Boolean {
        if (isMandatoryUpdate(installedVersionName, manifest)) return true
        if (manifest.rolloutPercentage >= 100) return true
        if (manifest.rolloutPercentage <= 0) return false
        val bucket = abs("${rolloutSeed}:${manifest.versionCode}".hashCode()) % 100
        return bucket < manifest.rolloutPercentage
    }

    private fun extractNumericParts(version: String): List<Int> {
        val clean = version.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return clean.split(".")
            .mapNotNull { segment -> segment.takeWhile { it.isDigit() }.toIntOrNull() }
            .ifEmpty { listOf(0) }
    }
}
