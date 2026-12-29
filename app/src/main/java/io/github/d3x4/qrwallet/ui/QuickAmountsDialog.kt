package io.github.d3x4.qrwallet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.WalletState

/**
 * Shared dialog to customize the 1–4 quick-amount presets used by Dynamic UPI
 * bottom sheets and the home-screen widget amount popup.
 */
@Composable
fun QuickAmountsDialog(
    current: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sanitized = remember(current) { WalletState.sanitizeQuickAmounts(current) }
    val slots = remember(sanitized) {
        mutableStateListOf<String>().apply {
            repeat(WalletState.MAX_QUICK_AMOUNTS) { idx ->
                add(sanitized.getOrNull(idx).orEmpty())
            }
        }
    }

    val errors = slots.map { raw ->
        val clean = raw.trim()
        if (clean.isEmpty()) null else PayloadBuilder.validateAmount(clean, required = false)
    }
    val nonEmpty = slots.map { it.trim() }.filter { it.isNotEmpty() }
    val hasDuplicate = nonEmpty.size != nonEmpty.distinct().size
    val canSave = errors.all { it == null } && nonEmpty.isNotEmpty() && !hasDuplicate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Quick amounts",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set up to 4 amounts shown in the UPI amount popup. Leave a field empty to hide it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                for (row in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (col in 0 until 2) {
                            val idx = row * 2 + col
                            OutlinedTextField(
                                value = slots[idx],
                                onValueChange = { slots[idx] = it },
                                prefix = { Text("₹") },
                                placeholder = {
                                    Text(
                                        text = WalletState.DEFAULT_QUICK_AMOUNTS.getOrNull(idx).orEmpty(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    )
                                },
                                isError = errors[idx] != null,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                val summaryError = when {
                    errors.any { it != null } -> errors.first { it != null }
                    nonEmpty.isEmpty() -> "Enter at least one amount"
                    hasDuplicate -> "Amounts must be unique"
                    else -> null
                }
                if (summaryError != null) {
                    Text(
                        text = summaryError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            repeat(WalletState.MAX_QUICK_AMOUNTS) { idx ->
                                slots[idx] = WalletState.DEFAULT_QUICK_AMOUNTS.getOrNull(idx).orEmpty()
                            }
                        }
                    ) {
                        Text("Reset defaults")
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(WalletState.sanitizeQuickAmounts(nonEmpty)) },
                enabled = canSave
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
