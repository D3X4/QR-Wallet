package io.github.d3x4.qrwallet.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

object ApkDownloader {

    /**
     * Downloads an APK from [url] (following redirects up to 5 hops) into cacheDir/updates/.
     * Reports progress in [0f, 1f] via [onProgress] (or -1f when total size is unknown).
     */
    suspend fun download(
        context: Context,
        url: String,
        version: String,
        expectedBytes: Long = 0L,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply {
            listFiles()?.forEach { it.delete() }
            mkdirs()
        }
        val outFile = File(dir, "QR-Wallet-v$version.apk")
        var conn: HttpURLConnection? = null
        try {
            var currentUrl = url
            var hops = 0
            while (hops < 5) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 12_000
                    readTimeout = 20_000
                    setRequestProperty("User-Agent", "QR-Wallet-Android")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: error("Redirect missing Location")
                    conn.disconnect()
                    currentUrl = loc
                    hops++
                    continue
                }
                if (code !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)"))
                }
                break
            }

            val active = conn ?: return@withContext Result.failure(IllegalStateException("Too many redirects"))
            val total = active.contentLengthLong.takeIf { it > 0L } ?: expectedBytes
            var downloaded = 0L
            val buf = ByteArray(16 * 1024)

            active.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val frac = if (total > 0L) (downloaded.toFloat() / total).coerceIn(0f, 1f) else -1f
                        onProgress(frac)
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                outFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded file was empty"))
            }
            onProgress(1f)
            Result.success(outFile)
        } catch (e: Exception) {
            outFile.delete()
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        context.startActivity(intent)
    }
}
