package io.github.d3x4.qrwallet.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.d3x4.qrwallet.data.AppThemeMode
import io.github.d3x4.qrwallet.data.MetaKeys
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrIconKind
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.ScanHistoryEntry
import io.github.d3x4.qrwallet.data.ScannedQr
import io.github.d3x4.qrwallet.data.TrashRetention
import io.github.d3x4.qrwallet.data.TrashedQrItem
import io.github.d3x4.qrwallet.data.UpdateFrequency
import io.github.d3x4.qrwallet.data.WalletRepository
import io.github.d3x4.qrwallet.data.WalletState
import io.github.d3x4.qrwallet.data.WidgetAmountTimeout
import io.github.d3x4.qrwallet.qr.ImageStore
import io.github.d3x4.qrwallet.update.ReleaseInfo
import io.github.d3x4.qrwallet.update.UpdateChecker
import io.github.d3x4.qrwallet.widget.QrWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AppScreen {
    data object Home : AppScreen
    data class Form(val editing: QrItem? = null) : AppScreen
    data class Detail(val itemId: String, val tempAmount: String? = null) : AppScreen
    data object Scanner : AppScreen
    data object RecycleBin : AppScreen
    data object Info : AppScreen
}

data class UiState(
    val isLoaded: Boolean = false,
    val items: List<QrItem> = emptyList(),
    val trash: List<TrashedQrItem> = emptyList(),
    val trashRetention: TrashRetention = TrashRetention.DAYS_15,
    val appTheme: AppThemeMode = AppThemeMode.SYSTEM,
    val quickAmounts: List<String> = WalletState.DEFAULT_QUICK_AMOUNTS,
    val widgetAmountTimeout: WidgetAmountTimeout = WidgetAmountTimeout.OFF,
    val widgetResetSeconds: Int? = WalletState.DEFAULT_RESET_SECONDS,
    val saveScanHistory: Boolean = true,
    val scanHistory: List<ScanHistoryEntry> = emptyList(),
    val updateFrequency: UpdateFrequency = UpdateFrequency.DAILY,
    val lastUpdateCheckAt: Long = 0L,
    val updateChecking: Boolean = false,
    val updateStatus: String? = null,
    val availableUpdate: ReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val updateBannerDismissed: Boolean = false,
    val searchQuery: String = "",
    val selectedType: QrType? = null,
    val favoritesOnly: Boolean = false,
    val screen: AppScreen = AppScreen.Home,
    val dynamicUpiPrompt: QrItem? = null
) {
    val hasFavorites: Boolean
        get() = items.any { it.isFavorite }

    val filteredItems: List<QrItem>
        get() {
            val q = searchQuery.trim()
            return items.filter { item ->
                val favOk = !favoritesOnly || item.isFavorite
                val typeOk = selectedType == null || item.type == selectedType
                val queryOk = q.isEmpty() ||
                    item.name.contains(q, ignoreCase = true) ||
                    item.displayLabel.contains(q, ignoreCase = true)
                favOk && typeOk && queryOk
            }.sortedByDescending { it.isFavorite }
        }
}

private data class LocalNavState(
    val searchQuery: String = "",
    val selectedType: QrType? = null,
    val favoritesOnly: Boolean = false,
    val screen: AppScreen = AppScreen.Home,
    val dynamicUpiPrompt: QrItem? = null,
    val updateChecking: Boolean = false,
    val updateStatus: String? = null,
    val availableUpdate: ReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val updateBannerDismissed: Boolean = false
)

class QrWalletViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = WalletRepository(application)
    private val navState = MutableStateFlow(LocalNavState())

    val uiState: StateFlow<UiState> = combine(repo.stateFlow, navState) { wallet, nav ->
        UiState(
            isLoaded = true,
            items = wallet.items,
            trash = wallet.trash,
            trashRetention = wallet.trashRetention,
            appTheme = wallet.appTheme,
            quickAmounts = WalletState.sanitizeQuickAmounts(wallet.quickAmounts),
            widgetAmountTimeout = wallet.widgetAmountTimeout,
            widgetResetSeconds = WalletState.clampResetSeconds(wallet.widgetResetSeconds),
            saveScanHistory = wallet.saveScanHistory,
            scanHistory = wallet.scanHistory,
            updateFrequency = wallet.updateFrequency,
            lastUpdateCheckAt = wallet.lastUpdateCheckAt,
            updateChecking = nav.updateChecking,
            updateStatus = nav.updateStatus,
            availableUpdate = nav.availableUpdate,
            showUpdateDialog = nav.showUpdateDialog,
            updateBannerDismissed = nav.updateBannerDismissed,
            searchQuery = nav.searchQuery,
            selectedType = nav.selectedType,
            favoritesOnly = nav.favoritesOnly,
            screen = nav.screen,
            dynamicUpiPrompt = nav.dynamicUpiPrompt
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    init {
        purgeExpiredTrash()
        viewModelScope.launch {
            val state = repo.getState()
            UpdateChecker.scheduleBackgroundCheck(getApplication(), state.updateFrequency)
            if (state.updateFrequency.isDue(state.lastUpdateCheckAt, System.currentTimeMillis())) {
                checkForUpdates(manual = false, openDialogIfAvailable = false)
            }
        }
    }

    fun setUpdateFrequency(frequency: UpdateFrequency) {
        viewModelScope.launch {
            repo.updateState { it.copy(updateFrequency = frequency) }
            UpdateChecker.scheduleBackgroundCheck(getApplication(), frequency)
        }
    }

    fun openUpdateDialog() {
        if (navState.value.availableUpdate != null) {
            navState.value = navState.value.copy(showUpdateDialog = true)
        }
    }

    fun dismissUpdateDialog() {
        navState.value = navState.value.copy(showUpdateDialog = false)
    }

    fun dismissUpdateBanner() {
        navState.value = navState.value.copy(updateBannerDismissed = true)
    }

    fun checkForUpdates(manual: Boolean, openDialogIfAvailable: Boolean = manual) {
        if (navState.value.updateChecking) return
        navState.value = navState.value.copy(
            updateChecking = true,
            updateStatus = if (manual) "Checking GitHub…" else navState.value.updateStatus
        )
        viewModelScope.launch {
            val result = UpdateChecker.checkLatest()
            val now = System.currentTimeMillis()
            if (result !is UpdateChecker.CheckResult.Error) {
                repo.updateState { it.copy(lastUpdateCheckAt = now) }
            }
            when (result) {
                is UpdateChecker.CheckResult.UpdateAvailable -> {
                    val release = result.release
                    navState.value = navState.value.copy(
                        updateChecking = false,
                        availableUpdate = release,
                        updateStatus = "Update available: v${release.version}",
                        updateBannerDismissed = false,
                        showUpdateDialog = if (openDialogIfAvailable) true else navState.value.showUpdateDialog
                    )
                    val lastNotified = repo.getState().lastNotifiedVersion
                    if (!manual && release.version != lastNotified) {
                        UpdateChecker.showUpdateNotification(getApplication(), release)
                        repo.updateState { it.copy(lastNotifiedVersion = release.version) }
                    }
                }
                UpdateChecker.CheckResult.UpToDate -> {
                    navState.value = navState.value.copy(
                        updateChecking = false,
                        availableUpdate = null,
                        showUpdateDialog = false,
                        updateStatus = "You're up to date"
                    )
                }
                is UpdateChecker.CheckResult.Error -> {
                    navState.value = navState.value.copy(
                        updateChecking = false,
                        updateStatus = if (manual) result.message else navState.value.updateStatus
                    )
                }
            }
        }
    }

    fun setAppTheme(mode: AppThemeMode) {
        viewModelScope.launch { repo.updateState { it.copy(appTheme = mode) } }
    }

    fun setQuickAmounts(amounts: List<String>) {
        val clean = WalletState.sanitizeQuickAmounts(amounts)
        viewModelScope.launch { repo.updateState { it.copy(quickAmounts = clean) } }
    }

    fun setWidgetAmountTimeout(timeout: WidgetAmountTimeout) {
        viewModelScope.launch { repo.updateState { it.copy(widgetAmountTimeout = timeout) } }
    }

    fun setWidgetResetSeconds(seconds: Int?) {
        val clean = WalletState.clampResetSeconds(seconds)
        viewModelScope.launch { repo.updateState { it.copy(widgetResetSeconds = clean) } }
    }

    fun toggleFavorite(item: QrItem) {
        viewModelScope.launch {
            repo.updateState { state ->
                state.copy(
                    items = state.items.map {
                        if (it.id == item.id) it.copy(isFavorite = !it.isFavorite) else it
                    }
                )
            }
        }
    }

    fun toggleFavoritesFilter() {
        navState.value = navState.value.copy(
            favoritesOnly = !navState.value.favoritesOnly,
            selectedType = if (!navState.value.favoritesOnly) null else navState.value.selectedType
        )
    }

    fun setSaveScanHistory(enabled: Boolean) {
        viewModelScope.launch {
            repo.updateState { it.copy(saveScanHistory = enabled) }
        }
    }

    fun recordScanHistory(scanned: ScannedQr) {
        val entry = ScanHistoryEntry(
            id = UUID.randomUUID().toString(),
            raw = scanned.payload,
            type = scanned.type,
            label = scanned.suggestedName,
            scannedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repo.updateState { state ->
                if (!state.saveScanHistory) return@updateState state
                val deduped = state.scanHistory.filterNot { it.raw == entry.raw }
                state.copy(scanHistory = (listOf(entry) + deduped).take(WalletState.MAX_SCAN_HISTORY))
            }
        }
    }

    fun deleteScanHistory(id: String) {
        viewModelScope.launch {
            repo.updateState { state ->
                state.copy(scanHistory = state.scanHistory.filterNot { it.id == id })
            }
        }
    }

    fun clearScanHistory() {
        viewModelScope.launch {
            repo.updateState { it.copy(scanHistory = emptyList()) }
        }
    }

    suspend fun exportBackupJson(): String = repo.encodeBackup(repo.getState())

    suspend fun previewBackup(raw: String): Result<WalletState> = repo.decodeBackup(raw)

    suspend fun importBackupJson(raw: String, replace: Boolean): Result<Pair<Int, Int>> {
        val decoded = repo.decodeBackup(raw).getOrElse { return Result.failure(it) }
        var missingImages = 0
        fun sanitizeItem(item: QrItem): QrItem {
            val img = item.imagePath
            if (item.isImageQr && !img.isNullOrBlank() && !java.io.File(img).exists()) {
                missingImages++
                return item.copy(imagePath = null)
            }
            return item
        }
        val cleanItems = decoded.items.map(::sanitizeItem)
        val cleanTrash = decoded.trash.map { it.copy(item = sanitizeItem(it.item)) }
        var count = 0
        repo.updateState { current ->
            if (replace) {
                count = cleanItems.size
                decoded.copy(items = cleanItems, trash = cleanTrash)
            } else {
                val existingIds = current.items.mapTo(HashSet()) { it.id }
                val newItems = cleanItems.filter { it.id !in existingIds }
                count = newItems.size
                current.copy(items = newItems + current.items)
            }
        }
        if (replace) {
            QrWidgetUpdater.clearAllTempAmounts(getApplication())
        }
        QrWidgetUpdater.updateAll(getApplication())
        return Result.success(count to missingImages)
    }

    fun openQrById(qrId: String, tempAmount: String? = null) {
        if (qrId.isBlank()) return
        viewModelScope.launch {
            if (repo.getState().items.any { it.id == qrId }) {
                val clean = tempAmount?.trim()?.takeIf { it.isNotEmpty() }
                navState.value = navState.value.copy(screen = AppScreen.Detail(qrId, tempAmount = clean))
            }
        }
    }

    fun setSearchQuery(query: String) {
        navState.value = navState.value.copy(searchQuery = query)
    }

    fun selectType(type: QrType?) {
        navState.value = navState.value.copy(
            selectedType = if (navState.value.selectedType == type) null else type,
            favoritesOnly = false
        )
    }

    fun clearFilters() {
        navState.value = navState.value.copy(searchQuery = "", selectedType = null, favoritesOnly = false)
    }

    fun openCreate() {
        navState.value = navState.value.copy(screen = AppScreen.Form(null))
    }

    fun openEdit(item: QrItem) {
        navState.value = navState.value.copy(screen = AppScreen.Form(item), dynamicUpiPrompt = null)
    }

    fun openInfo() {
        navState.value = navState.value.copy(screen = AppScreen.Info)
    }

    fun openRecycleBin() {
        purgeExpiredTrash()
        navState.value = navState.value.copy(screen = AppScreen.RecycleBin, dynamicUpiPrompt = null)
    }

    fun openScanner() {
        navState.value = navState.value.copy(screen = AppScreen.Scanner)
    }

    fun openCard(item: QrItem) {
        if (item.isDynamicUpi) {
            navState.value = navState.value.copy(dynamicUpiPrompt = item)
        } else {
            navState.value = navState.value.copy(screen = AppScreen.Detail(item.id))
        }
    }

    fun dismissDynamicPrompt() {
        navState.value = navState.value.copy(dynamicUpiPrompt = null)
    }

    fun openDetailWithAmount(item: QrItem, amount: String?) {
        val clean = amount?.trim()?.takeIf { it.isNotEmpty() }
        navState.value = navState.value.copy(
            dynamicUpiPrompt = null,
            screen = AppScreen.Detail(item.id, tempAmount = clean)
        )
    }

    fun updateTempAmount(itemId: String, amount: String?) {
        val clean = amount?.trim()?.takeIf { it.isNotEmpty() }
        val cur = navState.value.screen
        if (cur is AppScreen.Detail && cur.itemId == itemId) {
            navState.value = navState.value.copy(screen = cur.copy(tempAmount = clean))
        }
    }

    fun goHome() {
        navState.value = navState.value.copy(screen = AppScreen.Home, dynamicUpiPrompt = null)
    }

    fun saveItem(item: QrItem, isNew: Boolean) {
        viewModelScope.launch {
            repo.updateState { state ->
                val updated = if (isNew) {
                    listOf(item) + state.items
                } else {
                    state.items.map { if (it.id == item.id) item else it }
                }
                state.copy(items = updated)
            }
            QrWidgetUpdater.updateAll(getApplication())
            navState.value = navState.value.copy(screen = AppScreen.Home)
        }
    }

    fun findDuplicateScanned(scanned: ScannedQr): QrItem? {
        val upi = scanned.parsedUpi
        return if (upi != null) {
            uiState.value.items.firstOrNull { item ->
                item.type == QrType.UPI &&
                    item.meta[MetaKeys.UPI_ID].orEmpty().trim().equals(upi.upiId, ignoreCase = true) &&
                    item.meta[MetaKeys.UPI_AMOUNT].orEmpty().trim() == upi.amount
            }
        } else {
            uiState.value.items.firstOrNull { it.payload.trim() == scanned.payload.trim() }
        }
    }

    fun addScannedQr(scanned: ScannedQr): QrItem {
        val item = QrItem(
            id = UUID.randomUUID().toString(),
            name = scanned.suggestedName,
            type = scanned.type,
            payload = scanned.payload,
            createdAt = System.currentTimeMillis(),
            meta = scanned.meta,
            icon = QrIcon.defaultFor(scanned.type, scanned.socialPlatform)
        )
        viewModelScope.launch {
            repo.updateState { state -> state.copy(items = listOf(item) + state.items) }
            QrWidgetUpdater.updateAll(getApplication())
        }
        return item
    }

    fun saveAmountToUpiItem(item: QrItem, amount: String) {
        if (item.isSignedUpi) return
        val clean = amount.trim()
        if (clean.isEmpty()) return
        val newMeta = item.meta.toMutableMap().apply {
            put(MetaKeys.UPI_AMOUNT, clean)
            put(MetaKeys.UPI_FIXED, "true")
        }
        val updatedItem = item.copy(
            payload = PayloadBuilder.buildUpiWithAmount(item, clean),
            meta = newMeta
        )
        viewModelScope.launch {
            repo.updateState { state ->
                state.copy(items = state.items.map { if (it.id == item.id) updatedItem else it })
            }
            QrWidgetUpdater.updateAll(getApplication())
            navState.value = navState.value.copy(
                screen = AppScreen.Detail(item.id, tempAmount = null),
                dynamicUpiPrompt = null
            )
        }
    }

    fun duplicateItem(item: QrItem) {
        val copy = item.copy(
            id = UUID.randomUUID().toString(),
            name = "${item.name} (copy)",
            createdAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repo.updateState { state ->
                val idx = state.items.indexOfFirst { it.id == item.id }
                val list = state.items.toMutableList()
                if (idx >= 0) list.add(idx + 1, copy) else list.add(0, copy)
                state.copy(items = list)
            }
            QrWidgetUpdater.updateAll(getApplication())
        }
    }

    fun renameItem(item: QrItem, rawName: String) {
        val clean = rawName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repo.updateState { state ->
                state.copy(items = state.items.map { if (it.id == item.id) it.copy(name = clean) else it })
            }
            QrWidgetUpdater.updateAll(getApplication())
        }
    }

    /** Moves [item] to the Recycle Bin so it can be restored via Undo or from Recycle Bin. */
    fun deleteItem(item: QrItem) {
        if ((navState.value.screen as? AppScreen.Detail)?.itemId == item.id) {
            navState.value = navState.value.copy(screen = AppScreen.Home)
        }
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            repo.updateState { state ->
                val idx = state.items.indexOfFirst { it.id == item.id }
                if (idx < 0) return@updateState state
                val removed = state.items[idx]
                val trashed = TrashedQrItem(
                    item = removed,
                    deletedAt = now,
                    originalIndex = idx
                )
                state.copy(
                    items = state.items.filterNot { it.id == item.id },
                    trash = listOf(trashed) + state.trash.filterNot { it.item.id == item.id }
                )
            }
            QrWidgetUpdater.updateAll(getApplication())
        }
    }

    /** Restores the specified QR IDs from the Recycle Bin back into the wallet. */
    fun restoreFromTrash(itemIds: Collection<String>) {
        val idSet = itemIds.toSet()
        if (idSet.isEmpty()) return
        viewModelScope.launch {
            repo.updateState { state ->
                val toRestore = state.trash
                    .filter { it.item.id in idSet }
                    .sortedBy { it.originalIndex }
                if (toRestore.isEmpty()) return@updateState state
                val items = state.items.toMutableList()
                for (entry in toRestore) {
                    if (items.none { it.id == entry.item.id }) {
                        items.add(entry.originalIndex.coerceIn(0, items.size), entry.item)
                    }
                }
                state.copy(
                    items = items,
                    trash = state.trash.filterNot { it.item.id in idSet }
                )
            }
            QrWidgetUpdater.updateAll(getApplication())
        }
    }

    /** Permanently deletes the specified items from the Recycle Bin and cleans up orphaned files. */
    fun deletePermanently(itemIds: Collection<String>) {
        val idSet = itemIds.toSet()
        if (idSet.isEmpty()) return
        viewModelScope.launch {
            val removed = mutableListOf<QrItem>()
            val after = repo.updateState { state ->
                removed.clear()
                removed.addAll(state.trash.filter { it.item.id in idSet }.map { it.item })
                state.copy(trash = state.trash.filterNot { it.item.id in idSet })
            }
            cleanupUnreferencedImages(after, removed)
        }
    }

    /** Permanently deletes all items currently in the Recycle Bin. */
    fun emptyTrash() {
        viewModelScope.launch {
            val removed = mutableListOf<QrItem>()
            val after = repo.updateState { state ->
                removed.clear()
                removed.addAll(state.trash.map { it.item })
                state.copy(trash = emptyList())
            }
            cleanupUnreferencedImages(after, removed)
        }
    }

    /** Updates Recycle Bin retention and removes any entries expired under the new period. */
    fun setTrashRetention(retention: TrashRetention) {
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            val removed = mutableListOf<QrItem>()
            val after = repo.updateState { state ->
                val (expired, kept) = state.trash.partition { retention.isExpired(it.deletedAt, now) }
                removed.clear()
                removed.addAll(expired.map { it.item })
                state.copy(trash = kept, trashRetention = retention)
            }
            cleanupUnreferencedImages(after, removed)
        }
    }

    fun purgeExpiredTrash() {
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            val removed = mutableListOf<QrItem>()
            val after = repo.updateState { state ->
                val (expired, kept) = state.trash.partition {
                    state.trashRetention.isExpired(it.deletedAt, now)
                }
                if (expired.isEmpty()) return@updateState state
                removed.clear()
                removed.addAll(expired.map { it.item })
                state.copy(trash = kept)
            }
            cleanupUnreferencedImages(after, removed)
        }
    }

    private fun cleanupUnreferencedImages(state: WalletState, removedItems: List<QrItem>) {
        if (removedItems.isEmpty()) return
        val activePaths = buildSet {
            (state.items + state.trash.map { it.item }).forEach { item ->
                item.imagePath?.takeIf { it.isNotBlank() }?.let(::add)
                if (item.icon.kind == QrIconKind.IMAGE && item.icon.value.isNotBlank()) {
                    add(item.icon.value)
                }
            }
        }
        removedItems.forEach { item ->
            item.imagePath?.takeIf { it.isNotBlank() && it !in activePaths }?.let(ImageStore::deleteFile)
            if (item.icon.kind == QrIconKind.IMAGE && item.icon.value.isNotBlank() && item.icon.value !in activePaths) {
                ImageStore.deleteFile(item.icon.value)
            }
        }
    }
}
