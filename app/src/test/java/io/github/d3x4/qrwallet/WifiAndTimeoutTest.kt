package io.github.d3x4.qrwallet

import io.github.d3x4.qrwallet.data.BackupCrypto
import io.github.d3x4.qrwallet.data.MetaKeys
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.WalletState
import io.github.d3x4.qrwallet.data.WidgetAmountTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiAndTimeoutTest {

    @Test
    fun wifiPayloadEscapesAndRoundTrips() {
        val payload = PayloadBuilder.buildWifi(
            ssid = "Cafe;Wi:Fi",
            password = "p@ss\\word;1",
            security = "WPA",
            hidden = true
        )
        assertEquals("WIFI:T:WPA;S:Cafe\\;Wi\\:Fi;P:p@ss\\\\word\\;1;H:true;;", payload)

        val detected = PayloadBuilder.detectScannedQr(payload)
        assertNotNull(detected)
        assertEquals(QrType.WIFI, detected!!.type)
        assertEquals("Cafe;Wi:Fi", detected.meta[MetaKeys.WIFI_SSID])
        assertEquals("p@ss\\word;1", detected.meta[MetaKeys.WIFI_PASSWORD])
        assertEquals("WPA", detected.meta[MetaKeys.WIFI_SECURITY])
        assertEquals("true", detected.meta[MetaKeys.WIFI_HIDDEN])
    }

    @Test
    fun wpa3AndOpenWifiPayloads() {
        assertEquals("WIFI:T:SAE;S:Home5G;P:secret123;;", PayloadBuilder.buildWifi("Home5G", "secret123", "WPA3", false))
        assertEquals("WIFI:T:nopass;S:Guest;;", PayloadBuilder.buildWifi("Guest", "ignored", "nopass", false))
    }

    @Test
    fun emailAndPhoneRoundTrip() {
        val mail = PayloadBuilder.buildEmail("hi@example.com", "Hello", "Test body")
        assertTrue(mail.startsWith("mailto:hi@example.com?"))
        val parsedMail = PayloadBuilder.detectScannedQr(mail)
        assertEquals(QrType.EMAIL, parsedMail?.type)
        assertEquals("hi@example.com", parsedMail?.meta?.get(MetaKeys.EMAIL_TO))
        assertEquals("Hello", parsedMail?.meta?.get(MetaKeys.EMAIL_SUBJECT))
        assertEquals("Test body", parsedMail?.meta?.get(MetaKeys.EMAIL_BODY))

        val tel = PayloadBuilder.buildPhone("+91 98765 43210")
        assertEquals("tel:+919876543210", tel)
        val parsedTel = PayloadBuilder.detectScannedQr(tel)
        assertEquals(QrType.PHONE, parsedTel?.type)
        assertEquals("+919876543210", parsedTel?.meta?.get(MetaKeys.PHONE_NUMBER))
    }

    @Test
    fun widgetAmountTimeoutComputesFutureTimestamps() {
        val now = 1_700_000_000_000L
        assertNull(WidgetAmountTimeout.OFF.expiresAt(now))
        assertEquals(now + 15L * 60_000L, WidgetAmountTimeout.MIN_15.expiresAt(now))
        assertEquals(now + 60L * 60_000L, WidgetAmountTimeout.HOUR_1.expiresAt(now))
        val midnight = WidgetAmountTimeout.MIDNIGHT.expiresAt(now)
        assertNotNull(midnight)
        assertTrue(midnight!! > now)
    }

    @Test
    fun resetDurationHelpersClampAndFormat() {
        assertNull(WalletState.clampResetSeconds(null))
        assertEquals(5, WalletState.clampResetSeconds(1))
        assertEquals(3600, WalletState.clampResetSeconds(9999))
        assertEquals("Off", WalletState.formatResetDuration(null))
        assertEquals("45s", WalletState.formatResetDuration(45))
        assertEquals("1m", WalletState.formatResetDuration(60))
        assertEquals("3m", WalletState.formatResetDuration(180))
        assertEquals("5m", WalletState.formatResetDuration(300))
        assertEquals("1m 30s", WalletState.formatResetDuration(90))
    }

    @Test
    fun backupCryptoRoundTripsAndRejectsWrongPassword() {
        val plain = """{"items":[{"id":"1","name":"Test"}]}"""
        assertFalse(BackupCrypto.isEncryptedEnvelope(plain))

        val encrypted = BackupCrypto.encrypt(plain, "correct-horse")
        assertTrue(BackupCrypto.isEncryptedEnvelope(encrypted))

        val ok = BackupCrypto.decrypt(encrypted, "correct-horse")
        assertTrue(ok.isSuccess)
        assertEquals(plain, ok.getOrThrow())

        val bad = BackupCrypto.decrypt(encrypted, "wrong-password")
        assertTrue(bad.isFailure)
    }
}
