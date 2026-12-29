package io.github.d3x4.qrwallet.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.MainActivity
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
 * from a dynamic UPI home-screen widget. Renders frame-1 from Intent extras without
 * waiting on DataStore.
 */
class WidgetAmountActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                var amount by remember(appWidgetId, initialAmount) { mutableStateOf(initialAmount) }
                var error by remember { mutableStateOf<String?>(null) }
                var quickAmounts by remember { mutableStateOf(WalletState.DEFAULT_QUICK_AMOUNTS) }
                var showQuickEditor by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    runCatching { focusRequester.requestFocus() }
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
                        QrWidgetUpdater.updateWidgetAmount(applicationContext, appWidgetId, clean)
                        finish()
                    }
                }

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AmberAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "₹",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberOnAccent
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = qrName,
                                    style = MaterialTheme.typography.titleMedium,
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

                        OutlinedTextField(
                            value = amount,
                            onValueChange = { amount = it; error = null },
                            prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                            placeholder = {
                                Text(
                                    text = "0.00",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            },
                            isError = error != null,
                            supportingText = error?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { applyAmount(amount) }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Quick amounts",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { showQuickEditor = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Customize quick amounts",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Edit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Single-line pill presets avoid wrapping/clipping on 320 dp or 1.3x font scale
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickAmounts.forEach { preset ->
                                val selected = amount.trim() == preset
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) AmberAccent else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = if (selected) null else BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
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
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp)
                                    ) {
                                        Text(
                                            text = "₹$preset",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) AmberOnAccent else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { applyAmount(amount) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberAccent,
                                contentColor = AmberOnAccent
                            ),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("Update widget", fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (initialAmount.isNotBlank()) {
                                TextButton(onClick = { applyAmount(null) }) {
                                    Text("Clear amount")
                                }
                            } else {
                                TextButton(onClick = { finish() }) {
                                    Text("Cancel")
                                }
                            }
                            TextButton(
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
                                }
                            ) {
                                Text("Full screen")
                            }
                        }
                    }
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
