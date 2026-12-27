package io.github.d3x4.qrwallet.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Normalized square crop rectangle in [0f, 1f] coordinates relative to source image bounds. */
data class NormalizedCrop(
    val left: Float,
    val top: Float,
    val size: Float
)

object ImageStore {
    const val MAX_IMAGE_QR_PX = 1024
    const val MAX_ICON_PX = 128
    private const val MAX_PREVIEW_PX = 1400

    fun createCameraCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_tmp").apply { mkdirs() }
        val file = File(dir, "capture.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Decodes a bitmap from [uri] respecting EXIF orientation:
     * ImageDecoder on API 28+, ExifInterface rotation below API 28.
     */
    suspend fun decodeOriented(context: Context, uri: Uri, maxDim: Int = MAX_PREVIEW_PX): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val largest = max(info.size.width, info.size.height)
                        if (largest > maxDim) {
                            val scale = maxDim.toFloat() / largest
                            decoder.setTargetSize(
                                (info.size.width * scale).roundToInt().coerceAtLeast(1),
                                (info.size.height * scale).roundToInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    decodeWithExif(context, uri, maxDim)
                }
            }.getOrNull()
        }

    private fun decodeWithExif(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
                else -> return raw
            }
        }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }

    /** Crops [src] with [crop], scales to <= [maxPx], and saves as PNG under filesDir/[subdir]/[id].png. */
    suspend fun cropAndSavePng(
        context: Context,
        src: Bitmap,
        crop: NormalizedCrop,
        subdir: String,
        id: String,
        maxPx: Int
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val side = minOf(src.width, src.height)
            val sq = (crop.size * src.width).roundToInt().coerceIn(1, side)
            val x = (crop.left * src.width).roundToInt().coerceIn(0, (src.width - sq).coerceAtLeast(0))
            val y = (crop.top * src.height).roundToInt().coerceIn(0, (src.height - sq).coerceAtLeast(0))

            val cropped = Bitmap.createBitmap(src, x, y, sq, sq)
            val finalBmp = if (sq > maxPx) {
                Bitmap.createScaledBitmap(cropped, maxPx, maxPx, true).also {
                    if (it !== cropped) cropped.recycle()
                }
            } else {
                cropped
            }

            val dir = File(context.filesDir, subdir).apply { mkdirs() }
            val outFile = File(dir, "$id.png")
            try {
                FileOutputStream(outFile).use { out ->
                    finalBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            } finally {
                finalBmp.recycle()
            }
            outFile.absolutePath
        }.getOrNull()
    }

    /** Loads a saved PNG off the main thread, downsampling to <= [maxPx]. */
    suspend fun loadSavedBitmap(path: String?, maxPx: Int = MAX_IMAGE_QR_PX): Bitmap? =
        withContext(Dispatchers.IO) {
            loadSavedBitmapSync(path, maxPx)
        }

    fun loadSavedBitmapSync(path: String?, maxPx: Int = MAX_IMAGE_QR_PX): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxPx || bounds.outHeight / sample > maxPx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(path, opts)
    }

    fun deleteFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
