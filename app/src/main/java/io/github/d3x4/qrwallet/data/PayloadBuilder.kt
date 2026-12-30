package io.github.d3x4.qrwallet.data

import java.net.URLDecoder
import java.net.URLEncoder

data class ParsedUpi(
    val upiId: String,
    val payeeName: String = "",
    val amount: String = "",
    val note: String = ""
)

data class ScannedQr(
    val type: QrType,
    val socialPlatform: SocialPlatform? = null,
    val suggestedName: String,
    val payload: String,
    val meta: Map<String, String> = emptyMap(),
    val parsedUpi: ParsedUpi? = null
)

object PayloadBuilder {
    private val upiIdRegex = Regex("^[a-zA-Z0-9._\\-]{2,}@[a-zA-Z0-9]{2,}$")
    private val amountRegex = Regex("^\\d{1,7}(\\.\\d{1,2})?$")
    private val phoneDigitsRegex = Regex("^\\d{7,15}$")
    private val bareDomainRegex = Regex("^(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(?:/.*)?$")

    fun hasUpiSignature(payload: String): Boolean =
        Regex("(?:[?&])sign=[^&#]+", RegexOption.IGNORE_CASE).containsMatchIn(payload)

    /** Returns null if valid, otherwise an error message. */
    fun validateUpiId(raw: String): String? {
        val v = raw.trim()
        return when {
            v.isEmpty() -> "UPI ID is required"
            !upiIdRegex.matches(v) -> "Enter a valid UPI ID (e.g. name@bank)"
            else -> null
        }
    }

    fun validateAmount(raw: String, required: Boolean = false): String? {
        val v = raw.trim()
        if (v.isEmpty()) return if (required) "Enter an amount" else null
        if (!amountRegex.matches(v)) return "Enter a valid amount (up to 2 decimals)"
        val num = v.toDoubleOrNull() ?: return "Enter a valid amount"
        if (num <= 0.0) return "Amount must be greater than 0"
        return null
    }

    fun buildUpi(upiId: String, payeeName: String, amount: String, note: String): String {
        val params = buildList {
            add("pa=${encode(upiId.trim())}")
            payeeName.trim().takeIf { it.isNotEmpty() }?.let { add("pn=${encode(it)}") }
            amount.trim().takeIf { it.isNotEmpty() }?.let { add("am=${encode(it)}") }
            add("cu=INR")
            note.trim().takeIf { it.isNotEmpty() }?.let { add("tn=${encode(it)}") }
        }
        return "upi://pay?${params.joinToString("&")}"
    }

    fun buildUpiWithAmount(item: QrItem, amount: String): String =
        if (item.payload.startsWith("upi://pay?", ignoreCase = true)) {
            withUpiAmount(item.payload, amount)
        } else {
            buildUpi(
                upiId = item.meta[MetaKeys.UPI_ID].orEmpty(),
                payeeName = item.meta[MetaKeys.UPI_NAME].orEmpty(),
                amount = amount,
                note = item.meta[MetaKeys.UPI_NOTE].orEmpty()
            )
        }

    /**
     * Replaces, appends, or removes `am=` inside an existing `upi://pay?...` payload
     * while preserving all other query parameters verbatim. Never modifies signed payloads.
     */
    fun withUpiAmount(originalPayload: String, amount: String): String {
        val trimmed = originalPayload.trim()
        if (hasUpiSignature(trimmed)) return trimmed
        if (!trimmed.startsWith("upi://pay?", ignoreCase = true)) return trimmed

        val qIdx = trimmed.indexOf('?')
        val prefix = trimmed.substring(0, qIdx + 1)
        val afterQ = trimmed.substring(qIdx + 1)
        val fragment = if ('#' in afterQ) "#" + afterQ.substringAfter('#') else ""
        val query = afterQ.substringBefore('#')
        val cleanAmt = amount.trim()

        val parts = query.split('&').filter { it.isNotEmpty() }.toMutableList()
        val amIdx = parts.indexOfFirst { it.startsWith("am=", ignoreCase = true) }
        if (cleanAmt.isEmpty()) {
            if (amIdx >= 0) parts.removeAt(amIdx)
        } else {
            val encodedParam = "am=${encode(cleanAmt)}"
            if (amIdx >= 0) parts[amIdx] = encodedParam else parts.add(encodedParam)
        }
        return prefix + parts.joinToString("&") + fragment
    }

