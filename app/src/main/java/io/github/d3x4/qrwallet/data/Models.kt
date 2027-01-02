package io.github.d3x4.qrwallet.data

import kotlinx.serialization.Serializable

@Serializable
enum class QrType(val label: String) {
    UPI("UPI"),
    SOCIAL("Social"),
    WIFI("Wi-Fi"),
    CONTACT("Contact"),
    EMAIL("Email"),
    PHONE("Phone"),
    LOCATION("Location"),
    LINK("Link"),
    TEXT("Text"),
    IMAGE("Image QR")
}

@Serializable
enum class QrPatternStyle(val label: String) {
    SQUARE("Square"),
    ROUNDED("Rounded"),
    DOTS("Dots")
}

@Serializable
enum class QrEyeStyle(val label: String) {
    SQUARE("Square"),
    ROUNDED("Rounded"),
    CIRCLE("Circle")
}

@Serializable
enum class QrIconSize(val label: String, val fraction: Float) {
    SMALL("Small", 0.14f),
    MEDIUM("Medium", 0.18f),
    LARGE("Large", 0.22f)
}

@Serializable
enum class QrEcLevel(val label: String) {
    AUTO("Auto"),
    M("M · 15%"),
    Q("Q · 25%"),
    H("H · 30%")
}

@Serializable
enum class QrFrameStyle(val label: String) {
    NONE("None"),
    LABEL("Label"),
    SCAN_ME("Scan Me")
}

@Serializable
enum class SocialPlatform(
    val label: String,
    val iconKey: String,
    val inputTitle: String,
    val placeholder: String,
    val baseUrl: String
) {
    WHATSAPP("WhatsApp", "whatsapp", "Number *", "98765 43210", "https://wa.me/"),
    INSTAGRAM("Instagram", "instagram", "Instagram *", "username", "https://instagram.com/"),
    FACEBOOK("Facebook", "facebook", "Facebook *", "username or page link", "https://facebook.com/"),
    X("X", "x", "X (Twitter) *", "handle", "https://x.com/"),
    YOUTUBE("YouTube", "youtube", "YouTube *", "@channel or link", "https://youtube.com/@"),
    TELEGRAM("Telegram", "telegram", "Telegram *", "username", "https://t.me/"),
    LINKEDIN("LinkedIn", "linkedin", "LinkedIn *", "username or profile link", "https://linkedin.com/in/"),
    SNAPCHAT("Snapchat", "snapchat", "Snapchat *", "username", "https://snapchat.com/add/"),
    DISCORD("Discord", "discord", "Discord *", "invite code or link", "https://discord.gg/"),
    GITHUB("GitHub", "github", "GitHub *", "username", "https://github.com/"),
    REDDIT("Reddit", "reddit", "Reddit *", "username or link", "https://reddit.com/u/");

    companion object {
        fun fromKey(key: String?): SocialPlatform =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) || it.iconKey.equals(key, ignoreCase = true) }
                ?: WHATSAPP
    }
}

@Serializable
enum class QrTheme(val label: String, val fgArgb: Int, val bgArgb: Int) {
    CLASSIC("Classic", 0xFF000000.toInt(), 0xFFFFFFFF.toInt()),
    MIDNIGHT("Midnight", 0xFF67E8F9.toInt(), 0xFF06303B.toInt()),
    OCEAN("Ocean", 0xFF083344.toInt(), 0xFFE0F7FA.toInt()),
    FOREST("Forest", 0xFF0A3622.toInt(), 0xFFE8F5E9.toInt()),
    AMBER("Amber", 0xFF1F1400.toInt(), 0xFFFFF3CD.toInt()),
    ROSE("Rose", 0xFF4A0E24.toInt(), 0xFFFCE7F3.toInt())
}

@Serializable
enum class QrIconKind {
    NONE, PRESET, EMOJI, IMAGE
}

@Serializable
data class QrIcon(
    val kind: QrIconKind = QrIconKind.NONE,
    val value: String = ""
) {
    val isActive: Boolean
        get() = kind != QrIconKind.NONE && value.isNotBlank()

    companion object {
        val NONE = QrIcon(QrIconKind.NONE, "")
        val PRESET_KEYS = listOf(
            "upi", "gpay", "phonepe", "paytm", "bhim", "cred", "navi", "amazonpay", "mobikwik",
            "wifi", "contact", "location", "link", "text",
            "whatsapp", "instagram", "facebook", "x", "youtube",
            "telegram", "linkedin", "snapchat", "discord", "github", "reddit"
        )
        val EMOJI_PRESETS = listOf("💳", "☕", "🏪", "🏠", "📱", "📍", "🔗", "⭐", "🎁", "🧾", "💬", "📸")

        fun defaultFor(type: QrType, social: SocialPlatform? = null): QrIcon = when (type) {
            QrType.SOCIAL -> QrIcon(QrIconKind.PRESET, (social ?: SocialPlatform.WHATSAPP).iconKey)
            else -> NONE
        }
    }
}

