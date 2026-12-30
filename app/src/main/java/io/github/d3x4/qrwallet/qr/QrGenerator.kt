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
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.ContrastGuard
import io.github.d3x4.qrwallet.data.QrEcLevel
import io.github.d3x4.qrwallet.data.QrEyeStyle
import io.github.d3x4.qrwallet.data.QrFrameStyle
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrIconKind
import io.github.d3x4.qrwallet.data.QrIconSize
import io.github.d3x4.qrwallet.data.QrPatternStyle
import java.io.File

data class QrRenderResult(
    val bitmap: Bitmap?,
    val iconDropped: Boolean = false
)

object QrGenerator {
    private val writer = QRCodeWriter()
    private val cache = LruCache<String, QrRenderResult>(32)

    /**
     * Generates a razor-sharp QR bitmap with optional customization (pattern, eye style/color,
     * error correction, and anti-aliased centered icon).
     * When [icon] is active, forces ErrorCorrectionLevel.H + ARGB_8888 + >=720px (unless
     * [allowUpscale] is false for RemoteViews widgets) and self-checks scannability with ZXing.
     */
    fun render(
        context: Context?,
        payload: String,
        targetSizePx: Int,
        quietZoneModules: Int = 3,
        fgColor: Int = Color.BLACK,
        bgColor: Int = Color.WHITE,
        eyeColor: Int? = null,
        patternStyle: QrPatternStyle = QrPatternStyle.SQUARE,
        eyeStyle: QrEyeStyle = QrEyeStyle.SQUARE,
        icon: QrIcon = QrIcon.NONE,
        iconSize: QrIconSize = QrIconSize.MEDIUM,
        ecLevelOverride: QrEcLevel = QrEcLevel.AUTO,
        config: Bitmap.Config = Bitmap.Config.RGB_565,
        useCache: Boolean = true,
        allowUpscale: Boolean = true
    ): QrRenderResult {
        if (payload.isBlank() || targetSizePx <= 0) return QrRenderResult(null)
        val safeFg = ContrastGuard.ensureReadableForeground(fgColor, bgColor)
        val safeEye = eyeColor?.let { ContrastGuard.ensureReadableForeground(it, bgColor) } ?: safeFg
        val activeIcon = icon.isActive && context != null
        val isStyled = patternStyle != QrPatternStyle.SQUARE ||
            eyeStyle != QrEyeStyle.SQUARE ||
            safeEye != safeFg
        val effectiveSize = if ((activeIcon || isStyled) && allowUpscale) {
            targetSizePx.coerceAtLeast(720)
        } else targetSizePx
        val effectiveConfig = if (activeIcon || isStyled) Bitmap.Config.ARGB_8888 else config
        val iconStamp = if (icon.kind == QrIconKind.IMAGE && icon.value.isNotBlank()) {
            File(icon.value).lastModified()
        } else 0L
        val key = "$effectiveSize:$quietZoneModules:$safeFg:$bgColor:$safeEye:${patternStyle.name}:${eyeStyle.name}:" +
            "${icon.kind}:${icon.value}:${iconSize.name}:$ecLevelOverride:$iconStamp:${effectiveConfig.name}:$payload"
        if (useCache) {
            cache.get(key)?.takeIf { it.bitmap != null && !it.bitmap.isRecycled }?.let { return it }
        }

        val ecLevel = when {
            activeIcon -> ErrorCorrectionLevel.H
            ecLevelOverride == QrEcLevel.H -> ErrorCorrectionLevel.H
            ecLevelOverride == QrEcLevel.Q -> ErrorCorrectionLevel.Q
            else -> ErrorCorrectionLevel.M
        }
        val baseQr = encodeMatrixBitmap(
            payload = payload,
            targetSizePx = effectiveSize,
            quietZoneModules = quietZoneModules,
            fgColor = safeFg,
            bgColor = bgColor,
            eyeColor = safeEye,
            patternStyle = patternStyle,
            eyeStyle = eyeStyle,
            ecLevel = ecLevel,
            config = effectiveConfig
        ) ?: return QrRenderResult(null)

        val result = if (!activeIcon) {
            QrRenderResult(baseQr, iconDropped = false)
        } else {
            val primaryFraction = iconSize.fraction
            val withPrimary = composeWithIcon(context!!, baseQr, icon, primaryFraction, safeFg, bgColor)
            if (withPrimary != null && isDecodable(withPrimary)) {
                baseQr.recycle()
                QrRenderResult(withPrimary, iconDropped = false)
            } else {
                withPrimary?.recycle()
                if (primaryFraction > 0.14f) {
                    val withSmall = composeWithIcon(context, baseQr, icon, 0.14f, safeFg, bgColor)
                    if (withSmall != null && isDecodable(withSmall)) {
                        baseQr.recycle()
                        QrRenderResult(withSmall, iconDropped = false)
                    } else {
                        withSmall?.recycle()
                        QrRenderResult(baseQr, iconDropped = true)
                    }
                } else {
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
        eyeColor: Int? = null,
        patternStyle: QrPatternStyle = QrPatternStyle.SQUARE,
        eyeStyle: QrEyeStyle = QrEyeStyle.SQUARE,
        icon: QrIcon = QrIcon.NONE,
        iconSize: QrIconSize = QrIconSize.MEDIUM,
        ecLevelOverride: QrEcLevel = QrEcLevel.AUTO,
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
        eyeColor = eyeColor,
        patternStyle = patternStyle,
        eyeStyle = eyeStyle,
        icon = icon,
        iconSize = iconSize,
        ecLevelOverride = ecLevelOverride,
        config = config,
        useCache = useCache,
        allowUpscale = allowUpscale
    ).bitmap

    private fun isFinderModule(x: Int, y: Int, size: Int): Boolean {
        val topLeft = x < 7 && y < 7
        val topRight = x >= size - 7 && y < 7
        val bottomLeft = x < 7 && y >= size - 7
        return topLeft || topRight || bottomLeft
    }

    private fun encodeMatrixBitmap(
        payload: String,
        targetSizePx: Int,
        quietZoneModules: Int,
        fgColor: Int,
        bgColor: Int,
        eyeColor: Int,
        patternStyle: QrPatternStyle,
        eyeStyle: QrEyeStyle,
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

        // Fast pixel-buffer path for classic unstyled square QR codes
        if (patternStyle == QrPatternStyle.SQUARE && eyeStyle == QrEyeStyle.SQUARE && eyeColor == fgColor) {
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

        // Anti-aliased styled path (rounded/dots pattern + custom eye shape/color)
        val bitmap = Bitmap.createBitmap(exactSize, exactSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(bgColor)

        val modPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgColor }
        val m = modulePx.toFloat()
        val rect = RectF()

        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (!matrix.get(x, y) || isFinderModule(x, y, matrix.width)) continue
                val left = (x + quietZoneModules) * m
                val top = (y + quietZoneModules) * m
                when (patternStyle) {
                    QrPatternStyle.SQUARE -> canvas.drawRect(left, top, left + m, top + m, modPaint)
                    QrPatternStyle.ROUNDED -> {
                        val pad = m * 0.06f
                        rect.set(left + pad, top + pad, left + m - pad, top + m - pad)
                        canvas.drawRoundRect(rect, m * 0.34f, m * 0.34f, modPaint)
                    }
                    QrPatternStyle.DOTS -> {
                        val cx = left + m * 0.5f
                        val cy = top + m * 0.5f
                        canvas.drawCircle(cx, cy, m * 0.44f, modPaint)
                    }
                }
            }
        }

        drawFinderEye(canvas, matrix, 0, 0, quietZoneModules, m, eyeStyle, eyeColor, bgColor)
        drawFinderEye(canvas, matrix, matrix.width - 7, 0, quietZoneModules, m, eyeStyle, eyeColor, bgColor)
        drawFinderEye(canvas, matrix, 0, matrix.height - 7, quietZoneModules, m, eyeStyle, eyeColor, bgColor)
        return bitmap
    }

    private fun drawFinderEye(
        canvas: Canvas,
        @Suppress("UNUSED_PARAMETER") matrix: BitMatrix,
        mx: Int,
        my: Int,
        quietZoneModules: Int,
        m: Float,
        eyeStyle: QrEyeStyle,
        eyeColor: Int,
        bgColor: Int
    ) {
        val left = (mx + quietZoneModules) * m
        val top = (my + quietZoneModules) * m
        val outer = 7f * m
        val innerGap = 5f * m
        val pupil = 3f * m

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = eyeColor }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }

        val outerRect = RectF(left, top, left + outer, top + outer)
        val gapRect = RectF(left + m, top + m, left + m + innerGap, top + m + innerGap)
        val pupilRect = RectF(left + 2f * m, top + 2f * m, left + 2f * m + pupil, top + 2f * m + pupil)

        when (eyeStyle) {
            QrEyeStyle.SQUARE -> {
                canvas.drawRect(outerRect, paint)
                canvas.drawRect(gapRect, bgPaint)
                canvas.drawRect(pupilRect, paint)
            }
            QrEyeStyle.ROUNDED -> {
                canvas.drawRoundRect(outerRect, m * 1.9f, m * 1.9f, paint)
                canvas.drawRoundRect(gapRect, m * 1.2f, m * 1.2f, bgPaint)
                canvas.drawRoundRect(pupilRect, m * 0.9f, m * 0.9f, paint)
            }
            QrEyeStyle.CIRCLE -> {
                val cx = left + outer * 0.5f
                val cy = top + outer * 0.5f
                canvas.drawCircle(cx, cy, outer * 0.5f, paint)
                canvas.drawCircle(cx, cy, innerGap * 0.5f, bgPaint)
                canvas.drawCircle(cx, cy, pupil * 0.5f, paint)
            }
        }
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
                val resId = presetDrawableRes(icon.value)
                val d = resId?.let { ContextCompat.getDrawable(context, it)?.mutate() }
                if (d != null) {
                    if (!isColorBrandIcon(icon.value)) {
                        d.colorFilter = BlendModeColorFilterCompat.createBlendModeColorFilterCompat(
                            fgColor,
                            BlendModeCompat.SRC_IN
                        )
                    } else {
                        d.colorFilter = null
                    }
                    d.setBounds(il, it, ir, ib)
                    d.draw(canvas)
                    true
                } else false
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
                val img = ImageStore.loadSavedBitmapSync(icon.value, 256)
                if (img != null) {
                    try {
                        val dst = RectF(il.toFloat(), it.toFloat(), ir.toFloat(), ib.toFloat())
                        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        canvas.drawBitmap(img, null, dst, p)
                    } finally {
                        img.recycle()
                    }
                    true
                } else false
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

    private val COLOR_BRAND_KEYS = setOf(
        "gpay", "phonepe", "paytm", "bhim", "cred", "navi", "amazonpay", "mobikwik"
    )

    /** True when the preset icon should render in its original full brand colors rather than monochrome tint. */
    fun isColorBrandIcon(key: String): Boolean = key in COLOR_BRAND_KEYS

    fun presetDrawableRes(key: String): Int? = when (key) {
        "upi" -> R.drawable.ic_upi
        "gpay" -> R.drawable.ic_gpay
        "phonepe" -> R.drawable.ic_phonepe
        "paytm" -> R.drawable.ic_paytm
        "bhim" -> R.drawable.ic_bhim
        "cred" -> R.drawable.ic_cred
        "navi" -> R.drawable.ic_navi
        "amazonpay" -> R.drawable.ic_amazonpay
        "mobikwik" -> R.drawable.ic_mobikwik
        "wifi" -> R.drawable.ic_wifi
        "social" -> R.drawable.ic_social
        "contact" -> R.drawable.ic_contact
        "email" -> R.drawable.ic_email
        "phone" -> R.drawable.ic_phone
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

    /** Generates a high-resolution exportable PNG bitmap with optional frame/label underneath. */
    fun generateExportBitmap(
        context: Context,
        title: String,
        payload: String,
        fgColor: Int = Color.BLACK,
        bgColor: Int = Color.WHITE,
        eyeColor: Int? = null,
        patternStyle: QrPatternStyle = QrPatternStyle.SQUARE,
        eyeStyle: QrEyeStyle = QrEyeStyle.SQUARE,
        icon: QrIcon = QrIcon.NONE,
        iconSize: QrIconSize = QrIconSize.MEDIUM,
        ecLevelOverride: QrEcLevel = QrEcLevel.AUTO,
        frameStyle: QrFrameStyle = QrFrameStyle.LABEL,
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
            eyeColor = eyeColor,
            patternStyle = patternStyle,
            eyeStyle = eyeStyle,
            icon = icon,
            iconSize = iconSize,
            ecLevelOverride = ecLevelOverride,
            config = Bitmap.Config.ARGB_8888,
            useCache = false
        ).bitmap ?: return null

        val caption = when (frameStyle) {
            QrFrameStyle.NONE -> ""
            QrFrameStyle.LABEL -> title.trim()
            QrFrameStyle.SCAN_ME -> if (title.isBlank()) "SCAN ME" else "SCAN ME · ${title.trim()}"
        }
        if (caption.isEmpty()) return qr

        val captionHeight = (qr.width * 0.13f).toInt().coerceAtLeast(80)
        val framePad = if (frameStyle == QrFrameStyle.SCAN_ME) (qr.width * 0.03f).toInt() else 0
        val outW = qr.width + framePad * 2
        val outH = qr.height + captionHeight + framePad * 2
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(bgColor)
        if (frameStyle == QrFrameStyle.SCAN_ME) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = safeFg
                style = Paint.Style.STROKE
                strokeWidth = (qr.width * 0.012f).coerceAtLeast(6f)
            }
            val inset = borderPaint.strokeWidth * 0.5f + 4f
            canvas.drawRoundRect(
                RectF(inset, inset, outW - inset, outH - inset),
                qr.width * 0.05f,
                qr.width * 0.05f,
                borderPaint
            )
        }
        canvas.drawBitmap(qr, framePad.toFloat(), framePad.toFloat(), null)
        qr.recycle()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = safeFg
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = (captionHeight * 0.42f).coerceAtMost(sizePx * 0.055f)
        }
        val maxTextWidth = outW * 0.86f
        val displayTitle = ellipsize(caption, paint, maxTextWidth)
        val baseline = outH - framePad - captionHeight * 0.48f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(displayTitle, outW / 2f, baseline, paint)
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
