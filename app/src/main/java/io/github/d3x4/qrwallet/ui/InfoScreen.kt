package io.github.d3x4.qrwallet.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.d3x4.qrwallet.BuildConfig
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.AppThemeMode
import io.github.d3x4.qrwallet.data.UpdateFrequency
import io.github.d3x4.qrwallet.data.WalletState
import io.github.d3x4.qrwallet.ui.theme.AmberAccent
import io.github.d3x4.qrwallet.ui.theme.AmberOnAccent
import io.github.d3x4.qrwallet.ui.theme.BrandTealDeep
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(
    appTheme: AppThemeMode,
    quickAmounts: List<String>,
    widgetResetSeconds: Int?,
    updateFrequency: UpdateFrequency,
    lastUpdateCheckAt: Long,
    updateChecking: Boolean,
    updateStatus: String?,
    availableUpdateVersion: String?,
    onAppThemeChange: (AppThemeMode) -> Unit,
    onQuickAmountsChange: (List<String>) -> Unit,
    onWidgetResetSecondsChange: (Int?) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onUpdateFrequencyChange: (UpdateFrequency) -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenUpdate: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val githubUrl = stringResource(R.string.github_url)
    val repoUrl = stringResource(R.string.repo_url)
    val releasesUrl = stringResource(R.string.releases_url)
    var showQuickEditor by remember { mutableStateOf(false) }
    var showCustomResetDialog by remember { mutableStateOf(false) }
    var guideExpanded by remember { mutableStateOf(false) }
    val isDark = when (appTheme) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val lastCheckedText = remember(lastUpdateCheckAt, updateStatus, availableUpdateVersion) {
        when {
            !updateStatus.isNullOrBlank() -> updateStatus
            lastUpdateCheckAt > 0L -> {
                val mins = ((System.currentTimeMillis() - lastUpdateCheckAt).coerceAtLeast(0L) / 60_000L)
                when {
                    mins < 1L -> "Checked just now"
                    mins < 60L -> "Checked ${mins}m ago"
                    mins < 1_440L -> "Checked ${mins / 60L}h ago"
                    else -> "Checked ${mins / 1_440L}d ago"
                }
            }
            else -> "Up to date"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // App Identity Hero Card
            SettingsCard(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
                verticalSpacing = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(BrandTealDeep)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(18.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.logo_mark),
                            contentDescription = "QR Wallet logo",
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "QR Wallet",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Offline-first personal QR manager",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroBadgePill(
                        label = "v${BuildConfig.VERSION_NAME}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    HeroBadgePill(
                        label = "100% Offline",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    HeroBadgePill(
                        label = "Zero Ads",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // APPEARANCE
            SettingsSectionLabel("Appearance")
            SettingsCard {
                SettingsRowHeader(
                    iconRes = R.drawable.ic_palette,
                    title = "App theme",
                    subtitle = "Choose how QR Wallet adapts to your screen",
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                AlignedPillSelector(
                    items = AppThemeMode.entries,
                    selected = appTheme,
                    label = { it.label },
                    onSelect = onAppThemeChange
                )
            }

            // PAYMENTS & WIDGETS
            SettingsSectionLabel("Payments & Widgets")
            SettingsCard {
                SettingsRowHeader(
                    iconRes = R.drawable.ic_rupee,
                    title = "Quick amounts",
                    subtitle = "Presets for dynamic UPI & widget popups",
                    iconBg = AmberAccent.copy(alpha = 0.22f),
                    iconTint = if (isDark) AmberAccent else AmberOnAccent,
                    trailing = {
                        FilledTonalButton(
                            onClick = { showQuickEditor = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.Edit, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Edit", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickAmounts.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showQuickEditor = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "₹$preset",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            SettingsCard {
                val isCustomReset = widgetResetSeconds != null &&
                    widgetResetSeconds !in WalletState.PRESET_RESET_SECONDS
                SettingsRowHeader(
                    iconRes = R.drawable.ic_schedule,
                    title = "Widget auto-reset",
                    subtitle = "Default timer: ${WalletState.formatResetDuration(widgetResetSeconds)}",
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    trailing = {
                        FilledTonalButton(
                            onClick = { showCustomResetDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.Edit, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Custom", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val options: List<Pair<Int?, String>> = listOf(
                            null to "Off",
                            60 to "1m",
                            180 to "3m",
                            300 to "5m"
                        )
                        options.forEach { (sec, label) ->
                            val selected = widgetResetSeconds == sec
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onWidgetResetSecondsChange(sec) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (isCustomReset) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showCustomResetDialog = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = WalletState.formatResetDuration(widgetResetSeconds),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = "Synced with the widget's Set ₹ Amount popup (5s–60m custom range).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // DATA & PRIVACY
            SettingsSectionLabel("Data & Privacy")
            SettingsCard {
                SettingsRowHeader(
                    iconRes = R.drawable.ic_lock,
                    title = "Backup & restore",
                    subtitle = "Export plain or AES-256 encrypted local JSON",
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onExportBackup,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_save_alt), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onImportBackup,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_restore), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import", maxLines = 1)
                    }
                }
            }

            // UPDATES
            SettingsSectionLabel("Updates")
            SettingsCard {
                SettingsRowHeader(
                    iconRes = R.drawable.ic_update,
                    title = "App updates",
                    subtitle = "v${BuildConfig.VERSION_NAME} · $lastCheckedText",
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    subtitleColor = if (availableUpdateVersion != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                AlignedPillSelector(
                    items = UpdateFrequency.entries,
                    selected = updateFrequency,
                    label = { if (it == UpdateFrequency.MANUAL) "Manual" else it.label },
                    onSelect = onUpdateFrequencyChange
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onCheckUpdates,
                        enabled = !updateChecking,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        if (updateChecking) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Checking…", maxLines = 1)
                        } else {
                            Icon(painterResource(R.drawable.ic_update), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check now", maxLines = 1)
                        }
                    }
                    if (availableUpdateVersion != null) {
                        Button(
                            onClick = onOpenUpdate,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberAccent,
                                contentColor = AmberOnAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text("Get v$availableUpdateVersion", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            // GUIDE & TIPS
            SettingsSectionLabel("Guide & Tips")
            SettingsCard(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { guideExpanded = !guideExpanded }
            ) {
                SettingsRowHeader(
                    iconRes = R.drawable.ic_help,
                    title = "How to use",
                    subtitle = "6 steps · Create, scan, widgets & Recycle Bin",
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    trailing = {
                        Icon(
                            imageVector = if (guideExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (guideExpanded) "Collapse guide" else "Expand guide",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                AnimatedVisibility(
                    visible = guideExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        StepRow(
                            number = "1",
                            title = "Choose For, theme & icon",
                            body = "Tap New QR, pick For (UPI, Social with 11 platforms, Wi-Fi, Contact, Email, Phone, Location, Link, Text, or Image QR), customize colors/patterns, and add a crisp preset, emoji, UPI app logo, or cropped image."
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        StepRow(
                            number = "2",
                            title = "Built-in offline QR scanner",
                            body = "Tap the scanner FAB or add the 1×1 QR Scanner widget to scan directly from camera or gallery. Results open in a preview sheet with quick actions."
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        StepRow(
                            number = "3",
                            title = "Dynamic UPI & countdown",
                            body = "Leave Amount empty when saving a UPI QR. On full screen or the widget, tap Set ₹ Amount for quick chips (${quickAmounts.joinToString(" / ")}) and a circular auto-reset ring (default 3m)."
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        StepRow(
                            number = "4",
                            title = "Multi-QR home-screen widgets",
                            body = "Pick up to 3 QRs in Multi mode when placing a widget. Use the ‹ › controls to switch QRs right from your home screen."
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        StepRow(
                            number = "5",
                            title = "Save or share Image QR",
                            body = "Pick a photo or capture one (no CAMERA permission needed), crop it square, and store it on a white plate. Export any QR as PNG to Pictures/QR Wallet."
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        StepRow(
                            number = "6",
                            title = "Delete, undo & Recycle Bin",
                            body = "Swipe left or use Delete. Tap Undo immediately, or open the Recycle Bin to restore selected QRs, empty the bin, or adjust auto-delete retention."
                        )
                    }
                }
            }

            SettingsCard {
                SettingsRowHeader(
                    iconRes = R.drawable.ic_flash,
                    title = "Pro tips",
                    subtitle = "Quick tricks for faster scanning",
                    iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    iconTint = MaterialTheme.colorScheme.primary
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    TipBullet("Full-screen mode automatically maximizes brightness for instant scans.")
                    TipBullet("Contrast guard keeps custom QR colors scannable (≥ 4.5:1).")
                    TipBullet("Everything stays offline on your device — no account or cloud required.")
                }
            }

            // DEVELOPER SPOTLIGHT
            SettingsSectionLabel("Developer")
            DeveloperShowcaseCard(
                githubUrl = githubUrl,
                repoUrl = repoUrl,
                releasesUrl = releasesUrl,
                onOpenUrl = ::openUrl
            )

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showQuickEditor) {
        QuickAmountsDialog(
            current = quickAmounts,
            onSave = { updated ->
                showQuickEditor = false
                onQuickAmountsChange(updated)
            },
            onDismiss = { showQuickEditor = false }
        )
    }

    if (showCustomResetDialog) {
        CustomResetTimerDialog(
            currentSeconds = widgetResetSeconds,
            onSave = { seconds ->
                showCustomResetDialog = false
                onWidgetResetSecondsChange(seconds)
            },
            onDismiss = { showCustomResetDialog = false }
        )
    }
}

@Composable
internal fun CustomResetTimerDialog(
    currentSeconds: Int?,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var useMinutes by remember(currentSeconds) {
        mutableStateOf((currentSeconds ?: 0) >= 60 && (currentSeconds ?: 0) % 60 == 0)
    }
    var valueText by remember(currentSeconds) {
        val initial = currentSeconds ?: 180
        mutableStateOf((if (initial >= 60 && initial % 60 == 0) initial / 60 else initial).toString())
    }
    var inputErr by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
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
                        onSave(totalSec)
                    }
                }
            ) { Text("Set timer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp)
    )
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    verticalSpacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            content = content
        )
    }
}

@Composable
private fun SettingsRowHeader(
    iconRes: Int,
    title: String,
    subtitle: String,
    iconBg: Color,
    iconTint: Color,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun <T> AlignedPillSelector(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEach { item ->
                val isSelected = item == selected
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(item) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label(item),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBadgePill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier.height(28.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeveloperShowcaseCard(
    githubUrl: String,
    repoUrl: String,
    releasesUrl: String,
    onOpenUrl: (String) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val accentBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.06f),
                        Color.Transparent
                    )
                ),
                shape
            )
            .border(1.25.dp, accentBrush, shape)
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(BrandTealDeep)
                            .border(1.5.dp, accentBrush, RoundedCornerShape(17.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "D3",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_code),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "D3X4",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Creator",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Open-source Android · Minimal & offline-first",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Primary Developer Profile Button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BrandTealDeep,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenUrl(githubUrl) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_github),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "GitHub Profile",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "github.com/D3X4",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_open_in_new),
                        contentDescription = "Open GitHub Profile",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Secondary Project Links (equal-width aligned pills)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DeveloperLinkPill(
                    iconRes = R.drawable.ic_code,
                    label = "Source Code",
                    onClick = { onOpenUrl(repoUrl) },
                    modifier = Modifier.weight(1f)
                )
                DeveloperLinkPill(
                    iconRes = R.drawable.ic_update,
                    label = "Releases",
                    onClick = { onOpenUrl(releasesUrl) },
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Crafted with Kotlin, Jetpack Compose & Material 3",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DeveloperLinkPill(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TipBullet(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StepRow(number: String, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
