package io.github.d3x4.qrwallet

import io.github.d3x4.qrwallet.data.ContrastGuard
import io.github.d3x4.qrwallet.data.QrTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastGuardTest {

    @Test
    fun allBuiltInThemes_meetMinimumQrContrast() {
        QrTheme.entries.forEach { theme ->
            val ratio = ContrastGuard.contrastRatio(theme.fgArgb, theme.bgArgb)
            assertTrue(
                "Theme ${theme.label} ratio $ratio < ${ContrastGuard.MIN_QR_CONTRAST}",
                ratio >= ContrastGuard.MIN_QR_CONTRAST
            )
        }
    }

    @Test
    fun amberSetAmountButton_exceedsTenToOneContrast() {
        val ratio = ContrastGuard.contrastRatio(0xFF1F1400.toInt(), 0xFFFFC107.toInt())
        assertTrue("Expected >10:1, got $ratio", ratio > 10.0)
    }

    @Test
    fun ensureReadableForeground_fixesLowContrastPairs() {
        val lowFg = 0xFFEEEEEE.toInt()
        val lightBg = 0xFFFFFFFF.toInt()
        assertFalse(ContrastGuard.isReadable(lowFg, lightBg))
        assertEquals(0xFF000000.toInt(), ContrastGuard.ensureReadableForeground(lowFg, lightBg))

        val darkBg = 0xFF06303B.toInt()
        val badDarkFg = 0xFF102028.toInt()
        assertEquals(0xFFFFFFFF.toInt(), ContrastGuard.ensureReadableForeground(badDarkFg, darkBg))
    }
}
