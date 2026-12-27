package io.github.d3x4.qrwallet.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

object QrImageDecoder {
    private val hints = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )

    /**
     * Multi-pass QR image decoder using ZXing core only:
     * - EXIF-aware software ARGB_8888 decoding (fixes API 28+ HARDWARE bitmap crashes)
     * - Adds a white quiet-zone border (fixes tightly cropped QR screenshots)
     * - Tries GlobalHistogram + Hybrid binarizers, normal + inverted, at multiple scales
     */
    suspend fun decodeFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val original = ImageStore.decodeOriented(context, uri, 2048) ?: return@withContext null
        try {
            // Try padded original first, then downscaled sizes for dense/moire screenshots
            val maxDim = max(original.width, original.height)
            val candidateSizes = buildList {
                add(maxDim)
                if (maxDim > 1200) add(1080)
                if (maxDim > 800) add(720)
                if (maxDim > 520) add(480)
            }

            val qrReader = QRCodeReader()
            val multiReader = MultiFormatReader().apply { setHints(hints) }

            for (size in candidateSizes) {
                val base = if (size == maxDim) original else scaleDown(original, size)
                val padded = addWhiteBorder(base, max(24, (minOf(base.width, base.height) * 0.08f).roundToInt()))
                try {
                    val decoded = decodeBitmapMultiPass(base, qrReader, multiReader)
                        ?: decodeBitmapMultiPass(padded, qrReader, multiReader)
                    if (!decoded.isNullOrBlank()) return@withContext decoded
                } finally {
                    padded.recycle()
                    if (base !== original) base.recycle()
                }
            }
            null
        } finally {
            original.recycle()
        }
    }

    private fun decodeBitmapMultiPass(
        bitmap: Bitmap,
        qrReader: QRCodeReader,
        multiReader: MultiFormatReader
    ): String? {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val inverted = source.invert()

        val sources = listOf<LuminanceSource>(source, inverted)
        for (src in sources) {
            // Try GlobalHistogram first (often better on screenshots & low-contrast photos)
            tryDecode(qrReader, multiReader, BinaryBitmap(GlobalHistogramBinarizer(src)))?.let { return it }
            tryDecode(qrReader, multiReader, BinaryBitmap(HybridBinarizer(src)))?.let { return it }
        }
        return null
    }

    private fun tryDecode(
        qrReader: QRCodeReader,
        multiReader: MultiFormatReader,
        binary: BinaryBitmap
    ): String? {
        val r1 = runCatching { qrReader.decode(binary, hints).text }.getOrNull()
        qrReader.reset()
        if (!r1.isNullOrBlank()) return r1
        val r2 = runCatching { multiReader.decodeWithState(binary).text }.getOrNull()
        multiReader.reset()
        return r2?.takeIf { it.isNotBlank() }
    }

    private fun addWhiteBorder(src: Bitmap, pad: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width + pad * 2, src.height + pad * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, pad.toFloat(), pad.toFloat(), null)
        return out
    }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest
        val w = (src.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (src.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
