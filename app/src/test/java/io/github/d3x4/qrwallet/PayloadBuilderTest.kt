package io.github.d3x4.qrwallet

import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.SocialPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PayloadBuilderTest {

    @Test
    fun buildUpi_encodesValuesAndOmitsBlankOptionalFields() {
        val dynamic = PayloadBuilder.buildUpi("chai@okaxis", "Chai Shop", "", "")
        assertEquals("upi://pay?pa=chai%40okaxis&pn=Chai%20Shop&cu=INR", dynamic)

        val fixed = PayloadBuilder.buildUpi("shop@upi", "My Shop", "250.50", "Order 1")
        assertEquals("upi://pay?pa=shop%40upi&pn=My%20Shop&am=250.50&cu=INR&tn=Order%201", fixed)
    }

    @Test
    fun buildVCard_escapesSpecialChars() {
        val vcard = PayloadBuilder.buildVCard("Jane Doe", "+91 9876543210", "j@e.com", "A; B, Inc")
        assertTrue(vcard.contains("BEGIN:VCARD"))
        assertTrue(vcard.contains("VERSION:3.0"))
        assertTrue(vcard.contains("FN:Jane Doe"))
        assertTrue(vcard.contains("N:Doe;Jane;;;"))
        assertTrue(vcard.contains("ORG:A\\; B\\, Inc"))
        assertTrue(vcard.endsWith("END:VCARD"))
    }

    @Test
    fun buildSocialAndLinks_normalizeAndValidate() {
        assertEquals("https://wa.me/919876543210?text=Hello%20world", PayloadBuilder.buildWhatsApp("+91 98765-43210", "Hello world"))
        assertEquals("https://instagram.com/d3x4.dev", PayloadBuilder.buildSocialUrl(SocialPlatform.INSTAGRAM, "@d3x4.dev"))
        assertNull(PayloadBuilder.validateSocialHandle(SocialPlatform.INSTAGRAM, "@d3x4.dev"))
        assertNotNull(PayloadBuilder.validateSocialHandle(SocialPlatform.INSTAGRAM, "bad handle!"))
        assertEquals("https://example.com", PayloadBuilder.normalizeUrl("example.com"))
        assertEquals("http://localhost:8080", PayloadBuilder.normalizeUrl("http://localhost:8080"))
        assertEquals("geo:19.0760,72.8777?q=19.0760,72.8777(Home)", PayloadBuilder.buildLocationCoords("19.0760", "72.8777", "Home"))
    }
}
