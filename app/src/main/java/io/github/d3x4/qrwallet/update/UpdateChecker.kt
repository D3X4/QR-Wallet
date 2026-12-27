package io.github.d3x4.qrwallet.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.d3x4.qrwallet.BuildConfig
import io.github.d3x4.qrwallet.MainActivity
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.UpdateFrequency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object UpdateChecker {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/D3X4/QR-Wallet/releases/latest"
    private const val CHANNEL_ID = "app_updates"
    private const val NOTIFICATION_ID = 4201
    private const val JOB_ID = 4201
    const val EXTRA_OPEN_UPDATE = "extra_open_update"

    sealed interface CheckResult {
        data class UpdateAvailable(val release: ReleaseInfo) : CheckResult
        data object UpToDate : CheckResult
        data class Error(val message: String) : CheckResult
    }

    suspend fun checkLatest(): CheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "QR-Wallet-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code == 404) return@withContext CheckResult.UpToDate
            if (code !in 200..299) {
                return@withContext CheckResult.Error("Server returned $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            if (tag.isEmpty()) return@withContext CheckResult.UpToDate

            val htmlUrl = json.optString("html_url").ifBlank {
                "https://github.com/D3X4/QR-Wallet/releases/latest"
            }
            val notes = json.optString("body").trim()
            val (apkUrl, apkSize) = pickApkAsset(json)

            val info = ReleaseInfo(
                version = AppVersion.normalize(tag),
                tag = tag,
                notes = notes,
                htmlUrl = htmlUrl,
                apkUrl = apkUrl,
                apkSizeBytes = apkSize
            )
            if (AppVersion.isNewer(tag, BuildConfig.VERSION_NAME)) {
                CheckResult.UpdateAvailable(info)
            } else {
                CheckResult.UpToDate
            }
        } catch (e: Exception) {
            CheckResult.Error("Could not reach GitHub")
        } finally {
            conn?.disconnect()
        }
    }

    private fun pickApkAsset(json: JSONObject): Pair<String?, Long> {
        val assets = json.optJSONArray("assets") ?: return null to 0L
        var fallback: Pair<String?, Long> = null to 0L
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            val url = a.optString("browser_download_url").takeIf { it.isNotBlank() } ?: continue
            val size = a.optLong("size", 0L)
            if (name.contains("universal", ignoreCase = true)) {
                return url to size
            }
            if (fallback.first == null) fallback = url to size
        }
        return fallback
    }

    fun scheduleBackgroundCheck(context: Context, frequency: UpdateFrequency) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val intervalMs = frequency.intervalMs
        if (intervalMs == null) {
            scheduler.cancel(JOB_ID)
            return
        }
        val existing = scheduler.allPendingJobs.firstOrNull { it.id == JOB_ID }
        if (existing != null && existing.intervalMillis == intervalMs) return

        val component = ComponentName(context, UpdateJobService::class.java)
        val info = JobInfo.Builder(JOB_ID, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(intervalMs)
            .setPersisted(true)
            .build()
        runCatching { scheduler.schedule(info) }
    }

    fun showUpdateNotification(context: Context, release: ReleaseInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "App updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies when a new QR Wallet release is available on GitHub"
            }
            mgr.createNotificationChannel(channel)
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getActivity(context, NOTIFICATION_ID, tapIntent, pendingFlags)

        val previewNote = release.notes.lineSequence()
            .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("#").trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: "Tap to download and install the latest version."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_save_alt)
            .setContentTitle("QR Wallet v${release.version} available")
            .setContentText(previewNote)
            .setStyle(NotificationCompat.BigTextStyle().bigText(previewNote))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        mgr.notify(NOTIFICATION_ID, notification)
    }
}
