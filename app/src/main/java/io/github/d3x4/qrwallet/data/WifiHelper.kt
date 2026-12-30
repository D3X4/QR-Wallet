package io.github.d3x4.qrwallet.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.provider.Settings

/**
 * Helper to save a Wi-Fi QR network directly into Android's saved Wi-Fi networks
 * via Settings.ACTION_WIFI_ADD_NETWORKS (API 30+), with graceful fallback on older APIs or WEP.
 */
object WifiHelper {

    /** Returns a short user-facing status message describing what happened. */
    fun saveToAndroidWifi(
        context: Context,
        ssid: String,
        password: String,
        security: String,
        hidden: Boolean
    ): String {
        val cleanSsid = ssid.trim()
        if (cleanSsid.isEmpty()) return "Missing Wi-Fi network name (SSID)"

        val sec = security.uppercase()
        val isOpen = sec == "NOPASS" || sec == "OPEN"
        val isWep = sec == "WEP"
        val isWpa3 = sec == "SAE" || sec == "WPA3"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !isWep) {
            val built = runCatching {
                val builder = WifiNetworkSuggestion.Builder()
                    .setSsid(cleanSsid)
                    .setIsHiddenSsid(hidden)
                when {
                    isOpen -> Unit
                    isWpa3 -> builder.setWpa3Passphrase(password)
                    else -> builder.setWpa2Passphrase(password)
                }
                builder.build()
            }.getOrNull()

            if (built != null) {
                val intent = Intent(Settings.ACTION_WIFI_ADD_NETWORKS).apply {
                    putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(built))
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val launched = runCatching { context.startActivity(intent) }.isSuccess
                if (launched) {
                    return "Confirm \"$cleanSsid\" in Android Wi-Fi"
                }
            }
        }

        // Graceful fallback: copy password (if any) and open system Wi-Fi settings
        if (!isOpen && password.isNotEmpty()) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("Wi-Fi password", password))
        }
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        return when {
            isWep -> "WEP copied — connect manually in Wi-Fi settings"
            !isOpen && password.isNotEmpty() -> "Password copied — select \"$cleanSsid\" in Wi-Fi settings"
            else -> "Open Wi-Fi settings to connect to \"$cleanSsid\""
        }
    }
}
