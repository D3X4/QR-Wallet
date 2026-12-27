package io.github.d3x4.qrwallet.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.TrashRetention
import io.github.d3x4.qrwallet.data.TrashedQrItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun RecycleBinScreen(
    trash: List<TrashedQrItem>,
    retention: TrashRetention,
    snackbarHost: @Composable () -> Unit,
    onRetentionChange: (TrashRetention) -> Unit,
    onRestoreSelected: (List<String>) -> Unit,
    onDeletePermanently: (List<String>) -> Unit,
    onEmptyBin: () -> Unit,
    onBack: () -> Unit
) {
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDeleteIds by remember { mutableStateOf<List<String>?>(null) }
    var pendingRetention by remember { mutableStateOf<Pair<TrashRetention, Int>?>(null) }

    val selectionMode = selectedIds.isNotEmpty()
    val now = remember(trash) { System.currentTimeMillis() }

    // Keep selection in sync if items expire or are deleted
    LaunchedEffect(trash) {
        val validIds = trash.mapTo(HashSet()) { it.item.id }
        val trimmed = selectedIds.intersect(validIds)
        if (trimmed.size != selectedIds.size) selectedIds = trimmed
    }

    fun toggleSelection(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun requestRetention(newRetention: TrashRetention) {
        if (newRetention == retention) return
        val wouldExpire = trash.count { newRetention.isExpired(it.deletedAt, System.currentTimeMillis()) }
        if (wouldExpire > 0) {
            pendingRetention = newRetention to wouldExpire
        } else {
            onRetentionChange(newRetention)
        }
    }

    Scaffold(
        snackbarHost = snackbarHost,
        topBar = {
            TopAppBar(
                title = {
                    if (selectionMode) {
                        Text("${selectedIds.size} selected")
                    } else {
                        Text("Recycle Bin")
                    }
                },
                navigationIcon = {
                    if (selectionMode) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Default.Close, "Clear selection")
                        }
                    } else {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                        }
                    }
                },
                actions = {
                    if (selectionMode) {
                        val allSelected = selectedIds.size == trash.size && trash.isNotEmpty()
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) emptySet() else trash.mapTo(HashSet()) { it.item.id }
                            }
                        ) {
                            Text(if (allSelected) "None" else "Select all")
                        }
                    } else if (trash.isNotEmpty()) {
                        TextButton(onClick = { confirmEmpty = true }) {
                            Text("Empty bin", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (selectionMode) {
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { confirmDeleteIds = selectedIds.toList() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                        Button(
                            onClick = {
                                val ids = selectedIds.toList()
                                selectedIds = emptySet()
                                onRestoreSelected(ids)
                            },
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_restore),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Restore (${selectedIds.size})")
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "retention_card") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Keep deleted QR codes for",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TrashRetention.entries.forEach { option ->
                                FilterChip(
                                    selected = retention == option,
                                    onClick = { requestRetention(option) },
                                    label = { Text(option.label) }
                                )
                            }
                        }
                        Text(
                            text = if (retention == TrashRetention.FOREVER) {
                                "Deleted QR codes stay here until you delete them or empty the bin."
                            } else {
                                "Items older than ${retention.label} are deleted automatically."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (trash.isEmpty()) {
                item(key = "empty_bin") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Recycle bin is empty",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (retention == TrashRetention.FOREVER) {
                                "Deleted QR codes will wait here until you remove them."
                            } else {
                                "Deleted QR codes will stay here for ${retention.label}."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                item(key = "hint_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (trash.size == 1) "1 deleted QR" else "${trash.size} deleted QRs",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!selectionMode) {
                            TextButton(onClick = { selectedIds = trash.mapTo(HashSet()) { it.item.id } }) {
                                Text("Select all")
                            }
                        }
                    }
                }

                items(trash, key = { it.item.id }) { entry ->
                    val isSelected = entry.item.id in selectedIds
                    TrashedQrRow(
                        entry = entry,
                        retention = retention,
                        now = now,
                        selected = isSelected,
                        selectionMode = selectionMode,
                        onToggleSelect = { toggleSelection(entry.item.id) },
                        onRestore = { onRestoreSelected(listOf(entry.item.id)) },
                        onDeleteForever = { confirmDeleteIds = listOf(entry.item.id) }
                    )
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty recycle bin?") },
            text = {
                Text(
                    if (trash.size == 1) {
                        "1 deleted QR code will be permanently deleted. This cannot be undone."
                    } else {
                        "All ${trash.size} deleted QR codes will be permanently deleted. This cannot be undone."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEmpty = false
                        selectedIds = emptySet()
                        onEmptyBin()
                    }
                ) {
                    Text("Empty bin", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") }
            }
        )
    }

    confirmDeleteIds?.let { ids ->
        AlertDialog(
            onDismissRequest = { confirmDeleteIds = null },
            title = {
                Text(if (ids.size == 1) "Delete permanently?" else "Delete ${ids.size} QR codes?")
            },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteIds = null
                        selectedIds = selectedIds - ids.toSet()
                        onDeletePermanently(ids)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteIds = null }) { Text("Cancel") }
            }
        )
    }

    pendingRetention?.let { (newRetention, count) ->
        AlertDialog(
            onDismissRequest = { pendingRetention = null },
            title = { Text("Switch to ${newRetention.label}?") },
            text = {
                Text(
                    "$count older QR ${if (count == 1) "code" else "codes"} in the recycle bin " +
                        "exceed ${newRetention.label} and will be permanently deleted now."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRetention = null
                        onRetentionChange(newRetention)
                    }
                ) {
                    Text("Switch & delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRetention = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashedQrRow(
    entry: TrashedQrItem,
    retention: TrashRetention,
    now: Long,
    selected: Boolean,
    selectionMode: Boolean,
    onToggleSelect: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val item = entry.item
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onToggleSelect,
                onLongClick = onToggleSelect
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggleSelect() }
            )
            Spacer(Modifier.width(4.dp))
            QrPreviewBox(
                payload = item.payload,
                contentDescription = item.name,
                theme = item.theme,
                icon = if (item.isImageQr) QrIcon.NONE else item.icon,
                imagePath = item.imagePath,
                modifier = Modifier.size(56.dp),
                targetPx = 180,
                quietZoneModules = 2
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QrTypeIcon(
                        type = item.type,
                        socialPlatform = item.socialPlatform,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = item.displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatTrashAge(entry.deletedAt, retention, now),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
                IconButton(onClick = onRestore) {
                    Icon(
                        painterResource(R.drawable.ic_restore),
                        contentDescription = "Restore",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDeleteForever) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete permanently",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private fun formatTrashAge(deletedAt: Long, retention: TrashRetention, now: Long): String {
    val ageDays = ((now - deletedAt).coerceAtLeast(0L) / TrashRetention.DAY_MS).toInt()
    val deletedPart = when (ageDays) {
        0 -> "Deleted today"
        1 -> "Deleted 1d ago"
        else -> "Deleted ${ageDays}d ago"
    }
    val daysLeft = retention.daysLeft(deletedAt, now) ?: return "$deletedPart · Kept forever"
    return when (daysLeft) {
        0 -> "$deletedPart · Expiring soon"
        1 -> "$deletedPart · 1d left"
        else -> "$deletedPart · ${daysLeft}d left"
    }
}
