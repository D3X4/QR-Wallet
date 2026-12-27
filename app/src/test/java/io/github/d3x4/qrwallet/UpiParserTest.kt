package io.github.d3x4.qrwallet

import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.SocialPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UpiParserTest {

    @Test
    fun parseUpi_decodesFullUri() {
        val parsed = PayloadBuilder.parseUpi(
            "upi://pay?pa=merchant%40bank&pn=Coffee%20House&am=150.00&cu=INR&tn=Table%204"
        )
        assertNotNull(parsed)
        assertEquals("merchant@bank", parsed!!.upiId)
        assertEquals("Coffee House", parsed.payeeName)
        assertEquals("150.00", parsed.amount)
        assertEquals("Table 4", parsed.note)
    }

    @Test
    fun parseUpi_handlesOptionalFieldsMissing() {
        val parsed = PayloadBuilder.parseUpi("UPI://PAY?pa=alice@upi")
        assertNotNull(parsed)
        assertEquals("alice@upi", parsed!!.upiId)
        assertEquals("", parsed.payeeName)
        assertEquals("", parsed.amount)
        assertEquals("", parsed.note)
    }

    @Test
    fun parseUpi_rejectsInvalidOrNonUpiUris() {
        assertNull(PayloadBuilder.parseUpi("https://example.com"))
        assertNull(PayloadBuilder.parseUpi("upi://pay?pn=NoId"))
        assertNull(PayloadBuilder.parseUpi("upi://pay?pa=invalid-id"))
        assertNull(PayloadBuilder.parseUpi(""))
    }

    @Test
    fun withUpiAmount_preservesParamsAndProtectsSignedPayloads() {
        val unsigned = "upi://pay?pa=shop@upi&pn=Shop&mc=5411&cu=INR"
        assertEquals(
            "upi://pay?pa=shop@upi&pn=Shop&mc=5411&cu=INR&am=250",
            PayloadBuilder.withUpiAmount(unsigned, "250")
        )
        assertEquals(
            "upi://pay?pa=shop@upi&pn=Shop&mc=5411&cu=INR&am=500",
            PayloadBuilder.withUpiAmount("$unsigned&am=250", "500")
        )
        val signed = "upi://pay?pa=shop@upi&am=100&sign=ABC123=="
        assertEquals(signed, PayloadBuilder.withUpiAmount(signed, "999"))
        assertEquals("website link", PayloadBuilder.classifyNonUpiPayload("https://example.com"))
        assertEquals("contact", PayloadBuilder.classifyNonUpiPayload("BEGIN:VCARD\nVERSION:3.0\nEND:VCARD"))
        assertEquals("text", PayloadBuilder.classifyNonUpiPayload("Hello there"))
    }

    @Test
    fun detectScannedQr_classifiesAllSupportedTypesVerbatim() {
        val upi = PayloadBuilder.detectScannedQr("upi://pay?pa=tea@okaxis&pn=Tea%20Stall&sign=XYZ")!!
        assertEquals(QrType.UPI, upi.type)
        assertEquals("Tea Stall", upi.suggestedName)
        assertEquals("upi://pay?pa=tea@okaxis&pn=Tea%20Stall&sign=XYZ", upi.payload)

        val vcard = PayloadBuilder.detectScannedQr("BEGIN:VCARD\nVERSION:3.0\nFN:Alice\nTEL:+911234567890\nEND:VCARD")!!
        assertEquals(QrType.CONTACT, vcard.type)
        assertEquals("Alice", vcard.suggestedName)

        val wa = PayloadBuilder.detectScannedQr("https://wa.me/919876543210?text=Hi")!!
        assertEquals(QrType.SOCIAL, wa.type)
        assertEquals(SocialPlatform.WHATSAPP, wa.socialPlatform)

        val ig = PayloadBuilder.detectScannedQr("https://www.instagram.com/d3x4.dev/")!!
        assertEquals(QrType.SOCIAL, ig.type)
        assertEquals(SocialPlatform.INSTAGRAM, ig.socialPlatform)
        assertEquals("@d3x4.dev", ig.suggestedName)

        val fb = PayloadBuilder.detectScannedQr("https://facebook.com/mypage")!!
        assertEquals(QrType.SOCIAL, fb.type)
        assertEquals(SocialPlatform.FACEBOOK, fb.socialPlatform)

        val gh = PayloadBuilder.detectScannedQr("https://github.com/D3X4")!!
        assertEquals(QrType.SOCIAL, gh.type)
        assertEquals(SocialPlatform.GITHUB, gh.socialPlatform)

        val loc = PayloadBuilder.detectScannedQr("https://maps.app.goo.gl/abc123")!!
        assertEquals(QrType.LOCATION, loc.type)

        val link = PayloadBuilder.detectScannedQr("https://example.com/hello")!!
        assertEquals(QrType.LINK, link.type)
        assertEquals("example.com", link.suggestedName)

        val txt = PayloadBuilder.detectScannedQr("Hello world")!!
        assertEquals(QrType.TEXT, txt.type)
        assertEquals("Hello world", txt.suggestedName)
    }
}
