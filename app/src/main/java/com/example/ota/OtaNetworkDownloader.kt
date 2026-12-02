package com.example.ota

import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

interface StorageSpaceChecker {
    fun availableBytes(directory: File): Long
}

class AndroidStorageSpaceChecker : StorageSpaceChecker {
    override fun availableBytes(directory: File): Long {
        if (!directory.exists()) directory.mkdirs()
        return runCatching {
            val stat = StatFs(directory.absolutePath)
            stat.availableBytes
        }.getOrDefault(Long.MAX_VALUE)
    }
}

sealed interface ManifestFetchResult {
    data class Success(val manifest: OtaManifest) : ManifestFetchResult
    data class Failure(val error: OtaError) : ManifestFetchResult
}

sealed interface ApkDownloadResult {
    data class Completed(val apkFile: File) : ApkDownloadResult
    data class Paused(val downloadedBytes: Long, val totalBytes: Long, val reason: String) : ApkDownloadResult
    data class Failure(val error: OtaError) : ApkDownloadResult
}

class OtaNetworkDownloader(
    private val client: OkHttpClient = defaultClient(),
    private val storageChecker: StorageSpaceChecker = AndroidStorageSpaceChecker(),
    private val requireHttps: Boolean = true,
) {
    suspend fun fetchManifest(manifestUrl: String): ManifestFetchResult = withContext(Dispatchers.IO) {
        val trimmed = manifestUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext ManifestFetchResult.Failure(OtaError.ManifestUrlNotConfigured)
        }
        if (requireHttps && !OtaManifestParser.isValidHttpsUrl(trimmed)) {
            return@withContext ManifestFetchResult.Failure(OtaError.UnavailableReleaseUrl())
        }

        val request = Request.Builder()
            .url(trimmed)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ManifestFetchResult.Failure(
                        OtaError.UnavailableReleaseUrl(response.code),
                    )
                }
                if (requireHttps && !response.request.url.isHttps) {
                    return@withContext ManifestFetchResult.Failure(OtaError.UnavailableReleaseUrl())
                }
                val bodyText = response.body?.string().orEmpty()
                val parsed = OtaManifestParser.parse(bodyText)
                parsed.fold(
                    onSuccess = { ManifestFetchResult.Success(it) },
                    onFailure = {
                        ManifestFetchResult.Failure(
                            OtaError.InvalidManifest(it.message ?: "Malformed update manifest"),
                        )
                    },
                )
            }
        } catch (_: UnknownHostException) {
            ManifestFetchResult.Failure(OtaError.NoInternet)
        } catch (_: SocketTimeoutException) {
            ManifestFetchResult.Failure(OtaError.SlowOrTimedOutNetwork)
        } catch (_: IOException) {
            ManifestFetchResult.Failure(OtaError.NoInternet)
        }
    }

    suspend fun downloadApk(
        manifest: OtaManifest,
        targetDir: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        if (requireHttps && !OtaManifestParser.isValidHttpsUrl(manifest.apkDownloadUrl)) {
            return@withContext ApkDownloadResult.Failure(OtaError.UnavailableReleaseUrl())
        }

        if (!targetDir.exists()) targetDir.mkdirs()
        val finalFile = File(targetDir, "audio_os_v${manifest.versionCode}.apk")
        val partFile = File(targetDir, "audio_os_v${manifest.versionCode}.apk.part")

        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val remainingNeeded = (manifest.fileSizeBytes - existingBytes).coerceAtLeast(0L)
        val bufferMarginBytes = 24L * 1024L * 1024L
        val availableBytes = storageChecker.availableBytes(targetDir)
        if (availableBytes < remainingNeeded + bufferMarginBytes) {
            return@withContext ApkDownloadResult.Failure(
                OtaError.InsufficientStorage(
                    requiredMb = ((remainingNeeded + bufferMarginBytes) / (1024L * 1024L)).coerceAtLeast(1L),
                    availableMb = (availableBytes / (1024L * 1024L)).coerceAtLeast(0L),
                ),
            )
        }

        val requestBuilder = Request.Builder()
            .url(manifest.apkDownloadUrl)
            .get()
        if (existingBytes in 1 until manifest.fileSizeBytes) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        var downloadedSoFar = existingBytes
        val expectedTotal = manifest.fileSizeBytes

        try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    if (response.code == 416 && partFile.exists()) {
                        partFile.delete()
                    }
                    return@withContext ApkDownloadResult.Failure(
                        OtaError.UnavailableReleaseUrl(response.code),
                    )
                }
                if (requireHttps && !response.request.url.isHttps) {
                    return@withContext ApkDownloadResult.Failure(OtaError.UnavailableReleaseUrl())
                }

                val isPartialResume = response.code == 206 && existingBytes > 0L
                if (!isPartialResume) {
                    downloadedSoFar = 0L
                }
                val body = response.body
                    ?: return@withContext ApkDownloadResult.Failure(OtaError.DownloadInterrupted)

                val totalBytes = if (isPartialResume) {
                    val contentLen = body.contentLength()
                    if (contentLen > 0L) maxOf(expectedTotal, existingBytes + contentLen) else expectedTotal
                } else {
                    val contentLen = body.contentLength()
                    if (expectedTotal > 0L) expectedTotal else if (contentLen > 0L) contentLen else expectedTotal
                }

                if (finalFile.exists()) finalFile.delete()

                onProgress(downloadedSoFar, totalBytes)

                FileOutputStream(partFile, isPartialResume).use { output ->
                    val input = body.byteStream()
                    val buf = ByteArray(16 * 1024)
                    var lastEmitMs = 0L
                    while (true) {
                        if (!isActive) {
                            output.flush()
                            return@withContext ApkDownloadResult.Paused(
                                downloadedBytes = downloadedSoFar,
                                totalBytes = totalBytes,
                                reason = "Paused by user",
                            )
                        }
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        downloadedSoFar += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 140L || downloadedSoFar >= totalBytes) {
                            lastEmitMs = now
                            onProgress(downloadedSoFar, totalBytes)
                        }
                    }
                    output.flush()
                }

                if (totalBytes > 0L && downloadedSoFar < totalBytes) {
                    return@withContext ApkDownloadResult.Paused(
                        downloadedBytes = downloadedSoFar,
                        totalBytes = totalBytes,
                        reason = "Download incomplete — tap Resume to continue",
                    )
                }

                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                ApkDownloadResult.Completed(finalFile)
            }
        } catch (_: CancellationException) {
            ApkDownloadResult.Paused(
                downloadedBytes = partFile.length(),
                totalBytes = expectedTotal,
                reason = "Paused by user",
            )
        } catch (_: UnknownHostException) {
            ApkDownloadResult.Failure(OtaError.NoInternet)
        } catch (_: SocketTimeoutException) {
            ApkDownloadResult.Failure(OtaError.SlowOrTimedOutNetwork)
        } catch (_: IOException) {
            if (partFile.exists() && partFile.length() > 0L) {
                ApkDownloadResult.Paused(
                    downloadedBytes = partFile.length(),
                    totalBytes = expectedTotal,
                    reason = "Network interrupted — resume supported",
                )
            } else {
                ApkDownloadResult.Failure(OtaError.DownloadInterrupted)
            }
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .followSslRedirects(true)
                .followRedirects(false)
                .build()
        }
    }
}
