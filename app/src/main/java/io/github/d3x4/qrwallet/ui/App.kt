package io.github.d3x4.qrwallet.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import io.github.d3x4.qrwallet.R
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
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
import io.github.d3x4.qrwallet.data.BackupCrypto
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.ScannedQr
import io.github.d3x4.qrwallet.data.UpdateFrequency
import io.github.d3x4.qrwallet.qr.QrExporter
import io.github.d3x4.qrwallet.qr.QrImageDecoder
import io.github.d3x4.qrwallet.widget.QrWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ScannedSnackbarVisuals(
    override val message: String,
    val onEdit: () -> Unit,
    val onUndo: () -> Unit
) : SnackbarVisuals {
    override val actionLabel: String = "UNDO"
    override val withDismissAction: Boolean = false
    override val duration: SnackbarDuration = SnackbarDuration.Long
}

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
    var pendingSave by remember { mutableStateOf<Triple<QrItem, String, Int>?>(null) }

    // Scan-to-add, rename, delete-confirm & backup dialog state
    var scannedPreview by remember { mutableStateOf<ScannedQr?>(null) }
    var duplicateCandidate by remember { mutableStateOf<ScannedQr?>(null) }
    var renamingItem by remember { mutableStateOf<QrItem?>(null) }
    var renameText by remember { mutableStateOf("") }
    var pendingDeleteItem by remember { mutableStateOf<QrItem?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportPassword by remember { mutableStateOf("") }
    var pendingDecryptRaw by remember { mutableStateOf<String?>(null) }
    var pendingBackup by remember { mutableStateOf<Pair<String, io.github.d3x4.qrwallet.data.WalletState>?>(null) }
    var confirmReplaceBackup by remember { mutableStateOf<String?>(null) }
    var snackbarJob by remember { mutableStateOf<Job?>(null) }

    fun showMessage(message: String) {
        snackbarJob?.cancel()
        snackbarJob = scope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    fun commitScannedQr(scanned: ScannedQr) {
        val added = viewModel.addScannedQr(scanned)
        viewModel.goHome()
        snackbarJob?.cancel()
        snackbarJob = scope.launch {
            snackbarHostState.showSnackbar(
                ScannedSnackbarVisuals(
                    message = "Added ${added.name}",
                    onEdit = { viewModel.openEdit(added) },
                    onUndo = { viewModel.deleteItem(added) }
                )
            )
        }
    }

    fun requestAddScanned(scanned: ScannedQr) {
        val existing = viewModel.findDuplicateScanned(scanned)
        if (existing != null) {
            duplicateCandidate = scanned
        } else {
            commitScannedQr(scanned)
        }
    }

    fun handleScannedPayload(raw: String?) {
        val scanned = PayloadBuilder.detectScannedQr(raw.orEmpty())
        if (scanned == null) {
            showMessage("Could not read QR code")
            return
        }
        viewModel.recordScanHistory(scanned)
        // Always preview decoded content first — never auto-save or auto-open unknown links
        scannedPreview = scanned
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pwd = pendingExportPassword
        pendingExportPassword = ""
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val plainJson = viewModel.exportBackupJson()
                val outText = if (pwd.isNotEmpty()) {
                    withContext(Dispatchers.Default) { BackupCrypto.encrypt(plainJson, pwd) }
                } else plainJson
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(outText.toByteArray(Charsets.UTF_8))
                } ?: error("Could not open destination")
            }.onSuccess {
                showMessage(if (pwd.isNotEmpty()) "Encrypted backup exported" else "Backup exported")
            }.onFailure {
                showMessage(it.message ?: "Could not export backup")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawResult = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read backup file")
            }
            val raw = rawResult.getOrElse {
                showMessage(it.message ?: "Could not read backup file")
                return@launch
            }
            if (BackupCrypto.isEncryptedEnvelope(raw)) {
                pendingDecryptRaw = raw
            } else {
                viewModel.previewBackup(raw)
                    .onSuccess { decoded -> pendingBackup = raw to decoded }
                    .onFailure { showMessage("Invalid backup file") }
            }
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

    fun performSave(item: QrItem, payload: String, sizePx: Int = 1024) {
        scope.launch {
            val result = QrExporter.saveToGallery(
                context = context,
                item = item,
                payload = payload,
                sizePx = sizePx
            )
            showMessage(result.getOrElse { it.message ?: "Could not save QR image" })
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingSave
        pendingSave = null
        if (granted && pending != null) {
            performSave(pending.first, pending.second, pending.third)
        } else if (!granted) {
            showMessage("Storage permission needed to save PNG")
        }
    }

    fun requestSavePng(item: QrItem, payload: String, sizePx: Int = 1024) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            performSave(item, payload, sizePx)
        } else {
            val perm = Manifest.permission.WRITE_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED) {
                performSave(item, payload, sizePx)
            } else {
                pendingSave = Triple(item, payload, sizePx)
                storagePermissionLauncher.launch(perm)
            }
        }
    }

    fun requestShare(item: QrItem, payload: String) {
        scope.launch {
            val result = QrExporter.shareQr(
                context = context,
                item = item,
                payload = payload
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

    fun requestDelete(item: QrItem) {
        pendingDeleteItem = item
    }

    fun deleteWithUndo(item: QrItem) {
        viewModel.deleteItem(item)
        snackbarJob?.cancel()
        snackbarJob = scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Moved \"${item.name}\" to Recycle Bin",
                actionLabel = "UNDO",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreFromTrash(listOf(item.id))
            }
        }
    }

    val sharedSnackbarHost: @Composable () -> Unit = {
        SnackbarHost(snackbarHostState) { data ->
            val visuals = data.visuals
            if (visuals is ScannedSnackbarVisuals) {
                Snackbar(
                    modifier = Modifier.padding(12.dp),
                    action = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    data.dismiss()
                                    visuals.onEdit()
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = SnackbarDefaults.actionColor
                                )
                            ) {
                                Text("EDIT")
                            }
                            TextButton(
                                onClick = {
                                    data.performAction()
                                    visuals.onUndo()
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = SnackbarDefaults.actionColor
                                )
                            ) {
                                Text("UNDO")
                            }
                        }
                    }
                ) {
                    Text(visuals.message)
                }
            } else {
                Snackbar(snackbarData = data)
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
                onToggleFavoritesFilter = viewModel::toggleFavoritesFilter,
                onClearFilters = viewModel::clearFilters,
                onNewQr = viewModel::openCreate,
                onScanCamera = viewModel::openScanner,
                onScanImage = { imagePickerLauncher.launch("image/*") },
                onCardClick = viewModel::openCard,
                onToggleFavorite = viewModel::toggleFavorite,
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
                onDelete = ::requestDelete,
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
                    quickAmounts = state.quickAmounts,
                    snackbarHost = sharedSnackbarHost,
                    onBack = viewModel::goHome,
                    onToggleFavorite = { viewModel.toggleFavorite(item) },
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
                    onSavePng = { payload, sizePx -> requestSavePng(item, payload, sizePx) },
                    onPinWidget = { requestPin(item) },
                    onDelete = { requestDelete(item) },
                    onMessage = ::showMessage,
                    onTempAmountChange = { amt -> viewModel.updateTempAmount(item.id, amt) },
                    onSaveTempAmount = { amt ->
                        viewModel.saveAmountToUpiItem(item, amt)
                        showMessage("Saved ₹$amt to \"${item.name}\"")
                    },
                    onQuickAmountsChange = { updated ->
                        viewModel.setQuickAmounts(updated)
                        showMessage("Quick amounts updated")
                    }
                )
            }
        }

        AppScreen.Scanner -> {
            QrScannerScreen(
                scanHistory = state.scanHistory,
                saveScanHistory = state.saveScanHistory,
                onToggleSaveHistory = viewModel::setSaveScanHistory,
                onResult = ::handleScannedPayload,
                onDeleteHistory = viewModel::deleteScanHistory,
                onClearHistory = viewModel::clearScanHistory,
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
                    showMessage("Auto-delete set to ${retention.label}")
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
                quickAmounts = state.quickAmounts,
                widgetResetSeconds = state.widgetResetSeconds,
                updateFrequency = state.updateFrequency,
                lastUpdateCheckAt = state.lastUpdateCheckAt,
                updateChecking = state.updateChecking,
                updateStatus = state.updateStatus,
                availableUpdateVersion = state.availableUpdate?.version,
                onAppThemeChange = viewModel::setAppTheme,
                onQuickAmountsChange = { updated ->
                    viewModel.setQuickAmounts(updated)
                    showMessage("Quick amounts updated")
                },
                onWidgetResetSecondsChange = { seconds ->
                    viewModel.setWidgetResetSeconds(seconds)
                    showMessage("Widget auto-reset: ${io.github.d3x4.qrwallet.data.WalletState.formatResetDuration(seconds)}")
                },
                onExportBackup = {
                    showExportDialog = true
                },
                onImportBackup = {
                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                },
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
            quickAmounts = state.quickAmounts,
            onQuickAmountsChange = { updated ->
                viewModel.setQuickAmounts(updated)
                showMessage("Quick amounts updated")
            },
            onDismiss = viewModel::dismissDynamicPrompt,
            onShow = { amt -> viewModel.openDetailWithAmount(promptItem, amt) },
            onSave = { amt -> viewModel.saveAmountToUpiItem(promptItem, amt) }
        )
    }

    scannedPreview?.let { scanned ->
        ScanResultSheet(
            scanned = scanned,
            onAddToWallet = { item ->
                scannedPreview = null
                requestAddScanned(item)
            },
            onMessage = ::showMessage,
            onDismiss = { scannedPreview = null }
        )
    }

    if (showExportDialog) {
        var pwd by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            icon = { Icon(painterResource(R.drawable.ic_lock), null) },
            title = { Text("Export backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Optionally protect this backup JSON with a password (AES-256). Leave blank for plain JSON.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it; err = null },
                        label = { Text("Password (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (pwd.isNotEmpty()) {
                        OutlinedTextField(
                            value = confirm,
                            onValueChange = { confirm = it; err = null },
                            label = { Text("Confirm password") },
                            isError = err != null,
                            supportingText = err?.let { m -> { Text(m) } },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pwd.isNotEmpty() && pwd != confirm) {
                            err = "Passwords do not match"
                            return@TextButton
                        }
                        pendingExportPassword = pwd
                        showExportDialog = false
                        val name = if (pwd.isNotEmpty()) "qr-wallet-backup-encrypted.json" else "qr-wallet-backup.json"
                        exportBackupLauncher.launch(name)
                    }
                ) { Text("Export") }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingDecryptRaw?.let { rawEnvelope ->
        var pwd by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { pendingDecryptRaw = null },
            icon = { Icon(painterResource(R.drawable.ic_lock), null) },
            title = { Text("Unlock encrypted backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the password used when exporting this backup.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it; err = null },
                        label = { Text("Backup password") },
                        isError = err != null,
                        supportingText = err?.let { m -> { Text(m) } },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.Default) { BackupCrypto.decrypt(rawEnvelope, pwd) }
                                .onSuccess { plainJson ->
                                    viewModel.previewBackup(plainJson)
                                        .onSuccess { decoded ->
                                            pendingDecryptRaw = null
                                            pendingBackup = plainJson to decoded
                                        }
                                        .onFailure { err = "Backup data is invalid or corrupted" }
                                }
                                .onFailure { err = it.message ?: "Incorrect password" }
                        }
                    }
                ) { Text("Unlock") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDecryptRaw = null }) { Text("Cancel") }
            }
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

    pendingDeleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("Delete QR?") },
            text = { Text("Are you sure you want to delete this item?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteItem = null
                        deleteWithUndo(item)
                    }
                ) {
                    Text("Yes", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("No")
                }
            }
        )
    }

    pendingBackup?.let { (raw, preview) ->
        AlertDialog(
            onDismissRequest = { pendingBackup = null },
            title = { Text("Restore backup") },
            text = {
                val trashNote = if (preview.trash.isNotEmpty()) " and ${preview.trash.size} in Recycle Bin" else ""
                Text(
                    "Found ${preview.items.size} QR${if (preview.items.size == 1) "" else "s"}$trashNote.\n" +
                        "Merge adds only new QRs. Replace overwrites your current wallet."
                )
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = {
                            pendingBackup = null
                            confirmReplaceBackup = raw
                        }
                    ) {
                        Text("Replace", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(
                        onClick = {
                            pendingBackup = null
                            scope.launch {
                                viewModel.importBackupJson(raw, replace = false)
                                    .onSuccess { (n, missing) ->
                                        val warn = if (missing > 0) " ($missing image missing)" else ""
                                        showMessage("Added $n new QR${if (n == 1) "" else "s"}$warn")
                                    }
                                    .onFailure { showMessage("Invalid backup file") }
                            }
                        }
                    ) {
                        Text("Merge")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBackup = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    confirmReplaceBackup?.let { raw ->
        AlertDialog(
            onDismissRequest = { confirmReplaceBackup = null },
            title = { Text("Replace entire wallet?") },
            text = { Text("Are you sure you want to delete your current wallet and replace it with this backup?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReplaceBackup = null
                        scope.launch {
                            viewModel.importBackupJson(raw, replace = true)
                                .onSuccess { (n, missing) ->
                                    val warn = if (missing > 0) " ($missing image missing)" else ""
                                    showMessage("Restored $n QR${if (n == 1) "" else "s"}$warn")
                                }
                                .onFailure { showMessage("Invalid backup file") }
                        }
                    }
                ) {
                    Text("Yes", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplaceBackup = null }) {
                    Text("No")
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
