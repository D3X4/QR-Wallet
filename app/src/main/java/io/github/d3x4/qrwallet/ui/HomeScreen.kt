package io.github.d3x4.qrwallet.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.ui.theme.AmberAccent
import io.github.d3x4.qrwallet.ui.theme.AmberOnAccent
import io.github.d3x4.qrwallet.ui.theme.BrandTealDeep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: UiState,
    snackbarHost: @Composable () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectType: (QrType?) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onNewQr: () -> Unit,
    onScanCamera: () -> Unit,
    onScanImage: () -> Unit,
    onCardClick: (QrItem) -> Unit,
    onToggleFavorite: (QrItem) -> Unit,
    onEdit: (QrItem) -> Unit,
    onRename: (QrItem) -> Unit,
    onDuplicate: (QrItem) -> Unit,
    onShare: (QrItem) -> Unit,
    onSavePng: (QrItem) -> Unit,
    onPinWidget: (QrItem) -> Unit,
    onDelete: (QrItem) -> Unit,
    onOpenUpdate: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenInfo: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val gridState = rememberLazyGridState()
    val fabExpanded by remember {
        derivedStateOf { gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 24 }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = snackbarHost,
        topBar = {
            LargeTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BrandTealDeep)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(R.drawable.logo_mark),
                                contentDescription = null,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("QR Wallet", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(onClick = onOpenRecycleBin) {
                        BadgedBox(
                            badge = {
                                if (state.trash.isNotEmpty()) {
                                    Badge { Text("${state.trash.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Delete, "Recycle Bin")
                        }
                    }
                    IconButton(onClick = onOpenInfo) {
                        Icon(Icons.Default.Info, "Instructions & info")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FloatingActionButton(
                    onClick = onScanCamera,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_qr_scan),
                        contentDescription = "Scan QR",
                        modifier = Modifier.size(24.dp)
                    )
                }
                ExtendedFloatingActionButton(
                    onClick = onNewQr,
                    expanded = fabExpanded,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("New QR") }
                )
            }
        }
    ) { padding ->
        if (!state.isLoaded) return@Scaffold

        val filtered = state.filteredItems
        val density = LocalDensity.current
        val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 148.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val update = state.availableUpdate
            if (update != null && !state.updateBannerDismissed) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "update_banner") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = AmberAccent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update available · v${update.version}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberOnAccent
                                )
                                Text(
                                    text = "Tap Update to download & install",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberOnAccent.copy(alpha = 0.8f)
                                )
                            }
                            androidx.compose.material3.TextButton(onClick = onOpenUpdate) {
                                Text("Update", fontWeight = FontWeight.Bold, color = AmberOnAccent)
                            }
                            IconButton(onClick = onDismissUpdateBanner, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    tint = AmberOnAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "search_and_chips") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                "Search QR codes",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Clear, "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item(key = "type_all") {
                            FilterChip(
                                selected = state.selectedType == null && !state.favoritesOnly,
                                onClick = { onSelectType(null) },
                                label = { Text("All") }
                            )
                        }
                        if (state.hasFavorites || state.favoritesOnly) {
                            item(key = "type_favorites") {
                                FilterChip(
                                    selected = state.favoritesOnly,
                                    onClick = onToggleFavoritesFilter,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = "Favorites",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Favorites") }
                                )
                            }
                        }
                        items(QrType.entries) { type ->
                            FilterChip(
                                selected = state.selectedType == type && !state.favoritesOnly,
                                onClick = { onSelectType(type) },
                                leadingIcon = { QrTypeIcon(type, Modifier.size(16.dp)) },
                                label = { Text(type.label) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                    if (state.items.isEmpty()) {
                        EmptyState(
                            title = "Your wallet is empty",
                            body = "Save UPI, social, contact, location, link, text, or image QR codes for instant offline access.",
                            actionLabel = "New QR",
                            onAction = onNewQr,
                            secondaryLabel = "Scan QR",
                            onSecondary = onScanCamera
                        )
                    } else {
                        EmptyState(
                            title = "No matching QR codes",
                            body = "Try a different search term or filter.",
                            actionLabel = "Clear filters",
                            onAction = onClearFilters
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val currentOnDelete by rememberUpdatedState(onDelete)
                    val currentItem by rememberUpdatedState(item)
                    // Non-saveable state + return false from confirmValueChange:
                    // snaps the card cleanly back while the confirmation dialog asks Yes/No,
                    // preventing both stale EndToStart states and accidental unconfirmed deletes.
                    val dismissState = remember(item.id, density) {
                        SwipeToDismissBoxState(
                            initialValue = SwipeToDismissBoxValue.Settled,
                            density = density,
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    currentOnDelete(currentItem)
                                }
                                false
                            },
                            positionalThreshold = positionalThreshold
                        )
                    }
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        modifier = Modifier
                            .animateItem()
                            .clip(RoundedCornerShape(22.dp)),
                        backgroundContent = {
                            // Only draw the red backdrop while actively swiping left and clip the
                            // outer SwipeToDismissBox to 22dp so red never bleeds on any corner.
                            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(end = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    ) {
                        QrCard(
                            item = item,
                            onClick = { onCardClick(item) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onEdit = { onEdit(item) },
                            onRename = { onRename(item) },
                            onDuplicate = { onDuplicate(item) },
                            onShare = { onShare(item) },
                            onSave = { onSavePng(item) },
                            onPinWidget = { onPinWidget(item) },
                            onDelete = { onDelete(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 52.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(BrandTealDeep)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    RoundedCornerShape(22.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.logo_mark),
                contentDescription = null,
                modifier = Modifier.size(50.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onAction) {
                Text(actionLabel)
            }
            if (secondaryLabel != null && onSecondary != null) {
                FilledTonalButton(onClick = onSecondary) {
                    Icon(painterResource(R.drawable.ic_qr_scan), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(secondaryLabel)
                }
            }
        }
    }
}
