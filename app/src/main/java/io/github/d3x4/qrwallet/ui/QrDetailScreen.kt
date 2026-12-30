package io.github.d3x4.qrwallet.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.MetaKeys
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.WalletState
import io.github.d3x4.qrwallet.data.WifiHelper
import io.github.d3x4.qrwallet.ui.theme.AmberAccent
import io.github.d3x4.qrwallet.ui.theme.AmberOnAccent

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrDetailScreen(
    item: QrItem,
    tempAmount: String?,
    quickAmounts: List<String>,
    snackbarHost: @Composable () -> Unit,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: (String) -> Unit,
    onSavePng: (String, Int) -> Unit,
    onPinWidget: () -> Unit,
    onDelete: () -> Unit,
    onMessage: (String) -> Unit,
    onTempAmountChange: (String?) -> Unit,
    onSaveTempAmount: (String) -> Unit,
    onQuickAmountsChange: (List<String>) -> Unit
) {
    val context = LocalContext.current
    var showAmountSheet by remember { mutableStateOf(false) }
    var iconDropped by remember { mutableStateOf(false) }

    // One subtle pulse on the Set Amount CTA when opening a dynamic UPI item
    val pulseScale = remember { Animatable(1f) }
    LaunchedEffect(item.id) {
        if (item.isDynamicUpi && tempAmount.isNullOrBlank()) {
            pulseScale.animateTo(1.04f, animationSpec = tween(260))
            pulseScale.animateTo(1f, animationSpec = tween(260))
        }
    }

    // Boost screen brightness to maximum while displaying the QR code for reliable scanning
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        val previous = window?.attributes?.screenBrightness ?: -1f
        window?.let {
            val lp = it.attributes
            lp.screenBrightness = 1.0f
            it.attributes = lp
        }
        onDispose {
            window?.let {
                val lp = it.attributes
                lp.screenBrightness = previous
                it.attributes = lp
            }
        }
    }

    val effectivePayload = remember(item, tempAmount) {
        if (item.isDynamicUpi && !tempAmount.isNullOrBlank()) {
            PayloadBuilder.buildUpiWithAmount(item, tempAmount)
        } else {
            item.payload
        }
    }

    Scaffold(
        snackbarHost = snackbarHost,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = item.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.displayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite) {
                        if (item.isFavorite) {
                            Icon(Icons.Default.Star, "Remove favorite", tint = AmberAccent)
                        } else {
                            Icon(painterResource(R.drawable.ic_star_outline), "Add to favorites")
                        }
                    }
                    if (item.isImageQr) {
                        IconButton(onClick = onRename) {
                            Icon(Icons.Default.Edit, "Rename")
                        }
                    } else {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, "Edit")
                        }
                        IconButton(onClick = onDuplicate) {
                            Icon(painterResource(R.drawable.ic_copy), "Duplicate")
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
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
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (item.isDynamicUpi && !tempAmount.isNullOrBlank()) {
                Text(
                    text = "₹ $tempAmount",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = { showAmountSheet = true }) {
                        Text("Change")
                    }
                    OutlinedButton(onClick = { onTempAmountChange(null) }) {
                        Text("Clear")
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    QrPreviewBox(
                        payload = effectivePayload,
                        contentDescription = item.name,
                        theme = item.theme,
                        customFgArgb = item.customFgArgb,
                        customBgArgb = item.customBgArgb,
                        customEyeArgb = item.customEyeArgb,
                        patternStyle = item.patternStyle,
                        eyeStyle = item.eyeStyle,
                        icon = if (item.isImageQr) QrIcon.NONE else item.icon,
                        iconSize = item.iconSize,
                        ecLevel = item.ecLevel,
                        imagePath = item.imagePath,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        targetPx = 900,
                        quietZoneModules = 4,
                        onIconDropped = { iconDropped = it }
                    )
                }
            }

            if (iconDropped && !item.isImageQr && item.icon.isActive) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Icon too large for this much content",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(16.dp))

            if (item.isSignedUpi) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Amount can't be changed on a signed merchant QR.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
            } else if (item.isDynamicUpi) {
                if (tempAmount.isNullOrBlank()) {
                    // R8: Highlighted amber "SET AMOUNT" button (>10:1 contrast in light & dark)
                    Button(
                        onClick = { showAmountSheet = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberAccent,
                            contentColor = AmberOnAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .scale(pulseScale.value)
                    ) {
                        Text(
                            text = "₹  Set amount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                } else {
                    TextButton(onClick = { onSaveTempAmount(tempAmount) }) {
                        Text("Save with amount (₹ $tempAmount)")
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            if (!item.isImageQr) {
                val clipboard = LocalClipboardManager.current
                var copied by remember(effectivePayload) { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (copied) "Copied to clipboard" else effectivePayload,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(effectivePayload))
                                copied = true
                            }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_copy),
                                contentDescription = "Copy payload",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            } else {
                Text(
                    text = "Static image QR · Displayed on white plate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
            }

            if (item.type == QrType.WIFI) {
                Button(
                    onClick = {
                        val msg = WifiHelper.saveToAndroidWifi(
                            context = context,
                            ssid = item.meta[MetaKeys.WIFI_SSID].orEmpty(),
                            password = item.meta[MetaKeys.WIFI_PASSWORD].orEmpty(),
                            security = item.meta[MetaKeys.WIFI_SECURITY].orEmpty(),
                            hidden = item.meta[MetaKeys.WIFI_HIDDEN] == "true"
                        )
                        onMessage(msg)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(painterResource(R.drawable.ic_wifi), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save to Android Wi-Fi")
                }
                Spacer(Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onShare(effectivePayload) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
                FilledTonalButton(
                    onClick = { onSavePng(effectivePayload, 1024) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painterResource(R.drawable.ic_save_alt), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save PNG")
                }
            }

            if (!item.isImageQr) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { onSavePng(effectivePayload, 2048) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(painterResource(R.drawable.ic_save_alt), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save HD PNG (2048 px)")
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onPinWidget,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(painterResource(R.drawable.ic_widgets), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add to home screen")
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Screen brightness boosted while viewing",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showAmountSheet) {
        DynamicUpiAmountSheet(
            item = item,
            quickAmounts = quickAmounts,
            initialAmount = tempAmount.orEmpty(),
            onQuickAmountsChange = onQuickAmountsChange,
            onDismiss = { showAmountSheet = false },
            onShow = { amt ->
                showAmountSheet = false
                onTempAmountChange(amt)
            },
            onSave = { amt ->
                showAmountSheet = false
                onSaveTempAmount(amt)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicUpiAmountSheet(
    item: QrItem,
    quickAmounts: List<String> = WalletState.DEFAULT_QUICK_AMOUNTS,
    initialAmount: String = "",
    onQuickAmountsChange: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    onShow: (String?) -> Unit,
    onSave: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amount by remember { mutableStateOf(initialAmount) }
    var error by remember { mutableStateOf<String?>(null) }
    var showQuickEditor by remember { mutableStateOf(false) }

    val livePayload = remember(item, amount) {
        val clean = amount.trim()
        if (clean.isNotEmpty() && PayloadBuilder.validateAmount(clean, required = true) == null) {
            PayloadBuilder.buildUpiWithAmount(item, clean)
        } else {
            item.payload
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                QrPreviewBox(
                    payload = livePayload,
                    contentDescription = item.name,
                    theme = item.theme,
                    customFgArgb = item.customFgArgb,
                    customBgArgb = item.customBgArgb,
                    customEyeArgb = item.customEyeArgb,
                    patternStyle = item.patternStyle,
                    eyeStyle = item.eyeStyle,
                    icon = item.icon,
                    iconSize = item.iconSize,
                    ecLevel = item.ecLevel,
                    modifier = Modifier.size(84.dp),
                    targetPx = 240,
                    quietZoneModules = 2
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    item.meta[MetaKeys.UPI_ID]?.takeIf { it.isNotBlank() }?.let { id ->
                        Text(
                            text = id,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Amount (INR)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = {
                        amount = it
                        error = null
                    },
                    placeholder = {
                        Text(
                            text = "0.00 (leave empty to ask later)",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    },
                    prefix = { Text("₹ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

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

            // Single-line pill presets avoid wrapping/clipping on narrow screens or 1.3x font scale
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
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable {
                                amount = preset
                                error = null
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
                onClick = {
                    val err = PayloadBuilder.validateAmount(amount, required = true)
                    if (err != null) error = err else onShow(amount.trim())
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberAccent,
                    contentColor = AmberOnAccent
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Show QR", fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { onShow(null) }) {
                    Text("Show without amount")
                }
                TextButton(
                    onClick = {
                        val err = PayloadBuilder.validateAmount(amount, required = true)
                        if (err != null) error = err else onSave(amount.trim())
                    }
                ) {
                    Text("Save with amount")
                }
            }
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
}
