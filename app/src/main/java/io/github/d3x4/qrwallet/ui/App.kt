package io.github.d3x4.qrwallet.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.ScannedQr
import io.github.d3x4.qrwallet.data.UpdateFrequency
import io.github.d3x4.qrwallet.qr.QrExporter
import io.github.d3x4.qrwallet.qr.QrImageDecoder
import io.github.d3x4.qrwallet.widget.QrWidgetUpdater
import kotlinx.coroutines.launch

@Composable
fun QrWalletApp(viewModel: QrWalletViewModel) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    // Ask once for notification permission on Android 13+ so background update alerts work
    LaunchedEffect(state.isLoaded, state.updateFrequency) {
        if (state.isLoaded &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            state.updateFrequency != UpdateFrequency.MANUAL
        ) {
            val prefs = context.getSharedPreferences("qr_wallet_prefs", Context.MODE_PRIVATE)
            val alreadyAsked = prefs.getBoolean("asked_notif_perm", false)
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!alreadyAsked && !granted) {
                prefs.edit().putBoolean("asked_notif_perm", true).apply()
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Needed only on API 24-28 for legacy gallery saves
    var pendingSave by remember { mutableStateOf<Pair<QrItem, String>?>(null) }

    // Scan-to-add & rename dialog state
    var duplicateCandidate by remember { mutableStateOf<ScannedQr?>(null) }
    var renamingItem by remember { mutableStateOf<QrItem?>(null) }
    var renameText by remember { mutableStateOf("") }
    var lastAddedItem by remember { mutableStateOf<QrItem?>(null) }
    var lastDeletedItem by remember { mutableStateOf<QrItem?>(null) }

    fun showMessage(message: String) {
        lastAddedItem = null
        lastDeletedItem = null
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun commitScannedQr(scanned: ScannedQr) {
        val added = viewModel.addScannedQr(scanned)
        lastDeletedItem = null
        lastAddedItem = added
        viewModel.goHome()
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = "Added ${added.name}",
                duration = SnackbarDuration.Long
            )
            if (res == SnackbarResult.Dismissed && lastAddedItem?.id == added.id) {
                lastAddedItem = null
            }
        }
    }

    fun handleScannedPayload(raw: String?) {
        val scanned = PayloadBuilder.detectScannedQr(raw.orEmpty())
        if (scanned == null) {
            showMessage("Could not read QR code")
            viewModel.goHome()
            return
        }
        val existing = viewModel.findDuplicateScanned(scanned)
        if (existing != null) {
            viewModel.goHome()
            duplicateCandidate = scanned
        } else {
            commitScannedQr(scanned)
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = QrImageDecoder.decodeFromUri(context, uri)
            if (decoded == null) {
                showMessage("No QR code found in that image")
            } else {
                handleScannedPayload(decoded)
            }
        }
    }

    fun performSave(item: QrItem, payload: String) {
        lastAddedItem = null
        scope.launch {
            val result = QrExporter.saveToGallery(
                context = context,
                title = item.name,
                payload = payload,
                fgColor = item.theme.fgArgb,
                bgColor = item.theme.bgArgb,
                icon = if (item.isImageQr) QrIcon.NONE else item.icon,
                imagePath = item.imagePath
            )
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                result.getOrElse { it.message ?: "Could not save QR image" }
            )
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingSave
        pendingSave = null
        if (granted && pending != null) {
            performSave(pending.first, pending.second)
        } else if (!granted) {
            showMessage("Storage permission needed to save PNG")
        }
    }

    fun requestSavePng(item: QrItem, payload: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            performSave(item, payload)
        } else {
            val perm = Manifest.permission.WRITE_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED) {
                performSave(item, payload)
            } else {
                pendingSave = item to payload
                storagePermissionLauncher.launch(perm)
            }
        }
    }

    fun requestShare(item: QrItem, payload: String) {
        scope.launch {
            val result = QrExporter.shareQr(
                context = context,
                title = item.name,
                payload = payload,
                fgColor = item.theme.fgArgb,
                bgColor = item.theme.bgArgb,
                icon = if (item.isImageQr) QrIcon.NONE else item.icon,
                imagePath = item.imagePath
            )
            result.onFailure { showMessage(it.message ?: "Could not share QR") }
        }
    }

    fun requestPin(item: QrItem) {
        val supported = QrWidgetUpdater.requestPin(context, item.id)
        if (!supported) {
            showMessage("Long-press your home screen → Widgets → QR Wallet")
        }
    }

    fun deleteWithUndo(item: QrItem) {
        lastAddedItem = null
        lastDeletedItem = item
        viewModel.deleteItem(item)
        val msg = "Moved \"${item.name}\" to Recycle Bin"
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Long
            )
            if (res == SnackbarResult.Dismissed && lastDeletedItem?.id == item.id) {
                lastDeletedItem = null
            }
        }
    }

    val sharedSnackbarHost: @Composable () -> Unit = {
        SnackbarHost(snackbarHostState) { data ->
            val added = lastAddedItem
            val deleted = lastDeletedItem
            when {
                added != null && data.visuals.message == "Added ${added.name}" -> {
                    Snackbar(
                        modifier = Modifier.padding(12.dp),
                        action = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        lastAddedItem = null
                                        data.dismiss()
                                        viewModel.openEdit(added)
                                    }
                                ) {
                                    Text("EDIT")
                                }
                                TextButton(
                                    onClick = {
                                        lastAddedItem = null
                                        data.dismiss()
                                        viewModel.deleteItem(added)
                                    }
                                ) {
                                    Text("UNDO")
                                }
                            }
                        }
                    ) {
                        Text(data.visuals.message)
                    }
                }
                deleted != null && data.visuals.message == "Moved \"${deleted.name}\" to Recycle Bin" -> {
                    Snackbar(
                        modifier = Modifier.padding(12.dp),
                        action = {
                            TextButton(
                                onClick = {
                                    lastDeletedItem = null
                                    data.dismiss()
                                    viewModel.restoreFromTrash(listOf(deleted.id))
                                }
                            ) {
                                Text("UNDO")
                            }
                        }
                    ) {
                        Text(data.visuals.message)
                    }
                }
                else -> Snackbar(snackbarData = data)
            }
        }
    }

    BackHandler(enabled = state.screen !is AppScreen.Home) {
        viewModel.goHome()
    }

    when (val screen = state.screen) {
        AppScreen.Home -> {
            HomeScreen(
                state = state,
                snackbarHost = sharedSnackbarHost,
                onSearchChange = viewModel::setSearchQuery,
                onSelectType = viewModel::selectType,
                onClearFilters = viewModel::clearFilters,
                onNewQr = viewModel::openCreate,
                onScanCamera = viewModel::openScanner,
                onScanImage = { imagePickerLauncher.launch("image/*") },
                onCardClick = viewModel::openCard,
                onEdit = viewModel::openEdit,
                onRename = { item ->
                    renamingItem = item
                    renameText = item.name
                },
                onDuplicate = { item ->
                    viewModel.duplicateItem(item)
                    showMessage("Duplicated \"${item.name}\"")
                },
                onShare = { item -> requestShare(item, item.payload) },
                onSavePng = { item -> requestSavePng(item, item.payload) },
                onPinWidget = ::requestPin,
                onDelete = ::deleteWithUndo,
                onOpenUpdate = viewModel::openUpdateDialog,
                onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                onOpenRecycleBin = viewModel::openRecycleBin,
                onOpenInfo = viewModel::openInfo
            )
        }

        is AppScreen.Form -> {
            QrFormScreen(
                editing = screen.editing,
                onSave = viewModel::saveItem,
                onBack = viewModel::goHome
            )
        }

        is AppScreen.Detail -> {
            val item = state.items.firstOrNull { it.id == screen.itemId }
            if (item == null) {
                LaunchedEffect(screen.itemId, state.isLoaded) {
                    if (state.isLoaded) viewModel.goHome()
                }
            } else {
                QrDetailScreen(
                    item = item,
                    tempAmount = screen.tempAmount,
                    snackbarHost = sharedSnackbarHost,
                    onBack = viewModel::goHome,
                    onEdit = { viewModel.openEdit(item) },
                    onRename = {
                        renamingItem = item
                        renameText = item.name
                    },
                    onDuplicate = {
                        viewModel.duplicateItem(item)
                        showMessage("Duplicated \"${item.name}\"")
                    },
                    onShare = { payload -> requestShare(item, payload) },
                    onSavePng = { payload -> requestSavePng(item, payload) },
                    onPinWidget = { requestPin(item) },
                    onDelete = { deleteWithUndo(item) },
                    onTempAmountChange = { amt -> viewModel.updateTempAmount(item.id, amt) },
                    onSaveTempAmount = { amt ->
                        viewModel.saveAmountToUpiItem(item, amt)
                        showMessage("Saved ₹$amt to \"${item.name}\"")
                    }
                )
            }
        }

        AppScreen.Scanner -> {
            QrScannerScreen(
                onResult = ::handleScannedPayload,
                onPickImage = { imagePickerLauncher.launch("image/*") },
                onBack = viewModel::goHome
            )
        }

        AppScreen.RecycleBin -> {
            RecycleBinScreen(
                trash = state.trash,
                retention = state.trashRetention,
                snackbarHost = sharedSnackbarHost,
                onRetentionChange = { retention ->
                    viewModel.setTrashRetention(retention)
                    showMessage(
                        if (retention.durationMs == null) "Keeping deleted QRs forever"
                        else "Auto-delete set to ${retention.label}"
                    )
                },
                onRestoreSelected = { ids ->
                    viewModel.restoreFromTrash(ids)
                    showMessage(if (ids.size == 1) "Restored 1 QR" else "Restored ${ids.size} QRs")
                },
                onDeletePermanently = { ids ->
                    viewModel.deletePermanently(ids)
                    showMessage(if (ids.size == 1) "Deleted permanently" else "Deleted ${ids.size} QRs")
                },
                onEmptyBin = {
                    viewModel.emptyTrash()
                    showMessage("Recycle bin emptied")
                },
                onBack = viewModel::goHome
            )
        }

        AppScreen.Info -> {
            InfoScreen(
                appTheme = state.appTheme,
                updateFrequency = state.updateFrequency,
                lastUpdateCheckAt = state.lastUpdateCheckAt,
                updateChecking = state.updateChecking,
                updateStatus = state.updateStatus,
                availableUpdateVersion = state.availableUpdate?.version,
                onAppThemeChange = viewModel::setAppTheme,
                onUpdateFrequencyChange = { freq ->
                    viewModel.setUpdateFrequency(freq)
                    if (freq != UpdateFrequency.MANUAL &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onCheckUpdates = { viewModel.checkForUpdates(manual = true) },
                onOpenUpdate = viewModel::openUpdateDialog,
                onBack = viewModel::goHome
            )
        }
    }

    if (state.showUpdateDialog) {
        state.availableUpdate?.let { release ->
            UpdateDialog(
                release = release,
                onDismiss = viewModel::dismissUpdateDialog
            )
        }
    }

    state.dynamicUpiPrompt?.let { promptItem ->
        DynamicUpiAmountSheet(
            item = promptItem,
            onDismiss = viewModel::dismissDynamicPrompt,
            onShow = { amt -> viewModel.openDetailWithAmount(promptItem, amt) },
            onSave = { amt -> viewModel.saveAmountToUpiItem(promptItem, amt) }
        )
    }

    duplicateCandidate?.let { scanned ->
        AlertDialog(
            onDismissRequest = { duplicateCandidate = null },
            title = { Text("Already saved. Add anyway?") },
            text = {
                val upi = scanned.parsedUpi
                val detail = if (upi != null) {
                    val amt = if (upi.amount.isNotBlank()) " · ₹${upi.amount}" else " · Dynamic"
                    "${scanned.suggestedName} (${upi.upiId}$amt)"
                } else {
                    val label = scanned.socialPlatform?.let { "Social · ${it.label}" } ?: scanned.type.label
                    "$label: ${scanned.suggestedName}"
                }
                Text(detail)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        duplicateCandidate = null
                        commitScannedQr(scanned)
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicateCandidate = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    renamingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { renamingItem = null },
            title = { Text("Rename QR") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    placeholder = { Text("QR name") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameItem(item, renameText)
                        renamingItem = null
                    },
                    enabled = renameText.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
