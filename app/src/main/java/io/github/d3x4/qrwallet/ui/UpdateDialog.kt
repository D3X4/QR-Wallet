package io.github.d3x4.qrwallet.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.d3x4.qrwallet.BuildConfig
import io.github.d3x4.qrwallet.update.ApkDownloader
import io.github.d3x4.qrwallet.update.ReleaseInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun UpdateDialog(
    release: ReleaseInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var canInstall by remember { mutableStateOf(ApkDownloader.canInstallPackages(context)) }
    var needsPermission by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstall = ApkDownloader.canInstallPackages(context)
                if (canInstall && needsPermission) needsPermission = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openGitHub() {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)))
        }
    }

    fun tryInstall(file: File) {
        if (!ApkDownloader.canInstallPackages(context)) {
            needsPermission = true
            return
        }
        needsPermission = false
        ApkDownloader.launchInstaller(context, file)
            .onFailure { errorMsg = it.message ?: "Could not launch installer" }
    }

    fun startDownload() {
        val apkUrl = release.apkUrl
        if (apkUrl.isNullOrBlank()) {
            openGitHub()
            return
        }
        errorMsg = null
        downloading = true
        progress = 0f
        downloadJob = scope.launch {
            val result = ApkDownloader.download(
                context = context,
                url = apkUrl,
                version = release.version,
                expectedBytes = release.apkSizeBytes,
                onProgress = { progress = it }
            )
            downloading = false
            result.onSuccess { file ->
                downloadedApk = file
                tryInstall(file)
            }.onFailure { err ->
                if (err !is kotlinx.coroutines.CancellationException) {
                    errorMsg = err.message ?: "Download failed"
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!downloading) onDismiss()
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Update available", fontWeight = FontWeight.Bold)
                Text(
                    text = "v${BuildConfig.VERSION_NAME} → v${release.version}" +
                        if (release.apkSizeBytes > 0L) {
                            " · ${String.format(Locale.US, "%.1f MB", release.apkSizeBytes / (1024f * 1024f))}"
                        } else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (release.notes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = release.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }
                } else {
                    Text(
                        text = "A newer release of QR Wallet is available on GitHub.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (downloading) {
                    if (progress >= 0f) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Downloading… ${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Downloading update…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (needsPermission) {
                    Text(
                        text = "Allow \"Install unknown apps\" for QR Wallet, then tap Install update.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                errorMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = ::openGitHub) {
                        Text("View on GitHub")
                    }
                }
            }
        },
        confirmButton = {
            when {
                downloading -> TextButton(onClick = {
                    downloadJob?.cancel()
                    downloading = false
                }) { Text("Cancel") }

                needsPermission && downloadedApk != null -> Button(onClick = {
                    if (ApkDownloader.canInstallPackages(context)) {
                        tryInstall(downloadedApk!!)
                    } else {
                        ApkDownloader.openInstallPermissionSettings(context)
                    }
                }) {
                    Text(if (canInstall) "Install update" else "Allow installs")
                }

                downloadedApk != null -> Button(onClick = { tryInstall(downloadedApk!!) }) {
                    Text("Install update")
                }

                else -> Button(onClick = ::startDownload) {
                    Text(if (release.apkUrl != null) "Download & install" else "Open release")
                }
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(onClick = onDismiss) { Text("Later") }
            }
        }
    )
}
