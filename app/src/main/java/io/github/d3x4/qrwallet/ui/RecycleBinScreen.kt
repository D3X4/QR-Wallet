package io.github.d3x4.qrwallet.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.TrashRetention
import io.github.d3x4.qrwallet.data.TrashedQrItem

@OptIn(ExperimentalMaterial3Api::class)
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
    var showRetentionSheet by remember { mutableStateOf(false) }
    var pendingRetention by remember { mutableStateOf<Pair<TrashRetention, Int>?>(null) }

    val selectionMode = selectedIds.isNotEmpty()
    val now = remember(trash, retention) { System.currentTimeMillis() }

    LaunchedEffect(trash) {
        val validIds = trash.mapTo(HashSet()) { it.item.id }
        val trimmed = selectedIds.intersect(validIds)
        if (trimmed.size != selectedIds.size) selectedIds = trimmed
    }

    fun toggleSelection(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun requestRetention(newRetention: TrashRetention) {
        showRetentionSheet = false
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
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "retention_bar") {
                RetentionSelectorBar(
                    retention = retention,
                    onClick = { showRetentionSheet = true }
                )
            }

            if (trash.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_bin") {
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
                            text = "Deleted QR codes stay here for ${retention.label}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                item(span = { GridItemSpan(maxLineSpan) }, key = "hint_row") {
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
                    TrashedQrCard(
                        entry = entry,
                        retention = retention,
                        now = now,
                        selected = entry.item.id in selectedIds,
                        selectionMode = selectionMode,
                        onToggleSelect = { toggleSelection(entry.item.id) },
                        onRestore = { onRestoreSelected(listOf(entry.item.id)) },
                        onDeleteForever = { confirmDeleteIds = listOf(entry.item.id) }
                    )
                }
            }
        }
    }

    if (showRetentionSheet) {
        RetentionPickerSheet(
            selected = retention,
            onSelect = ::requestRetention,
            onDismiss = { showRetentionSheet = false }
        )
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty recycle bin?") },
            text = {
                Text(
                    if (trash.size == 1) {
                        "Are you sure you want to delete this item?"
                    } else {
                        "Are you sure you want to delete all ${trash.size} items in the recycle bin?"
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
                    Text("Yes", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text("No") }
            }
        )
    }

    confirmDeleteIds?.let { ids ->
        AlertDialog(
            onDismissRequest = { confirmDeleteIds = null },
            title = {
                Text(if (ids.size == 1) "Delete QR?" else "Delete ${ids.size} QR codes?")
            },
            text = {
                Text(
                    if (ids.size == 1) "Are you sure you want to delete this item?"
                    else "Are you sure you want to permanently delete these ${ids.size} items?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteIds = null
                        selectedIds = selectedIds - ids.toSet()
                        onDeletePermanently(ids)
                    }
                ) {
                    Text("Yes", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteIds = null }) { Text("No") }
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

@Composable
private fun RetentionSelectorBar(
    retention: TrashRetention,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(R.drawable.ic_schedule),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Auto-delete after",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = retention.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = "Change time period",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RetentionPickerSheet(
    selected: TrashRetention,
    onSelect: (TrashRetention) -> Unit,
    onDismiss: () -> Unit
) {
    val entries = TrashRetention.entries
    val selectedIdx = entries.indexOf(selected).coerceAtLeast(0)
    val trackFraction by animateFloatAsState(
        targetValue = (selectedIdx + 1).toFloat() / entries.size.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f),
        label = "retentionTrack"
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Auto-delete after",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Choose how long deleted QRs stay before permanent removal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Minimal connected timeline track with tappable stops
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(trackFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    entries.forEach { option ->
                        val isSelected = option == selected
                        Text(
                            text = option.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSelect(option) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                entries.forEachIndexed { index, option ->
                    val isSelected = option == selected
                    // Visual horizon bar scales evenly across the 4 retention choices
                    val barFraction = (index + 1).toFloat() / entries.size.toFloat()
                    Surface(
                        onClick = { onSelect(option) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (option == TrashRetention.DAYS_15) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                ) {
                                    Text(
                                        text = "Default",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(barFraction)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                )
                            }
                            Box(
                                modifier = Modifier.size(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashedQrCard(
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
    val daysLeft = retention.daysLeft(entry.deletedAt, now)
    val isUrgent = daysLeft <= 3

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onToggleSelect,
                onLongClick = onToggleSelect
            )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                QrPreviewBox(
                    payload = item.payload,
                    contentDescription = item.name,
                    theme = item.theme,
                    icon = if (item.isImageQr) QrIcon.NONE else item.icon,
                    imagePath = item.imagePath,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    targetPx = 280,
                    quietZoneModules = 2
                )
                if (selectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Samsung Gallery-style remaining days badge directly below the QR
            Surface(
                shape = CircleShape,
                color = if (isUrgent) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = formatDaysLeft(daysLeft),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isUrgent) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QrTypeIcon(
                    type = item.type,
                    socialPlatform = item.socialPlatform,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = item.displayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!selectionMode) {
                    IconButton(
                        onClick = onRestore,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_restore),
                            contentDescription = "Restore",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteForever,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete permanently",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatDaysLeft(daysLeft: Int): String = when (daysLeft) {
    1 -> "1 day"
    else -> "$daysLeft days"
}
