package io.github.d3x4.qrwallet.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.d3x4.qrwallet.MainActivity
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.WalletRepository
import io.github.d3x4.qrwallet.data.WalletState
import io.github.d3x4.qrwallet.ui.QuickAmountsDialog
import io.github.d3x4.qrwallet.ui.theme.AmberAccent
import io.github.d3x4.qrwallet.ui.theme.AmberOnAccent
import io.github.d3x4.qrwallet.ui.theme.QrWalletTheme
import kotlinx.coroutines.launch

/**
 * Lightweight translucent floating dialog Activity for zero-lag amount entry directly
 * from a dynamic UPI home-screen widget. Supports exact countdown timers (1m / 3m / 5m
 * or custom 5s–60m); when no timer is selected, the amount stays until manually cleared.
 */
class WidgetAmountActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ensure a spacious centered card width across all OEM launchers/themes
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        window.setGravity(Gravity.CENTER)
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val qrId = intent.getStringExtra(QrWidgetKeys.EXTRA_QR_ID).orEmpty()
        val qrName = intent.getStringExtra(QrWidgetKeys.EXTRA_QR_NAME).orEmpty().ifBlank { "UPI QR" }
        val upiId = intent.getStringExtra(QrWidgetKeys.EXTRA_UPI_ID).orEmpty()
        val initialAmount = intent.getStringExtra(QrWidgetKeys.EXTRA_AMOUNT).orEmpty()

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || qrId.isBlank()) {
            finish()
            return
        }

        setContent {
            QrWalletTheme {
                val scope = rememberCoroutineScope()
                val repo = remember { WalletRepository(applicationContext) }
                val focusRequester = remember { FocusRequester() }
                // Always start empty so user can type a fresh amount immediately; if an amount was set, auto-clear it
                var amount by remember(appWidgetId) { mutableStateOf("") }
                var error by remember { mutableStateOf<String?>(null) }
                var quickAmounts by remember { mutableStateOf(WalletState.DEFAULT_QUICK_AMOUNTS) }
                var showQuickEditor by remember { mutableStateOf(false) }
                // Default countdown timer is 3M (180s); user can switch to Off / 1m / 5m / Custom
                var selectedTimeoutSeconds by remember { mutableStateOf<Int?>(180) }
                var showCustomTimeout by remember { mutableStateOf(false) }

                LaunchedEffect(appWidgetId, initialAmount) {
                    runCatching { focusRequester.requestFocus() }
                    if (initialAmount.isNotBlank()) {
                        QrWidgetUpdater.clearWidgetAmount(applicationContext, appWidgetId)
                    }
                    quickAmounts = WalletState.sanitizeQuickAmounts(repo.getState().quickAmounts)
                }

                fun applyAmount(raw: String?) {
                    val clean = raw?.trim().orEmpty()
                    if (clean.isNotEmpty()) {
                        val err = PayloadBuilder.validateAmount(clean, required = true)
                        if (err != null) {
                            error = err
                            return
                        }
                    }
                    scope.launch {
                        // Countdown starts only when the user explicitly selects a timeout
                        val expiresAt = if (clean.isNotEmpty() && selectedTimeoutSeconds != null) {
                            System.currentTimeMillis() + selectedTimeoutSeconds!! * 1000L
                        } else null
                        QrWidgetUpdater.updateWidgetAmount(
                            applicationContext,
                            appWidgetId,
                            clean,
                            expiresAt = expiresAt
                        )
                        finish()
                    }
                }

                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Subtle top pill accent
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        )

                        // Left: official monochrome UPI pill | Right: payee name + UPI ID below
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AmberAccent
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_upi_logo),
                                        contentDescription = "UPI",
                                        tint = AmberOnAccent,
                                        modifier = Modifier.width(50.dp).height(14.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = qrName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (upiId.isNotBlank()) {
                                    Text(
                                        text = upiId,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Hero centered amount input box
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = 1.5.dp,
                                    color = if (error != null) MaterialTheme.colorScheme.error else AmberAccent.copy(alpha = 0.85f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { runCatching { focusRequester.requestFocus() } }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "₹",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (amount.isEmpty()) {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            } else {
                                                AmberAccent
                                            }
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Box(contentAlignment = Alignment.Center) {
                                            if (amount.isEmpty()) {
                                                Text(
                                                    text = "0.00",
                                                    style = MaterialTheme.typography.headlineLarge.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        letterSpacing = 0.5.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                                )
                                            }
                                            BasicTextField(
                                                value = amount,
                                                onValueChange = { raw ->
                                                    val filtered = raw.filter { it.isDigit() || it == '.' }
                                                    if (filtered.count { it == '.' } <= 1) {
                                                        amount = filtered
                                                        error = null
                                                    }
                                                },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.headlineLarge.copy(
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center,
                                                    letterSpacing = 0.5.sp
                                                ),
                                                cursorBrush = SolidColor(AmberAccent),
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Decimal,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(onDone = { applyAmount(amount) }),
                                                modifier = Modifier
                                                    .widthIn(min = 24.dp, max = 220.dp)
                                                    .focusRequester(focusRequester)
                                            )
                                        }
                                    }
                                }
                            }
                            error?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Quick amounts section (evenly centered row + subtle Edit pill)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Quick amounts",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { showQuickEditor = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Customize quick amounts",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Edit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                quickAmounts.forEach { preset ->
                                    val selected = amount.trim() == preset
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) AmberAccent else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = if (selected) null else BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .clickable {
                                                amount = preset
                                                error = null
                                                applyAmount(preset)
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp)
                                        ) {
                                            Text(
                                                text = "₹$preset",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (selected) AmberOnAccent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        // Single-row segmented control for Auto-reset timer (no orphan wrap!)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_schedule),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Auto-reset: ${WalletState.formatResetDuration(selectedTimeoutSeconds)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val isCustom = selectedTimeoutSeconds != null &&
                                    selectedTimeoutSeconds !in WalletState.PRESET_RESET_SECONDS
                                val options: List<Triple<String, Boolean, () -> Unit>> = buildList {
                                    add(Triple("Off", selectedTimeoutSeconds == null) {
                                        selectedTimeoutSeconds = null
                                    })
                                    WalletState.PRESET_RESET_SECONDS.forEach { sec ->
                                        add(Triple("${sec / 60}m", selectedTimeoutSeconds == sec) {
                                            selectedTimeoutSeconds = sec
                                        })
                                    }
                                    add(
                                        Triple(
                                            if (isCustom) WalletState.formatResetDuration(selectedTimeoutSeconds)
                                            else "Custom",
                                            isCustom
                                        ) { showCustomTimeout = true }
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    options.forEach { (label, selected, onClick) ->
                                        val isCustomSlot = label == "Custom" || isCustom && selected
                                        Surface(
                                            shape = CircleShape,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            modifier = Modifier
                                                .weight(if (isCustomSlot) 1.25f else 1f)
                                                .clip(CircleShape)
                                                .clickable(onClick = onClick)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        // Primary CTA
                        Button(
                            onClick = { applyAmount(amount) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberAccent,
                                contentColor = AmberOnAccent
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(
                                text = "Update widget",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Symmetrical 50/50 bottom actions (always visible & legible above keyboard)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (initialAmount.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { applyAmount(null) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).height(42.dp)
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_reset),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Clear",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { finish() },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).height(42.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Cancel",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = {
                                    val clean = amount.trim().takeIf {
                                        it.isNotEmpty() && PayloadBuilder.validateAmount(it, true) == null
                                    }
                                    val open = Intent(this@WidgetAmountActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                                        data = Uri.parse("qrwallet://qr/$qrId")
                                        putExtra(QrWidgetKeys.EXTRA_QR_ID, qrId)
                                        if (clean != null) putExtra(QrWidgetKeys.EXTRA_AMOUNT, clean)
                                    }
                                    startActivity(open)
                                    finish()
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_fullscreen),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Full screen",
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (showCustomTimeout) {
                    var valueText by remember { mutableStateOf((selectedTimeoutSeconds ?: 30).toString()) }
                    var useMinutes by remember {
                        mutableStateOf((selectedTimeoutSeconds ?: 0) >= 60 && (selectedTimeoutSeconds ?: 0) % 60 == 0)
                    }
                    var inputErr by remember { mutableStateOf<String?>(null) }

                    AlertDialog(
                        onDismissRequest = { showCustomTimeout = false },
                        title = { Text("Custom auto-reset") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Choose between 5 seconds and 60 minutes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !useMinutes,
                                        onClick = {
                                            useMinutes = false
                                            inputErr = null
                                        },
                                        label = { Text("Seconds") }
                                    )
                                    FilterChip(
                                        selected = useMinutes,
                                        onClick = {
                                            useMinutes = true
                                            inputErr = null
                                        },
                                        label = { Text("Minutes") }
                                    )
                                }
                                OutlinedTextField(
                                    value = valueText,
                                    onValueChange = {
                                        valueText = it.filter(Char::isDigit)
                                        inputErr = null
                                    },
                                    label = { Text(if (useMinutes) "Minutes (1–60)" else "Seconds (5–3600)") },
                                    isError = inputErr != null,
                                    supportingText = inputErr?.let { m -> { Text(m) } },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    val n = valueText.toIntOrNull()
                                    val totalSec = if (n == null) null else if (useMinutes) n * 60 else n
                                    if (totalSec == null || totalSec !in WalletState.MIN_RESET_SECONDS..WalletState.MAX_RESET_SECONDS) {
                                        inputErr = if (useMinutes) "Enter 1 to 60 minutes" else "Enter 5 to 3600 seconds"
                                    } else {
                                        selectedTimeoutSeconds = totalSec
                                        showCustomTimeout = false
                                    }
                                }
                            ) { Text("Set timer") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showCustomTimeout = false }) { Text("Cancel") }
                        }
                    )
                }

                if (showQuickEditor) {
                    QuickAmountsDialog(
                        current = quickAmounts,
                        onSave = { updated ->
                            val clean = WalletState.sanitizeQuickAmounts(updated)
                            quickAmounts = clean
                            showQuickEditor = false
                            scope.launch {
                                repo.updateState { it.copy(quickAmounts = clean) }
                            }
                        },
                        onDismiss = { showQuickEditor = false }
                    )
                }
            }
        }
    }
}
