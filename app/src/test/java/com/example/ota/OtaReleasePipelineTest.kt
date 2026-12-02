package com.example.ota

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OtaReleasePipelineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun resolveProjectRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(4) {
            if (File(dir, ".github/workflows/release-ota.yml").exists()) return dir
            dir = dir.parentFile ?: return dir
        }
        return File(".").absoluteFile
    }

    private fun extractValidateSecretsScript(workflowText: String): String {
        val lines = workflowText.lines()
        val startIdx = lines.indexOfFirst { it.contains("- name: Validate required secrets") }
        assertTrue("Expected Validate required secrets step", startIdx >= 0)
        val runIdx = (startIdx + 1 until lines.size).firstOrNull { lines[it].trim() == "run: |" }
        requireNotNull(runIdx) { "Expected run: | block inside Validate required secrets step" }
        val scriptLines = mutableListOf<String>()
        for (i in (runIdx + 1) until lines.size) {
            val line = lines[i]
            if (line.isBlank()) {
                scriptLines += ""
                continue
            }
            if (!line.startsWith("          ")) break
            scriptLines += line.removePrefix("          ")
        }
        return scriptLines.joinToString("\n")
    }

    private fun runValidateSecretsStep(
        scriptText: String,
        envOverrides: Map<String, String>,
    ): Triple<Int, String, String> {
        val scriptFile = tempFolder.newFile()
        scriptFile.writeText("#!/usr/bin/env bash\nset -euo pipefail\n$scriptText\n")
        val githubEnv = tempFolder.newFile()
        val pb = ProcessBuilder("bash", scriptFile.absolutePath).redirectErrorStream(true)
        pb.environment().clear()
        pb.environment()["PATH"] = System.getenv("PATH") ?: "/usr/bin:/bin"
        pb.environment()["GITHUB_ENV"] = githubEnv.absolutePath
        pb.environment().putAll(envOverrides)
        val proc = pb.start()
        val output = proc.inputStream.bufferedReader().readText()
        val exitCode = proc.waitFor()
        return Triple(exitCode, output, githubEnv.readText())
    }

    @Test
    fun `release workflow validates required secrets without printing secret values`() {
        val root = resolveProjectRoot()
        val workflow = File(root, ".github/workflows/release-ota.yml")
        assertTrue("Expected .github/workflows/release-ota.yml to exist", workflow.exists())
        val content = workflow.readText()

        assertTrue(content.contains("ANDROID_KEYSTORE_BASE64"))
        assertTrue(content.contains("ANDROID_KEYSTORE_PASSWORD"))
        assertTrue(content.contains("KEYSTORE_PASSWORD"))
        assertTrue(content.contains("ANDROID_KEY_PASSWORD"))
        assertTrue(content.contains("ANDROID_KEY_ALIAS"))
        assertTrue(content.contains("target_commitish:"))
        assertTrue(content.contains("::add-mask::"))
        assertTrue(content.contains("java-version: \"21\""))
        assertTrue(content.contains("platforms;android-36.1"))
        assertTrue(content.contains("gradle-version: \"9.3.1\""))
        assertTrue(content.contains("keytool -changealias"))
        assertTrue(content.contains("jarsigner -keystore"))
        assertTrue(content.contains("BuildConfig.java"))
        assertTrue(content.contains(":app:testDebugUnitTest :app:lintDebug"))
        assertTrue(content.contains(":app:assembleRelease :app:bundleRelease"))
        assertTrue(content.contains("apksigner"))
        assertTrue(content.contains("aapt2"))
        assertTrue(content.contains("fail_on_unmatched_files: true"))
        assertTrue(content.contains("gh-pages-site/index.html"))
        assertTrue(content.contains("peaceiris/actions-gh-pages@v4"))
        assertFalse("Workflow must not echo raw keystore secret", content.contains("echo \"\$ANDROID_KEYSTORE_PASSWORD\""))
    }

    @Test
    fun `validate required secrets script rejects missing or whitespace secrets and resolves primary and fallback names`() {
        val root = resolveProjectRoot()
        val script = extractValidateSecretsScript(File(root, ".github/workflows/release-ota.yml").readText())

        val (missingExit, missingOut, _) = runValidateSecretsStep(script, emptyMap())
        assertTrue("Missing secrets must fail step", missingExit != 0)
        assertTrue(missingOut.contains("[MISSING] ANDROID_KEYSTORE_BASE64"))
        assertTrue(missingOut.contains("[MISSING] ANDROID_KEYSTORE_PASSWORD"))
        assertTrue(missingOut.contains("[MISSING] ANDROID_KEY_PASSWORD"))

        val (blankExit, _, _) = runValidateSecretsStep(
            script,
            mapOf(
                "PRIMARY_KS_B64" to "   \n\t  ",
                "PRIMARY_KS_PASS" to "pass1",
                "PRIMARY_KEY_PASS" to "pass1",
            ),
        )
        assertTrue("Whitespace-only keystore base64 must fail validation", blankExit != 0)

        val (okPrimaryExit, okPrimaryOut, okPrimaryEnv) = runValidateSecretsStep(
            script,
            mapOf(
                "PRIMARY_KS_B64" to "c2VjcmV0LWJ5dGVz\n",
                "PRIMARY_KS_PASS" to "super-secret-store-pass",
                "PRIMARY_KEY_PASS" to "super-secret-key-pass",
            ),
        )
        assertEquals("Primary secrets should pass: $okPrimaryOut", 0, okPrimaryExit)
        assertTrue(okPrimaryEnv.contains("RESOLVED_KEY_ALIAS=upload"))
        assertTrue(okPrimaryOut.contains("::add-mask::"))
        assertFalse(okPrimaryOut.contains("  [OK] super-secret"))

        val (okFallbackExit, okFallbackOut, okFallbackEnv) = runValidateSecretsStep(
            script,
            mapOf(
                "ALT1_KS_B64" to "c2VjcmV0LWJ5dGVz",
                "ALT1_KS_PASS" to "alt-store-pass",
                "ALT1_KEY_PASS" to "alt-key-pass",
                "ALT1_KEY_ALIAS" to "audio-release",
            ),
        )
        assertEquals("Fallback secret aliases should pass: $okFallbackOut", 0, okFallbackExit)
        assertTrue(okFallbackEnv.contains("RESOLVED_KEY_ALIAS=audio-release"))
    }

    @Test
    fun `env example uses safe placeholders without leaked keys`() {
        val root = resolveProjectRoot()
        val envExample = File(root, ".env.example")
        assertTrue(envExample.exists())
        val text = envExample.readText()
        assertTrue(text.contains("OTA_MANIFEST_URL=MY_OTA_MANIFEST_URL"))
        assertTrue(text.contains("OTA_SIGNING_CERT_SHA256=MY_OTA_SIGNING_CERT_SHA256"))
    }

    @Test
    fun `generate manifest script produces valid schema and html and rejects insecure urls`() {
        val root = resolveProjectRoot()
        val script = File(root, "ota/generate-manifest.sh")
        assertTrue(script.exists())

        val fakeApk = tempFolder.newFile("audio-os-v1.1.0-release.apk")
        val payload = "SIMULATED_SIGNED_APK_BYTES_FOR_MANIFEST_TEST".toByteArray()
        fakeApk.writeBytes(payload)

        val notesFile = tempFolder.newFile("notes.txt")
        notesFile.writeText("- Verified OTA pipeline\n- Improved ANC clarity")

        val outDir = tempFolder.newFolder("out")
        val outManifest = File(outDir, "update-manifest.json")
        val outHtml = File(outDir, "index.html")

        val okProc = ProcessBuilder(
            "bash",
            script.absolutePath,
            "--apk", fakeApk.absolutePath,
            "--version-name", "1.1.0",
            "--version-code", "2",
            "--download-url", "https://github.com/example/audio-os/releases/download/v1.1.0/audio-os.apk",
            "--notes-file", notesFile.absolutePath,
            "--min-supported", "1.0",
            "--mandatory", "false",
            "--rollout", "100",
            "--out", outManifest.absolutePath,
            "--html-out", outHtml.absolutePath,
        ).redirectErrorStream(true).start()

        val okExit = okProc.waitFor()
        val okOutput = okProc.inputStream.bufferedReader().readText()
        assertEquals("Expected manifest generator to succeed, output: $okOutput", 0, okExit)

        val parsed = OtaManifestParser.parse(outManifest.readText()).getOrThrow()
        assertEquals("1.1.0", parsed.versionName)
        assertEquals(2L, parsed.versionCode)
        assertEquals(payload.size.toLong(), parsed.fileSizeBytes)
        assertEquals(ApkSecurityVerifier.sha256Hex(payload), parsed.apkSha256)
        assertTrue("Expected Pages index.html to be generated", outHtml.exists())
        assertTrue(outHtml.readText().contains("AUDIO OS v1.1.0 (2)"))

        val badProc = ProcessBuilder(
            "bash",
            script.absolutePath,
            "--apk", fakeApk.absolutePath,
            "--version-name", "1.1.0",
            "--version-code", "2",
            "--download-url", "http://insecure.example.com/app.apk",
            "--out", outManifest.absolutePath,
        ).redirectErrorStream(true).start()
        val badExit = badProc.waitFor()
        assertTrue("Manifest generator must reject http:// URLs", badExit != 0)
    }
}
