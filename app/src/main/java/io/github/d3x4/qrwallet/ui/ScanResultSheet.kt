package io.github.d3x4.qrwallet.ui

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.MetaKeys
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.ScannedQr
import io.github.d3x4.qrwallet.data.WifiHelper

private data class PendingExternalAction(
    val title: String,
    val description: String,
    val confirmLabel: String,
    val execute: () -> Unit
)

/**
 * Safe, readable preview sheet for any scanned QR code.
 * Never automatically opens links or executes actions — every external intent
 * requires explicit user confirmation after viewing the full target.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScanResultSheet(
    scanned: ScannedQr,
    onAddToWallet: (ScannedQr) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var copied by remember(scanned.payload) { mutableStateOf(false) }
    var revealWifiPass by remember(scanned.payload) { mutableStateOf(false) }
    var pendingConfirm by remember { mutableStateOf<PendingExternalAction?>(null) }

    val typeTitle = scanned.socialPlatform?.let { "Social · ${it.label}" } ?: scanned.type.label

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QrTypeIcon(
                            type = scanned.type,
                            socialPlatform = scanned.socialPlatform,
                            modifier = Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = scanned.suggestedName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$typeTitle · Preview before acting",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Decoded structured details card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (scanned.type) {
                        QrType.UPI -> {
                            DetailRow("UPI ID", scanned.meta[MetaKeys.UPI_ID].orEmpty())
                            scanned.meta[MetaKeys.UPI_NAME]?.takeIf { it.isNotBlank() }?.let {
                                DetailRow("Payee", it)
                            }
                            scanned.meta[MetaKeys.UPI_AMOUNT]?.takeIf { it.isNotBlank() }?.let {
                                DetailRow("Amount", "₹ $it")
                            }
                            scanned.meta[MetaKeys.UPI_NOTE]?.takeIf { it.isNotBlank() }?.let {
                                DetailRow("Note", it)
                            }
                        }
                        QrType.WIFI -> {
                            val sec = scanned.meta[MetaKeys.WIFI_SECURITY].orEmpty().ifBlank { "WPA" }
                            val pwd = scanned.meta[MetaKeys.WIFI_PASSWORD].orEmpty()
                            DetailRow("Network (SSID)", scanned.meta[MetaKeys.WIFI_SSID].orEmpty())
                            DetailRow(
                                "Security",
                                when (sec.uppercase()) {
                                    "NOPASS" -> "Open (no password)"
                                    "SAE" -> "WPA3 (SAE)"
                                    "WEP" -> "WEP"
                                    else -> "WPA/WPA2/WPA3"
                                }
                            )
                            if (pwd.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { revealWifiPass = !revealWifiPass },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Password",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (revealWifiPass) pwd else "•".repeat(pwd.length.coerceAtMost(14)),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Text(
                                        text = if (revealWifiPass) "Hide" else "Show",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (scanned.meta[MetaKeys.WIFI_HIDDEN] == "true") {
                                DetailRow("Visibility", "Hidden network")
                            }
                        }
                        QrType.CONTACT -> {
                            scanned.meta[MetaKeys.CONTACT_NAME]?.takeIf { it.isNotBlank() }?.let { DetailRow("Name", it) }
                            scanned.meta[MetaKeys.CONTACT_PHONE]?.takeIf { it.isNotBlank() }?.let { DetailRow("Phone", it) }
                            scanned.meta[MetaKeys.CONTACT_EMAIL]?.takeIf { it.isNotBlank() }?.let { DetailRow("Email", it) }
                            scanned.meta[MetaKeys.CONTACT_ORG]?.takeIf { it.isNotBlank() }?.let { DetailRow("Organization", it) }
                        }
                        QrType.EMAIL -> {
                            DetailRow("To", scanned.meta[MetaKeys.EMAIL_TO].orEmpty())
                            scanned.meta[MetaKeys.EMAIL_SUBJECT]?.takeIf { it.isNotBlank() }?.let { DetailRow("Subject", it) }
                            scanned.meta[MetaKeys.EMAIL_BODY]?.takeIf { it.isNotBlank() }?.let { DetailRow("Body", it) }
                        }
                        QrType.PHONE -> {
                            DetailRow("Phone number", scanned.meta[MetaKeys.PHONE_NUMBER].orEmpty())
                        }
                        else -> {
                            Text(
                                text = scanned.payload,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Primary action: Add to QR Wallet
            Button(
                onClick = { onAddToWallet(scanned) },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add to QR Wallet", fontWeight = FontWeight.Bold)
            }

            // Context-sensitive safe actions
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (scanned.type) {
                    QrType.WIFI -> {
                        FilledTonalButton(
                            onClick = {
                                val msg = WifiHelper.saveToAndroidWifi(
                                    context = context,
                                    ssid = scanned.meta[MetaKeys.WIFI_SSID].orEmpty(),
                                    password = scanned.meta[MetaKeys.WIFI_PASSWORD].orEmpty(),
                                    security = scanned.meta[MetaKeys.WIFI_SECURITY].orEmpty(),
                                    hidden = scanned.meta[MetaKeys.WIFI_HIDDEN] == "true"
                                )
                                onMessage(msg)
                            }
                        ) {
                            Icon(painterResource(R.drawable.ic_wifi), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save to Android Wi-Fi")
                        }
                    }
                    QrType.LINK, QrType.SOCIAL -> {
                        val url = PayloadBuilder.normalizeUrl(scanned.payload)
                        FilledTonalButton(
                            onClick = {
                                pendingConfirm = PendingExternalAction(
                                    title = "Open link in browser?",
                                    description = url,
                                    confirmLabel = "Open",
                                    execute = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.onFailure { onMessage("No app available to open link") }
                                    }
                                )
                            }
                        ) {
                            Icon(painterResource(R.drawable.ic_open_in_new), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open URL")
                        }
                    }
                    QrType.LOCATION -> {
                        val url = if (scanned.payload.startsWith("geo:", true)) scanned.payload
                        else PayloadBuilder.normalizeUrl(scanned.payload)
                        FilledTonalButton(
                            onClick = {
                                pendingConfirm = PendingExternalAction(
                                    title = "Open in Maps?",
                                    description = url,
                                    confirmLabel = "Open",
                                    execute = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.onFailure { onMessage("No Maps app found") }
                                    }
                                )
                            }
                        ) {
                            Icon(painterResource(R.drawable.ic_location), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Maps")
                        }
                    }
                    QrType.UPI -> {
                        FilledTonalButton(
                            onClick = {
                                pendingConfirm = PendingExternalAction(
                                    title = "Open in UPI app?",
                                    description = scanned.payload,
                                    confirmLabel = "Open",
                                    execute = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(scanned.payload))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.onFailure { onMessage("No UPI app installed") }
                                    }
                                )
                            }
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_upi_logo),
                                contentDescription = null,
                                modifier = Modifier.width(36.dp).height(10.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Pay via UPI")
                        }
                    }
                    QrType.EMAIL -> {
                        FilledTonalButton(
                            onClick = {
                                pendingConfirm = PendingExternalAction(
                                    title = "Compose email?",
                                    description = scanned.meta[MetaKeys.EMAIL_TO].orEmpty(),
                                    confirmLabel = "Open",
                                    execute = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_SENDTO, Uri.parse(scanned.payload))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.onFailure { onMessage("No email app found") }
                                    }
                                )
                            }
                        ) {
                            Icon(painterResource(R.drawable.ic_email), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send email")
                        }
                    }
                    QrType.PHONE -> {
                        FilledTonalButton(
                            onClick = {
                                val num = scanned.meta[MetaKeys.PHONE_NUMBER].orEmpty()
                                pendingConfirm = PendingExternalAction(
                                    title = "Open dialer?",
                                    description = num,
                                    confirmLabel = "Dial",
                                    execute = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.onFailure { onMessage("No phone dialer found") }
                                    }
                                )
                            }
                        ) {
                            Icon(painterResource(R.drawable.ic_phone), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Dial")
                        }
                    }
                    QrType.CONTACT -> {
                        FilledTonalButton(
                            onClick = {
                                val cName = scanned.meta[MetaKeys.CONTACT_NAME].orEmpty()
                                pendingConfirm = PendingExternalAction(
                                    title = "Add to Contacts?",
                                    description = cName.ifBlank { scanned.suggestedName },
                                    confirmLabel = "Open",
                                    execute = {
                                        val intent = Intent(Intent.ACTION_INSERT).apply {
                                            type = ContactsContract.Contacts.CONTENT_TYPE
                                            putExtra(ContactsContract.Intents.Insert.NAME, cName)
                                            putExtra(ContactsContract.Intents.Insert.PHONE, scanned.meta[MetaKeys.CONTACT_PHONE])
                                            putExtra(ContactsContract.Intents.Insert.EMAIL, scanned.meta[MetaKeys.CONTACT_EMAIL])
                                            putExtra(ContactsContract.Intents.Insert.COMPANY, scanned.meta[MetaKeys.CONTACT_ORG])
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        runCatching { context.startActivity(intent) }
                                            .onFailure { onMessage("Could not open Contacts") }
                                    }
                                )
                            }
                        ) {
                            Icon(painterResource(R.drawable.ic_contact), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add contact")
                        }
                    }
                    else -> Unit
                }

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(scanned.payload))
                        copied = true
                        onMessage("Copied to clipboard")
                    }
                ) {
                    if (copied) {
                        Icon(Icons.Default.Check, null, Modifier.size(16.dp))
                    } else {
                        Icon(painterResource(R.drawable.ic_copy), null, Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (copied) "Copied" else "Copy")
                }

                OutlinedButton(
                    onClick = {
                        val shareText = if (scanned.type == QrType.WIFI) {
                            "Wi-Fi: ${scanned.meta[MetaKeys.WIFI_SSID]}\n" +
                                "Security: ${scanned.meta[MetaKeys.WIFI_SECURITY]}\n" +
                                scanned.meta[MetaKeys.WIFI_PASSWORD].orEmpty().takeIf { it.isNotBlank() }?.let { "Password: $it" }.orEmpty()
                        } else scanned.payload
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText.trim())
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(intent, "Share QR details")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                ) {
                    Icon(Icons.Default.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }

    pendingConfirm?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            title = { Text(action.title) },
            text = { Text(action.description) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingConfirm = null
                        action.execute()
                    }
                ) { Text(action.confirmLabel) }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
