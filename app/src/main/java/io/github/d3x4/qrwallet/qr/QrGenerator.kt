package io.github.d3x4.qrwallet.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.LruCache
import androidx.core.content.ContextCompat
import androidx.core.graphics.BlendModeColorFilterCompat
import androidx.core.graphics.BlendModeCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.ContrastGuard
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrIconKind
import java.io.File

data class QrRenderResult(
    val bitmap: Bitmap?,
    val iconDropped: Boolean = false
)

object QrGenerator {
    private val writer = QRCodeWriter()
    private val cache = LruCache<String, QrRenderResult>(32)

    /**
     * Generates a razor-sharp QR bitmap with optional anti-aliased centered icon.
     * When [icon] is active, forces ErrorCorrectionLevel.H + ARGB_8888 + >=720px (unless
     * [allowUpscale] is false for RemoteViews widgets) so the icon is never pixelated,
     * and self-checks scannability with ZXing (retrying at 15%, else dropping the icon).
     */
    fun render(
        context: Context?,
        payload: String,
        targetSizePx: Int,
        quietZoneModules: Int = 3,
        fgColor: Int = Color.BLACK,
        bgColor: Int = Color.WHITE,
        icon: QrIcon = QrIcon.NONE,
        config: Bitmap.Config = Bitmap.Config.RGB_565,
        useCache: Boolean = true,
        allowUpscale: Boolean = true
    ): QrRenderResult {
        if (payload.isBlank() || targetSizePx <= 0) return QrRenderResult(null)
        val safeFg = ContrastGuard.ensureReadableForeground(fgColor, bgColor)
        val activeIcon = icon.isActive && context != null
        val effectiveSize = if (activeIcon && allowUpscale) targetSizePx.coerceAtLeast(720) else targetSizePx
        val effectiveConfig = if (activeIcon) Bitmap.Config.ARGB_8888 else config
        val iconStamp = if (icon.kind == QrIconKind.IMAGE && icon.value.isNotBlank()) {
            File(icon.value).lastModified()
        } else 0L
        val key = "$effectiveSize:$quietZoneModules:$safeFg:$bgColor:${icon.kind}:${icon.value}:$iconStamp:${effectiveConfig.name}:$payload"
        if (useCache) {
            cache.get(key)?.takeIf { it.bitmap != null && !it.bitmap.isRecycled }?.let { return it }
        }

        val ecLevel = if (activeIcon) ErrorCorrectionLevel.H else ErrorCorrectionLevel.M
        val baseQr = encodeMatrixBitmap(
            payload = payload,
            targetSizePx = effectiveSize,
            quietZoneModules = quietZoneModules,
            fgColor = safeFg,
            bgColor = bgColor,
            ecLevel = ecLevel,
            config = effectiveConfig
        ) ?: return QrRenderResult(null)

        val result = if (!activeIcon) {
            QrRenderResult(baseQr, iconDropped = false)
        } else {
            val with20 = composeWithIcon(context!!, baseQr, icon, 0.20f, safeFg, bgColor)
            if (with20 != null && isDecodable(with20)) {
                baseQr.recycle()
                QrRenderResult(with20, iconDropped = false)
            } else {
                with20?.recycle()
                val with15 = composeWithIcon(context, baseQr, icon, 0.15f, safeFg, bgColor)
                if (with15 != null && isDecodable(with15)) {
                    baseQr.recycle()
                    QrRenderResult(with15, iconDropped = false)
                } else {
                    with15?.recycle()
                    QrRenderResult(baseQr, iconDropped = true)
                }
            }
        }

        if (useCache && result.bitmap != null) cache.put(key, result)
        return result
    }

    fun generate(
        payload: String,
        targetSizePx: Int,
        quietZoneModules: Int = 3,
        fgColor: Int = Color.BLACK,
        bgColor: Int = Color.WHITE,
        icon: QrIcon = QrIcon.NONE,
        context: Context? = null,
        config: Bitmap.Config = Bitmap.Config.RGB_565,
        useCache: Boolean = true,
        allowUpscale: Boolean = true
    ): Bitmap? = render(
        context = context,
        payload = payload,
        targetSizePx = targetSizePx,
        quietZoneModules = quietZoneModules,
        fgColor = fgColor,
        bgColor = bgColor,
        icon = icon,
        config = config,
        useCache = useCache,
        allowUpscale = allowUpscale
    ).bitmap

    private fun encodeMatrixBitmap(
        payload: String,
        targetSizePx: Int,
        quietZoneModules: Int,
        fgColor: Int,
        bgColor: Int,
        ecLevel: ErrorCorrectionLevel,
        config: Bitmap.Config
    ): Bitmap? {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ecLevel,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 0
        )
        val matrix = runCatching {
            writer.encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
        }.getOrNull() ?: return null

        val totalModules = matrix.width + quietZoneModules * 2
        val modulePx = (targetSizePx / totalModules).coerceAtLeast(1)
        val exactSize = totalModules * modulePx

