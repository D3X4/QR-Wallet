package io.github.d3x4.qrwallet.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure-JVM WCAG 2.1 contrast helper ensuring QR foreground/background pairs
 * remain reliably scannable across cameras and lighting conditions.
 */
object ContrastGuard {
    const val MIN_QR_CONTRAST = 4.5
    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    fun relativeLuminance(argb: Int): Double {
        val r = channel(((argb shr 16) and 0xFF) / 255.0)
        val g = channel(((argb shr 8) and 0xFF) / 255.0)
        val b = channel((argb and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    fun isReadable(fgArgb: Int, bgArgb: Int, minRatio: Double = MIN_QR_CONTRAST): Boolean =
        contrastRatio(fgArgb, bgArgb) >= minRatio

    /** Returns [fgArgb] if contrast >= [minRatio], otherwise black or white (whichever contrasts best). */
    fun ensureReadableForeground(fgArgb: Int, bgArgb: Int, minRatio: Double = MIN_QR_CONTRAST): Int {
        if (isReadable(fgArgb, bgArgb, minRatio)) return fgArgb
        return if (contrastRatio(BLACK, bgArgb) >= contrastRatio(WHITE, bgArgb)) BLACK else WHITE
    }

    private fun channel(c: Double): Double =
        if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}