    /** Parses a `upi://pay?...` URI into structured fields. Returns null if invalid. */
    fun parseUpi(rawUri: String): ParsedUpi? {
        val trimmed = rawUri.trim()
        if (!trimmed.startsWith("upi://pay", ignoreCase = true) || !trimmed.contains('?')) return null
        val query = trimmed.substringAfter('?').substringBefore('#')
        if (query.isBlank()) return null

        val params = mutableMapOf<String, String>()
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val key = pair.substring(0, eq).lowercase()
            val value = runCatching {
                URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
            }.getOrDefault(pair.substring(eq + 1))
            params[key] = value
        }

        val pa = params["pa"]?.trim().orEmpty()
        if (pa.isEmpty() || !pa.contains('@')) return null

        return ParsedUpi(
            upiId = pa,
            payeeName = params["pn"]?.trim().orEmpty(),
            amount = params["am"]?.trim().orEmpty(),
            note = params["tn"]?.trim().orEmpty()
        )
    }

    fun buildWifi(ssid: String, password: String, security: String, hidden: Boolean): String {
        val sec = when (security.uppercase()) {
            "WEP" -> "WEP"
            "SAE", "WPA3" -> "SAE"
            "NOPASS", "OPEN" -> "nopass"
            else -> "WPA"
        }
        return buildString {
            append("WIFI:")
            append("T:$sec;")
            append("S:${escapeWifi(ssid.trim())};")
            if (sec != "nopass" && password.isNotEmpty()) {
                append("P:${escapeWifi(password)};")
            }
            if (hidden) append("H:true;")
            append(';')
        }
    }

    fun buildEmail(to: String, subject: String = "", body: String = ""): String {
        val cleanTo = to.trim()
        val params = buildList {
            subject.trim().takeIf { it.isNotEmpty() }?.let { add("subject=${encode(it)}") }
            body.trim().takeIf { it.isNotEmpty() }?.let { add("body=${encode(it)}") }
        }
        return if (params.isEmpty()) "mailto:$cleanTo" else "mailto:$cleanTo?${params.joinToString("&")}"
    }

    fun buildPhone(raw: String): String {
        val cleaned = raw.trim().filter { it.isDigit() || it == '+' }
        return "tel:$cleaned"
    }

    fun buildVCard(name: String, phone: String, email: String, org: String): String = buildString {
        val cleanName = name.trim()
        val parts = cleanName.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val first = parts.firstOrNull().orEmpty()
        val last = if (parts.size > 1) parts.drop(1).joinToString(" ") else ""

        appendLine("BEGIN:VCARD")
        appendLine("VERSION:3.0")
        appendLine("FN:${escapeVCard(cleanName)}")
        appendLine("N:${escapeVCard(last)};${escapeVCard(first)};;;")
        phone.trim().takeIf { it.isNotEmpty() }?.let { appendLine("TEL:$it") }
        email.trim().takeIf { it.isNotEmpty() }?.let { appendLine("EMAIL:${escapeVCard(it)}") }
        org.trim().takeIf { it.isNotEmpty() }?.let { appendLine("ORG:${escapeVCard(it)}") }
        append("END:VCARD")
    }

    fun normalizeUrl(raw: String): String {
        val v = raw.trim()
        if (v.isEmpty()) return ""
        return if (v.contains("://")) v else "https://$v"
    }

    fun validateCoordinates(latRaw: String, lngRaw: String): String? {
        val lat = latRaw.trim().toDoubleOrNull() ?: return "Enter a valid latitude (-90 to 90)"
        val lng = lngRaw.trim().toDoubleOrNull() ?: return "Enter a valid longitude (-180 to 180)"
        if (lat !in -90.0..90.0) return "Latitude must be between -90 and 90"
        if (lng !in -180.0..180.0) return "Longitude must be between -180 and 180"
        return null
    }

    fun buildLocationCoords(lat: String, lng: String, label: String): String {
        val la = lat.trim()
        val lo = lng.trim()
        val q = label.trim().takeIf { it.isNotEmpty() }
            ?.let { "$la,$lo(${encode(it)})" } ?: "$la,$lo"
        return "geo:$la,$lo?q=$q"
    }

    fun sanitizePhoneDigits(raw: String): String = raw.filter { it.isDigit() }

    fun validateWhatsAppPhone(raw: String): String? {
        val digits = sanitizePhoneDigits(raw)
        return when {
            digits.isEmpty() -> "Phone number with country code is required"
            !phoneDigitsRegex.matches(digits) -> "Enter 7–15 digits including country code"
            else -> null
        }
    }

    fun buildWhatsApp(phone: String, message: String): String {
        val digits = sanitizePhoneDigits(phone)
        val msg = message.trim()
        return if (msg.isEmpty()) "https://wa.me/$digits"
        else "https://wa.me/$digits?text=${encode(msg)}"
    }

    fun validateSocialHandle(platform: SocialPlatform, raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return "${platform.label} handle or link is required"
        if (clean.contains("://")) return null
        val stripped = clean.removePrefix("@").removePrefix("u/").removePrefix("r/")
        return if (stripped.isEmpty() || stripped.contains(' ')) {
            "Enter a valid ${platform.label} username or full link"
        } else null
    }

    fun buildSocialUrl(platform: SocialPlatform, raw: String): String {
        val clean = raw.trim()
        if (clean.contains("://")) return clean
        val stripped = clean.removePrefix("@")
        return when (platform) {
            SocialPlatform.REDDIT -> {
                if (stripped.startsWith("r/") || stripped.startsWith("u/")) {
                    "https://reddit.com/$stripped"
                } else {
                    "https://reddit.com/u/$stripped"
                }
            }
            SocialPlatform.LINKEDIN -> {
                if (stripped.startsWith("in/") || stripped.startsWith("company/")) {
                    "https://linkedin.com/$stripped"
                } else {
                    "https://linkedin.com/in/$stripped"
                }
            }
            else -> platform.baseUrl + stripped
        }
    }

    /** Auto-detects any QR's type & social sub-platform from link/content keywords while keeping [raw] verbatim. */
    fun detectScannedQr(raw: String): ScannedQr? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase()

        // 1. UPI payment
        parseUpi(text)?.let { upi ->
            return ScannedQr(
                type = QrType.UPI,
                suggestedName = upi.payeeName.ifBlank { upi.upiId },
                payload = text,
                meta = mapOf(
                    MetaKeys.UPI_ID to upi.upiId,
                    MetaKeys.UPI_NAME to upi.payeeName,
                    MetaKeys.UPI_FIXED to upi.amount.isNotBlank().toString(),
                    MetaKeys.UPI_AMOUNT to upi.amount,
                    MetaKeys.UPI_NOTE to upi.note
                ),
                parsedUpi = upi
            )
        }

        // 1b. Wi-Fi network config
        if (lower.startsWith("wifi:")) {
            val ssid = extractWifiField(text, "S")
            val pwd = extractWifiField(text, "P")
            val sec = extractWifiField(text, "T").ifBlank { if (pwd.isBlank()) "nopass" else "WPA" }
            val hidden = extractWifiField(text, "H").equals("true", ignoreCase = true)
            return ScannedQr(
                type = QrType.WIFI,
                suggestedName = ssid.ifBlank { "Wi-Fi" },
                payload = text,
                meta = mapOf(
                    MetaKeys.WIFI_SSID to ssid,
                    MetaKeys.WIFI_PASSWORD to pwd,
                    MetaKeys.WIFI_SECURITY to if (sec.equals("nopass", true)) "nopass" else sec.uppercase(),
                    MetaKeys.WIFI_HIDDEN to hidden.toString()
                )
            )
        }

        // 2. Contact (vCard / MeCard)
        if (lower.startsWith("begin:vcard") || lower.startsWith("mecard:")) {
            val fn = if (lower.startsWith("begin:vcard")) extractVCardField(text, "FN")
            else text.substringAfter("N:", "").substringBefore(';').trim()
            val tel = if (lower.startsWith("begin:vcard")) extractVCardField(text, "TEL")
            else text.substringAfter("TEL:", "").substringBefore(';').trim()
            val email = if (lower.startsWith("begin:vcard")) extractVCardField(text, "EMAIL")
            else text.substringAfter("EMAIL:", "").substringBefore(';').trim()
            val org = if (lower.startsWith("begin:vcard")) extractVCardField(text, "ORG") else ""
            return ScannedQr(
                type = QrType.CONTACT,
                suggestedName = fn.ifBlank { tel.ifBlank { "Contact" } },
                payload = text,
                meta = mapOf(
                    MetaKeys.CONTACT_NAME to fn,
                    MetaKeys.CONTACT_PHONE to tel.filter { it.isDigit() },
                    MetaKeys.CONTACT_EMAIL to email,
                    MetaKeys.CONTACT_ORG to org
                )
            )
        }

        // 2b. Email (mailto:)
        if (lower.startsWith("mailto:")) {
            val rest = text.substringAfter("mailto:", "")
            val to = rest.substringBefore('?').trim()
            val query = if ('?' in rest) rest.substringAfter('?') else ""
            val params = query.split('&').mapNotNull { pair ->
                val eq = pair.indexOf('=')
                if (eq <= 0) null
                else pair.substring(0, eq).lowercase() to runCatching {
                    URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                }.getOrDefault(pair.substring(eq + 1))
            }.toMap()
            return ScannedQr(
                type = QrType.EMAIL,
                suggestedName = to.ifBlank { "Email" },
                payload = text,
                meta = mapOf(
                    MetaKeys.EMAIL_TO to to,
                    MetaKeys.EMAIL_SUBJECT to params["subject"].orEmpty(),
                    MetaKeys.EMAIL_BODY to params["body"].orEmpty()
                )
            )
        }

        // 2c. Telephone (tel:)
        if (lower.startsWith("tel:")) {
            val num = text.substringAfter("tel:", "").trim()
            return ScannedQr(
                type = QrType.PHONE,
                suggestedName = num.ifBlank { "Phone" },
                payload = text,
                meta = mapOf(MetaKeys.PHONE_NUMBER to num)
            )
        }

        // 3. Location (geo URI or Google Maps keywords)
        if (lower.startsWith("geo:") ||
            listOf("maps.google.", "google.com/maps", "goo.gl/maps", "maps.app.goo.gl", "maps.apple.com", "openstreetmap.org")
                .any { it in lower }
        ) {
            return ScannedQr(
                type = QrType.LOCATION,
                suggestedName = "Location",
                payload = text,
                meta = if (lower.startsWith("geo:")) {
                    val coords = text.substringAfter("geo:").substringBefore('?').split(',')
                    mapOf(
                        MetaKeys.LOC_MODE to "coords",
                        MetaKeys.LOC_LAT to coords.getOrNull(0).orEmpty().trim(),
                        MetaKeys.LOC_LNG to coords.getOrNull(1).orEmpty().trim()
                    )
                } else {
                    mapOf(MetaKeys.LOC_MODE to "link", MetaKeys.LOC_LINK to text)
                }
            )
        }

        // 4. Social platforms (auto-classifies into Social + sub-platform)
        detectSocialPlatform(lower)?.let { platform ->
            val handle = extractSocialHandle(platform, text)
            val meta = if (platform == SocialPlatform.WHATSAPP) {
                val digits = handle.filter { it.isDigit() }
                val msg = if ("text=" in text) {
                    runCatching {
                        URLDecoder.decode(text.substringAfter("text=").substringBefore('&'), "UTF-8")
                    }.getOrDefault("")
                } else ""
                mapOf(
                    MetaKeys.SOCIAL_PLATFORM to platform.name,
                    MetaKeys.WA_PHONE to digits,
                    MetaKeys.WA_MESSAGE to msg
                )
            } else {
                mapOf(
                    MetaKeys.SOCIAL_PLATFORM to platform.name,
                    MetaKeys.SOCIAL_HANDLE to handle
                )
            }
            val label = when {
                platform == SocialPlatform.WHATSAPP && handle.isNotBlank() -> "WhatsApp +${handle.filter { it.isDigit() }}"
                handle.isNotBlank() -> "@${handle.removePrefix("@")}"
                else -> platform.label
            }
            return ScannedQr(
                type = QrType.SOCIAL,
                socialPlatform = platform,
                suggestedName = label,
                payload = text,
                meta = meta
            )
        }

        // 5. General website / URL
        if (lower.startsWith("http://") || lower.startsWith("https://") ||
            lower.startsWith("www.") || bareDomainRegex.matches(text)
        ) {
            val host = normalizeUrl(text).substringAfter("://").substringBefore('/').removePrefix("www.")
            return ScannedQr(
                type = QrType.LINK,
                suggestedName = host.ifBlank { "Link" },
                payload = text,
                meta = mapOf(MetaKeys.LINK_URL to text)
            )
        }

        // 6. Plain text
        val firstLine = text.lineSequence().firstOrNull().orEmpty().trim()
        val shortName = if (firstLine.length > 28) firstLine.take(28).trimEnd() + "…" else firstLine
        return ScannedQr(
            type = QrType.TEXT,
            suggestedName = shortName.ifBlank { "Text QR" },
            payload = text,
            meta = mapOf(MetaKeys.TEXT_BODY to text)
        )
    }

    private fun detectSocialPlatform(lower: String): SocialPlatform? = when {
        "wa.me/" in lower || "api.whatsapp.com" in lower || "chat.whatsapp.com" in lower -> SocialPlatform.WHATSAPP
        "instagram.com" in lower || "instagr.am" in lower -> SocialPlatform.INSTAGRAM
        "facebook.com" in lower || "fb.com" in lower || "fb.me" in lower -> SocialPlatform.FACEBOOK
        "twitter.com" in lower || "://x.com" in lower || "www.x.com" in lower || lower.startsWith("x.com/") -> SocialPlatform.X
        "youtube.com" in lower || "youtu.be/" in lower -> SocialPlatform.YOUTUBE
        "t.me/" in lower || "telegram.me" in lower || "telegram.org" in lower -> SocialPlatform.TELEGRAM
        "linkedin.com" in lower -> SocialPlatform.LINKEDIN
        "snapchat.com" in lower -> SocialPlatform.SNAPCHAT
        "discord.gg/" in lower || "discord.com/invite" in lower -> SocialPlatform.DISCORD
        "github.com" in lower -> SocialPlatform.GITHUB
        "reddit.com" in lower || "redd.it/" in lower -> SocialPlatform.REDDIT
        else -> null
    }

    private fun extractSocialHandle(platform: SocialPlatform, raw: String): String {
        val afterHost = when (platform) {
            SocialPlatform.WHATSAPP -> raw.substringAfter("wa.me/", "").substringBefore('?')
            SocialPlatform.INSTAGRAM -> raw.substringAfter("instagram.com/", raw.substringAfter("instagr.am/", ""))
            SocialPlatform.FACEBOOK -> raw.substringAfter("facebook.com/", raw.substringAfter("fb.com/", ""))
            SocialPlatform.X -> raw.substringAfter("x.com/", raw.substringAfter("twitter.com/", ""))
            SocialPlatform.YOUTUBE -> raw.substringAfter("youtube.com/", raw.substringAfter("youtu.be/", ""))
            SocialPlatform.TELEGRAM -> raw.substringAfter("t.me/", raw.substringAfter("telegram.me/", ""))
            SocialPlatform.LINKEDIN -> raw.substringAfter("linkedin.com/in/", raw.substringAfter("linkedin.com/", ""))
            SocialPlatform.SNAPCHAT -> raw.substringAfter("snapchat.com/add/", raw.substringAfter("snapchat.com/", ""))
            SocialPlatform.DISCORD -> raw.substringAfter("discord.gg/", raw.substringAfter("discord.com/invite/", ""))
            SocialPlatform.GITHUB -> raw.substringAfter("github.com/", "")
            SocialPlatform.REDDIT -> raw.substringAfter("reddit.com/", "")
        }
        return afterHost.substringBefore('?').substringBefore('#').trim('/').removePrefix("@")
    }

    private fun extractVCardField(vcard: String, key: String): String =
        vcard.lineSequence()
            .firstOrNull { line ->
                val upper = line.uppercase()
                upper.startsWith("$key:") || upper.startsWith("$key;")
            }
            ?.substringAfter(':', "")
            ?.trim()
            .orEmpty()

    fun classifyNonUpiPayload(raw: String): String = when (detectScannedQr(raw)?.type) {
        QrType.LINK -> "website link"
        QrType.WIFI -> "Wi-Fi"
        QrType.CONTACT -> "contact"
        QrType.EMAIL -> "email"
        QrType.PHONE -> "phone"
        QrType.SOCIAL -> "social"
        QrType.LOCATION -> "location"
        QrType.TEXT -> "text"
        else -> "unknown"
    }

    private fun escapeWifi(value: String): String = value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace(":", "\\:")
        .replace("\"", "\\\"")

    private fun extractWifiField(payload: String, key: String): String {
        val body = if (payload.startsWith("WIFI:", ignoreCase = true)) payload.substring(5) else payload
        val target = "$key:"
        var i = 0
        while (i < body.length) {
            if (body.startsWith(target, i, ignoreCase = true) && (i == 0 || body[i - 1] == ';')) {
                val sb = StringBuilder()
                i += target.length
                while (i < body.length) {
                    val c = body[i]
                    if (c == '\\' && i + 1 < body.length) {
                        sb.append(body[i + 1])
                        i += 2
                    } else if (c == ';') {
                        return sb.toString()
                    } else {
                        sb.append(c)
                        i++
                    }
                }
                return sb.toString()
            }
            i++
        }
        return ""
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun escapeVCard(value: String): String = value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\n", "\\n")
}
