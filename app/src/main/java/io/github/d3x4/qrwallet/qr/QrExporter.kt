package io.github.d3x4.qrwallet.qr

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import io.github.d3x4.qrwallet.data.QrIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object QrExporter {

    private fun safeFileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._\\- ]"), "").replace(" ", "_")
        return (cleaned.ifEmpty { "qr_code" }).take(40) + "_" + (System.currentTimeMillis() % 100_000) + ".png"
    }

    suspend fun shareQr(
        context: Context,
        title: String,
        payload: String,
        fgColor: Int = android.graphics.Color.BLACK,
        bgColor: Int = android.graphics.Color.WHITE,
        icon: QrIcon = QrIcon.NONE,
        imagePath: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = if (!imagePath.isNullOrBlank()) {
                File(imagePath).takeIf { it.exists() } ?: error("Image file missing")
            } else {
                val bitmap = QrGenerator.generateExportBitmap(
                    context = context,
                    title = title,
                    payload = payload,
                    fgColor = fgColor,
                    bgColor = bgColor,
                    icon = icon
                ) ?: error("Could not generate QR code")
                val dir = File(context.cacheDir, "shared_qr").apply {
                    if (exists()) listFiles()?.forEach { it.delete() }
                    mkdirs()
                }
                File(dir, safeFileName(title)).also { outFile ->
                    try {
                        FileOutputStream(outFile).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share QR code").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    suspend fun saveToGallery(
        context: Context,
        title: String,
        payload: String,
        fgColor: Int = android.graphics.Color.BLACK,
        bgColor: Int = android.graphics.Color.WHITE,
        icon: QrIcon = QrIcon.NONE,
        imagePath: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = if (!imagePath.isNullOrBlank()) {
                ImageStore.loadSavedBitmapSync(imagePath, ImageStore.MAX_IMAGE_QR_PX)
                    ?: error("Image file missing")
            } else {
                QrGenerator.generateExportBitmap(
                    context = context,
                    title = title,
                    payload = payload,
                    fgColor = fgColor,
                    bgColor = bgColor,
                    icon = icon
                ) ?: error("Could not generate QR code")
            }
            val fileName = safeFileName(title)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/QR Wallet")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Could not create gallery entry")
                    resolver.openOutputStream(uri)?.use { out ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "Failed to write PNG" }
                    } ?: error("Could not open gallery output stream")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "QR Wallet"
                    ).apply { mkdirs() }
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { out ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "Failed to write PNG" }
                    }
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(file.absolutePath),
                        arrayOf("image/png"),
                        null
                    )
                }
                "Saved to Pictures/QR Wallet"
            } finally {
                bitmap.recycle()
            }
        }
    }
}