@Serializable
enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class TrashRetention(val label: String, val shortLabel: String, val days: Int) {
    DAYS_15("15 days", "15d", 15),
    DAYS_30("30 days", "30d", 30),
    MONTHS_6("6 months", "6m", 180),
    YEAR_1("1 year", "1y", 365);

    val durationMs: Long
        get() = days.toLong() * DAY_MS

    fun isExpired(deletedAt: Long, now: Long): Boolean =
        (now - deletedAt) >= durationMs

    fun daysLeft(deletedAt: Long, now: Long): Int {
        val remaining = (durationMs - (now - deletedAt)).coerceAtLeast(0L)
        return ((remaining + DAY_MS - 1L) / DAY_MS).toInt()
    }

    companion object {
        const val DAY_MS = 24L * 60L * 60L * 1000L
    }
}

@Serializable
data class TrashedQrItem(
    val item: QrItem,
    val deletedAt: Long,
    val originalIndex: Int = 0
)

@Serializable
data class QrItem(
    val id: String,
    val name: String,
    val type: QrType,
    val payload: String,
    val createdAt: Long,
    val meta: Map<String, String> = emptyMap(),
    val theme: QrTheme = QrTheme.CLASSIC,
    val icon: QrIcon = QrIcon.NONE,
    val imagePath: String? = null,
    val isFavorite: Boolean = false,
    val patternStyle: QrPatternStyle = QrPatternStyle.SQUARE,
    val eyeStyle: QrEyeStyle = QrEyeStyle.SQUARE,
    val customFgArgb: Int? = null,
    val customBgArgb: Int? = null,
    val customEyeArgb: Int? = null,
    val iconSize: QrIconSize = QrIconSize.MEDIUM,
    val ecLevel: QrEcLevel = QrEcLevel.AUTO,
    val frameStyle: QrFrameStyle = QrFrameStyle.NONE
) {
    val effectiveFgArgb: Int
        get() = customFgArgb ?: theme.fgArgb

    val effectiveBgArgb: Int
        get() = customBgArgb ?: theme.bgArgb

    val effectiveEyeArgb: Int
        get() = customEyeArgb ?: effectiveFgArgb

    val isImageQr: Boolean
        get() = type == QrType.IMAGE

    val socialPlatform: SocialPlatform?
        get() = if (type == QrType.SOCIAL) {
            SocialPlatform.fromKey(meta[MetaKeys.SOCIAL_PLATFORM])
        } else null

    /** Concise label shown on cards, detail header, and widgets (e.g. "Instagram", "UPI"). */
    val displayLabel: String
        get() = socialPlatform?.label ?: type.label

    /** True when this UPI QR carries a cryptographic `sign=` parameter (amount must not be edited). */
    val isSignedUpi: Boolean
        get() = type == QrType.UPI && PayloadBuilder.hasUpiSignature(payload)

    /** True when this is an unsigned UPI QR saved without a fixed amount (prompts on tap). */
    val isDynamicUpi: Boolean
        get() = type == QrType.UPI && !isSignedUpi &&
            meta[MetaKeys.UPI_FIXED] != "true" && meta[MetaKeys.UPI_AMOUNT].isNullOrBlank()
}

@Serializable
enum class UpdateFrequency(val label: String, val intervalMs: Long?) {
    DAILY("Daily", 24L * 60L * 60L * 1000L),
    WEEKLY("Weekly", 7L * 24L * 60L * 60L * 1000L),
    MONTHLY("Monthly", 30L * 24L * 60L * 60L * 1000L),
    MANUAL("Manual only", null);

    fun isDue(lastCheckAt: Long, now: Long): Boolean {
        val interval = intervalMs ?: return false
        return lastCheckAt <= 0L || (now - lastCheckAt) >= interval
    }
}

@Serializable
enum class WidgetAmountTimeout(val label: String, val durationMs: Long?) {
    OFF("Off", null),
    MIN_15("15 min", 15L * 60_000L),
    HOUR_1("1 hour", 60L * 60_000L),
    MIDNIGHT("Midnight", null);