        val pixels = IntArray(exactSize * exactSize) { bgColor }
        for (y in 0 until matrix.height) {
            val pyStart = (y + quietZoneModules) * modulePx
            for (x in 0 until matrix.width) {
                if (matrix.get(x, y)) {
                    val pxStart = (x + quietZoneModules) * modulePx
                    for (dy in 0 until modulePx) {
                        val row = (pyStart + dy) * exactSize
                        pixels.fill(fgColor, row + pxStart, row + pxStart + modulePx)
                    }
                }
            }
        }
        val bitmap = Bitmap.createBitmap(exactSize, exactSize, config)
        bitmap.setPixels(pixels, 0, exactSize, 0, 0, exactSize, exactSize)
        return bitmap
    }

    private fun composeWithIcon(
        context: Context,
        baseQr: Bitmap,
        icon: QrIcon,
        fraction: Float,
        fgColor: Int,
        bgColor: Int
    ): Bitmap? {
        val size = baseQr.width
        val plateSize = (size * fraction).coerceAtLeast(24f)
        val margin = (plateSize * 0.14f).coerceAtLeast(4f)
        val iconSize = (plateSize - margin * 2).coerceAtLeast(12f)

        val out = baseQr.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val left = (size - plateSize) / 2f
        val top = (size - plateSize) / 2f
        val plateRect = RectF(left, top, left + plateSize, top + plateSize)
        val corner = plateSize * 0.24f

        val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(plateRect, corner, corner, platePaint)

        val il = ((size - iconSize) / 2f).toInt()
        val it = ((size - iconSize) / 2f).toInt()
        val ir = (il + iconSize).toInt()
        val ib = (it + iconSize).toInt()

        val drawn = when (icon.kind) {
            QrIconKind.PRESET -> {
                val resId = presetDrawableRes(icon.value) ?: return null
                val d = ContextCompat.getDrawable(context, resId)?.mutate() ?: return null
                d.colorFilter = BlendModeColorFilterCompat.createBlendModeColorFilterCompat(
                    fgColor,
                    BlendModeCompat.SRC_IN
                )
                d.setBounds(il, it, ir, ib)
                d.draw(canvas)
                true
            }
            QrIconKind.EMOJI -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = iconSize * 0.86f
                }
                val baseline = (size / 2f) - (paint.descent() + paint.ascent()) / 2f
                canvas.drawText(icon.value, size / 2f, baseline, paint)
                true
            }
            QrIconKind.IMAGE -> {
                val img = ImageStore.loadSavedBitmapSync(icon.value, 256) ?: return null
                try {
                    val dst = RectF(il.toFloat(), it.toFloat(), ir.toFloat(), ib.toFloat())
                    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(img, null, dst, p)
                } finally {
                    img.recycle()
                }
                true
            }
            QrIconKind.NONE -> false
        }
        return if (drawn) out else { out.recycle(); null }
    }

    private fun isDecodable(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.CHARACTER_SET to "UTF-8"
        )
        val reader = QRCodeReader()
        return runCatching {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text.isNotEmpty()
        }.getOrDefault(false)
    }

    fun presetDrawableRes(key: String): Int? = when (key) {
        "upi" -> R.drawable.ic_upi
        "social" -> R.drawable.ic_social
        "contact" -> R.drawable.ic_contact
        "location" -> R.drawable.ic_location
        "link" -> R.drawable.ic_link
        "text" -> R.drawable.ic_text
        "image" -> R.drawable.ic_image
        "whatsapp" -> R.drawable.ic_whatsapp
        "instagram" -> R.drawable.ic_instagram
        "facebook" -> R.drawable.ic_facebook
        "x" -> R.drawable.ic_x
        "youtube" -> R.drawable.ic_youtube
        "telegram" -> R.drawable.ic_telegram
        "linkedin" -> R.drawable.ic_linkedin
        "snapchat" -> R.drawable.ic_snapchat
        "discord" -> R.drawable.ic_discord
        "github" -> R.drawable.ic_github
        "reddit" -> R.drawable.ic_reddit
        else -> null
    }

    /** Generates a high-resolution exportable PNG bitmap with the QR title underneath. */
    fun generateExportBitmap(
        context: Context,
        title: String,
        payload: String,
        fgColor: Int = Color.BLACK,
        bgColor: Int = Color.WHITE,
        icon: QrIcon = QrIcon.NONE,
        sizePx: Int = 1024
    ): Bitmap? {
        val safeFg = ContrastGuard.ensureReadableForeground(fgColor, bgColor)
        val qr = render(
            context = context,
            payload = payload,
            targetSizePx = sizePx,
            quietZoneModules = 4,
            fgColor = safeFg,
            bgColor = bgColor,
            icon = icon,
            config = Bitmap.Config.ARGB_8888,
            useCache = false
        ).bitmap ?: return null

        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return qr

        val captionHeight = (qr.width * 0.12f).toInt().coerceAtLeast(72)
        val out = Bitmap.createBitmap(qr.width, qr.height + captionHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(bgColor)
        canvas.drawBitmap(qr, 0f, 0f, null)
        qr.recycle()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = safeFg
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = (captionHeight * 0.42f).coerceAtMost(44f)
        }
        val maxTextWidth = out.width * 0.88f
        val displayTitle = ellipsize(cleanTitle, paint, maxTextWidth)
        val baseline = out.height - captionHeight * 0.48f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(displayTitle, out.width / 2f, baseline, paint)
        return out
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
