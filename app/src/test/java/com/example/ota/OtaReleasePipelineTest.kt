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

    @Test
    fun `release workflow validates required secrets without printing secret values`() {
        val root = resolveProjectRoot()
        val workflow = File(root, ".github/workflows/release-ota.yml")
        assertTrue("Expected .github/workflows/release-ota.yml to exist", workflow.exists())
        val content = workflow.readText()

        assertTrue(content.contains("ANDROID_KEYSTORE_BASE64"))
        assertTrue(content.contains("ANDROID_KEYSTORE_PASSWORD"))
        assertTrue(content.contains("ANDROID_KEY_PASSWORD"))
        assertTrue(content.contains("ANDROID_KEY_ALIAS"))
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