    fun expiresAt(now: Long): Long? = when (this) {
        OFF -> null
        MIN_15, HOUR_1 -> now + durationMs!!
        MIDNIGHT -> {
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = now
                add(java.util.Calendar.DAY_OF_YEAR, 1)
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        }
    }
}

@Serializable
data class ScanHistoryEntry(
    val id: String,
    val raw: String,
    val type: QrType,
    val label: String,
    val scannedAt: Long
)

@Serializable
data class WalletState(
    val items: List<QrItem> = emptyList(),
    val trash: List<TrashedQrItem> = emptyList(),
    val trashRetention: TrashRetention = TrashRetention.DAYS_15,
    val appTheme: AppThemeMode = AppThemeMode.SYSTEM,
    val updateFrequency: UpdateFrequency = UpdateFrequency.DAILY,
    val lastUpdateCheckAt: Long = 0L,
    val lastNotifiedVersion: String = "",
    val quickAmounts: List<String> = DEFAULT_QUICK_AMOUNTS,
    val widgetAmountTimeout: WidgetAmountTimeout = WidgetAmountTimeout.OFF,
    val widgetResetSeconds: Int? = DEFAULT_RESET_SECONDS,
    val saveScanHistory: Boolean = true,
    val scanHistory: List<ScanHistoryEntry> = emptyList()
) {
    companion object {
        val DEFAULT_QUICK_AMOUNTS = listOf("50", "100", "500", "1000")
        const val MAX_QUICK_AMOUNTS = 4
        const val MAX_SCAN_HISTORY = 50
        val PRESET_RESET_SECONDS = listOf(60, 180, 300) // 1 min, 3 min, 5 min
        const val DEFAULT_RESET_SECONDS = 180 // 3 min
        const val MIN_RESET_SECONDS = 5
        const val MAX_RESET_SECONDS = 3600 // 60 min

        fun clampResetSeconds(seconds: Int?): Int? =
            seconds?.coerceIn(MIN_RESET_SECONDS, MAX_RESET_SECONDS)

        fun formatResetDuration(seconds: Int?): String = when {
            seconds == null -> "Off"
            seconds < 60 -> "${seconds}s"
            seconds % 60 == 0 -> "${seconds / 60}m"
            else -> "${seconds / 60}m ${seconds % 60}s"
        }

        /** Keeps up to [MAX_QUICK_AMOUNTS] valid, unique positive amounts; falls back to defaults if empty. */
        fun sanitizeQuickAmounts(raw: List<String>): List<String> {
            val cleaned = raw.asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && PayloadBuilder.validateAmount(it, required = true) == null }
                .distinct()
                .take(MAX_QUICK_AMOUNTS)
                .toList()
            return cleaned.ifEmpty { DEFAULT_QUICK_AMOUNTS }
        }
    }
}

object MetaKeys {
    const val UPI_ID = "pa"
    const val UPI_NAME = "pn"
    const val UPI_AMOUNT = "am"
    const val UPI_NOTE = "tn"
    const val UPI_FIXED = "fixed"

    const val CONTACT_NAME = "fn"
    const val CONTACT_ISO = "tel_iso"
    const val CONTACT_CC = "tel_cc"
    const val CONTACT_PHONE = "tel"
    const val CONTACT_EMAIL = "email"
    const val CONTACT_ORG = "org"

    const val LOC_MODE = "mode" // "link" | "coords"
    const val LOC_LINK = "url"
    const val LOC_LAT = "lat"
    const val LOC_LNG = "lng"

    const val SOCIAL_PLATFORM = "platform"
    const val SOCIAL_HANDLE = "handle"

    const val WA_ISO = "wa_iso"
    const val WA_CC = "wa_cc"
    const val WA_PHONE = "phone"
    const val WA_MESSAGE = "msg"

    const val LINK_URL = "url"
    const val TEXT_BODY = "text"

    const val WIFI_SSID = "ssid"
    const val WIFI_PASSWORD = "pwd"
    const val WIFI_SECURITY = "sec" // "WPA" | "SAE" | "WEP" | "nopass"
    const val WIFI_HIDDEN = "hidden" // "true" | "false"

    const val EMAIL_TO = "mail_to"
    const val EMAIL_SUBJECT = "mail_sub"
    const val EMAIL_BODY = "mail_body"

    const val PHONE_NUMBER = "phone_num"
}
