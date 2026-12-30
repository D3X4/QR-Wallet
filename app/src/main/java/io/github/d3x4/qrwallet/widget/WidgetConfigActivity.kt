package io.github.d3x4.qrwallet.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.MainActivity
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.AppThemeMode
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.WalletRepository
import io.github.d3x4.qrwallet.ui.QrPreviewBox
import io.github.d3x4.qrwallet.ui.QrTypeIcon
import io.github.d3x4.qrwallet.ui.theme.AmberAccent
import io.github.d3x4.qrwallet.ui.theme.AmberOnAccent
import io.github.d3x4.qrwallet.ui.theme.BrandTealDeep
import io.github.d3x4.qrwallet.ui.theme.QrWalletTheme
import kotlinx.coroutines.launch

private const val MAX_WIDGET_QRS = 3

class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val repo = WalletRepository(applicationContext)

        setContent {
            val loadedState by repo.stateFlow.collectAsState(initial = null)
            val state = loadedState
            val scope = rememberCoroutineScope()
            var query by remember { mutableStateOf("") }
            var multiMode by remember { mutableStateOf(false) }
            var selectedIds by remember { mutableStateOf<List<String>>(emptyList()) }

            QrWalletTheme(mode = state?.appTheme ?: AppThemeMode.SYSTEM) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        if (multiMode) "Select QRs (${selectedIds.size}/$MAX_WIDGET_QRS)" else "Choose QR for widget",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (multiMode) {
                                            "Pick 2–3 QRs to switch with ‹ › controls"
                                        } else {
                                            "Tap a card to pin it to your home screen"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.Default.Close, contentDescription = "Cancel")
                                }
                            },
                            actions = {
                                if ((state?.items?.size ?: 0) > 1) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (multiMode) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            AmberAccent
                                        },
                                        border = if (multiMode) null else BorderStroke(
                                            1.dp,
                                            AmberOnAccent.copy(alpha = 0.2f)
                                        ),
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable {
                                                multiMode = !multiMode
                                                if (!multiMode) selectedIds = emptyList()
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (multiMode) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            } else {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_widgets),
                                                    contentDescription = null,
                                                    tint = AmberOnAccent,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            Text(
                                                text = "Multi",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (multiMode) MaterialTheme.colorScheme.onPrimary else AmberOnAccent
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (multiMode && selectedIds.isNotEmpty()) {
                            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { selectedIds = emptyList() }) {
                                        Text("Clear")
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                QrWidgetUpdater.bindQrsToWidget(
                                                    applicationContext,
                                                    appWidgetId,
                                                    selectedIds
                                                )
                                                val result = Intent().putExtra(
                                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                    appWidgetId
                                                )
                                                setResult(Activity.RESULT_OK, result)
                                                finish()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Pin ${selectedIds.size} QR${if (selectedIds.size == 1) "" else "s"}")
                                    }
                                }
                            }
                        }
                    }
                ) { padding ->
                    if (state == null) return@Scaffold
                    if (state.items.isEmpty()) {
                        EmptyWidgetPicker(
                            modifier = Modifier.fillMaxSize().padding(padding),
                            onOpenApp = {
                                startActivity(Intent(this, MainActivity::class.java))
                                finish()
                            }
                        )
                    } else {
                        val trimmed = query.trim()
                        val filtered = if (trimmed.isEmpty()) {
                            state.items
                        } else {
                            state.items.filter {
                                it.name.contains(trimmed, ignoreCase = true) ||
                                    it.displayLabel.contains(trimmed, ignoreCase = true)
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(padding),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (state.items.size > 4) {
                                item(key = "widget_search") {
                                    OutlinedTextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        placeholder = {
                                            Text(
                                                "Search saved QR codes",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Default.Search, null) },
                                        trailingIcon = {
                                            if (query.isNotEmpty()) {
                                                IconButton(onClick = { query = "" }) {
                                                    Icon(Icons.Default.Clear, "Clear")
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
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                                    )
                                }
                            }
                            items(filtered, key = { it.id }) { item ->
                                val isSelected = item.id in selectedIds
                                val canSelectMore = selectedIds.size < MAX_WIDGET_QRS
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (multiMode) {
                                                selectedIds = when {
                                                    isSelected -> selectedIds - item.id
                                                    canSelectMore -> selectedIds + item.id
                                                    else -> selectedIds
                                                }
                                            } else {
                                                scope.launch {
                                                    QrWidgetUpdater.bindQrToWidget(
                                                        applicationContext,
                                                        appWidgetId,
                                                        item.id
                                                    )
                                                    val result = Intent().putExtra(
                                                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                        appWidgetId
                                                    )
                                                    setResult(Activity.RESULT_OK, result)
                                                    finish()
                                                }
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (multiMode) {
                                            val order = selectedIds.indexOf(item.id)
                                            if (order >= 0) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .padding(horizontal = 8.dp)
                                                        .size(24.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = "${order + 1}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimary
                                                        )
                                                    }
                                                }
                                            } else {
                                                Checkbox(
                                                    checked = false,
                                                    enabled = canSelectMore,
                                                    onCheckedChange = {
                                                        if (canSelectMore) selectedIds = selectedIds + item.id
                                                    }
                                                )
                                            }
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        QrPreviewBox(
                                            payload = item.payload,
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
                                            modifier = Modifier.size(64.dp),
                                            targetPx = 192,
                                            quietZoneModules = 2
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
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
                                                if (item.isDynamicUpi) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = AmberAccent
                                                    ) {
                                                        Text(
                                                            text = "Dynamic",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = AmberOnAccent,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Icon(
                                            painter = painterResource(R.drawable.ic_widgets),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                            modifier = Modifier.size(20.dp)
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
}

@Composable
private fun EmptyWidgetPicker(
    modifier: Modifier = Modifier,
    onOpenApp: () -> Unit
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(BrandTealDeep)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    RoundedCornerShape(18.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.logo_mark),
                contentDescription = null,
                modifier = Modifier.size(42.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No saved QRs yet",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Create a QR code in QR Wallet first, then pin it here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onOpenApp) {
            Text("Open QR Wallet")
        }
    }
}
