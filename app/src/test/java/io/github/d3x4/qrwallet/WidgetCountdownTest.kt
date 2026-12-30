package io.github.d3x4.qrwallet

import io.github.d3x4.qrwallet.widget.formatMinimalCountdown
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetCountdownTest {

    @Test
    fun formatsMinutesAndSecondsWithoutLeadingZeros() {
        assertEquals("12M", formatMinimalCountdown(12L * 60_000L))
        assertEquals("3M", formatMinimalCountdown(180_000L))
        assertEquals("3M", formatMinimalCountdown(121_000L))
        assertEquals("2M", formatMinimalCountdown(61_000L))
        assertEquals("59s", formatMinimalCountdown(59_000L))
        assertEquals("9s", formatMinimalCountdown(9_000L))
        assertEquals("1s", formatMinimalCountdown(200L))
    }
}
