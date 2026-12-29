package io.github.d3x4.qrwallet

import io.github.d3x4.qrwallet.data.WalletState
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickAmountsTest {

    @Test
    fun defaultQuickAmountsMatchLegacyPresets() {
        assertEquals(listOf("50", "100", "500", "1000"), WalletState().quickAmounts)
    }

    @Test
    fun sanitizeFiltersInvalidDeduplicatesAndCapsAtFour() {
        val result = WalletState.sanitizeQuickAmounts(
            listOf(" 20 ", "", "0", "-5", "100", "20", "abc", "250.5", "500", "999")
        )
        assertEquals(listOf("20", "100", "250.5", "500"), result)
    }

    @Test
    fun sanitizeFallsBackToDefaultsWhenEmpty() {
        assertEquals(
            WalletState.DEFAULT_QUICK_AMOUNTS,
            WalletState.sanitizeQuickAmounts(listOf("", "   ", "0", "bad"))
        )
    }
}
