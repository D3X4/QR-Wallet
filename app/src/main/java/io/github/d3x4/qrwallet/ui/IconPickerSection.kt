package io.github.d3x4.qrwallet.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrIconKind
import io.github.d3x4.qrwallet.qr.ImageStore
import io.github.d3x4.qrwallet.qr.QrGenerator
import kotlinx.coroutines.launch
import java.text.BreakIterator

private enum class IconPickerTab { NONE, PRESET, EMOJI, IMAGE }

private fun kindToTab(kind: QrIconKind): IconPickerTab = when (kind) {
    QrIconKind.NONE -> IconPickerTab.NONE
    QrIconKind.PRESET -> IconPickerTab.PRESET
    QrIconKind.EMOJI -> IconPickerTab.EMOJI
    QrIconKind.IMAGE -> IconPickerTab.IMAGE
}

/** Extracts the first full Unicode grapheme cluster (supports ZWJ, skin tones, and flags). */
private fun firstGrapheme(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val bi = BreakIterator.getCharacterInstance()
    bi.setText(trimmed)
    val end = bi.next()
    return if (end == BreakIterator.DONE) trimmed else trimmed.substring(0, end)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPickerSection(
    icon: QrIcon,
    ownerId: String,
    syncKey: Any = ownerId,
    onIconChange: (QrIcon) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(kindToTab(icon.kind)) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    var showCustomEmojiDialog by remember { mutableStateOf(false) }
    var customEmojiText by remember { mutableStateOf("") }

    // Resync open tab only when the owning QR type/platform changes externally
    LaunchedEffect(syncKey) {
        activeTab = kindToTab(icon.kind)
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch { cropSource = ImageStore.decodeOriented(context, uri) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = activeTab == IconPickerTab.NONE,
                onClick = {
                    activeTab = IconPickerTab.NONE
                    onIconChange(QrIcon.NONE)
                },
                label = { Text("None") }
            )
            FilterChip(
                selected = activeTab == IconPickerTab.PRESET,
                onClick = { activeTab = IconPickerTab.PRESET },
                label = { Text("Preset") }
            )
            FilterChip(
                selected = activeTab == IconPickerTab.EMOJI,
                onClick = { activeTab = IconPickerTab.EMOJI },
                label = { Text("Emoji") }
            )
            FilterChip(
                selected = activeTab == IconPickerTab.IMAGE,
                onClick = { activeTab = IconPickerTab.IMAGE },
                label = { Text("Image") }
            )
        }

        // Render nothing below when "None" is selected
        when (activeTab) {
            IconPickerTab.NONE -> Unit

            IconPickerTab.PRESET -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QrIcon.PRESET_KEYS.forEach { key ->
                    val selected = icon.kind == QrIconKind.PRESET && icon.value == key
                    val resId = QrGenerator.presetDrawableRes(key) ?: return@forEach
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onIconChange(QrIcon(QrIconKind.PRESET, key)) },
                        contentAlignment = Alignment.Center
                    ) {
                        val isBrandColor = QrGenerator.isColorBrandIcon(key)
                        Icon(
                            painter = painterResource(resId),
                            contentDescription = key,
                            tint = when {
                                isBrandColor -> Color.Unspecified
                                selected -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(if (isBrandColor) 26.dp else 22.dp)
                        )
                    }
                }
            }

            IconPickerTab.EMOJI -> {
                val customSelected = icon.kind == QrIconKind.EMOJI &&
                    icon.value.isNotBlank() &&
                    icon.value !in QrIcon.EMOJI_PRESETS
                val displayedEmojis = if (customSelected) {
                    listOf(icon.value) + QrIcon.EMOJI_PRESETS
                } else {
                    QrIcon.EMOJI_PRESETS
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    displayedEmojis.forEach { emoji ->
                        val selected = icon.kind == QrIconKind.EMOJI && icon.value == emoji
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onIconChange(QrIcon(QrIconKind.EMOJI, emoji)) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emoji, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            customEmojiText = if (customSelected) icon.value else ""
                            showCustomEmojiDialog = true
                        },
                        leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) },
                        label = { Text("More") }
                    )
                }
            }

            IconPickerTab.IMAGE -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val thumb by produceState<Bitmap?>(initialValue = null, icon) {
                    value = if (icon.kind == QrIconKind.IMAGE) {
                        ImageStore.loadSavedBitmap(icon.value, 128)
                    } else null
                }
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = "Selected icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    )
                }
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Text(if (icon.kind == QrIconKind.IMAGE) "Replace image" else "Pick image")
                }
                if (icon.kind == QrIconKind.IMAGE) {
                    TextButton(
                        onClick = {
                            activeTab = IconPickerTab.NONE
                            onIconChange(QrIcon.NONE)
                        }
                    ) { Text("Remove") }
                }
            }
        }
    }

    if (showCustomEmojiDialog) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
        AlertDialog(
            onDismissRequest = { showCustomEmojiDialog = false },
            title = { Text("Pick any emoji") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Open your keyboard's emoji picker and type any emoji.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customEmojiText,
                        onValueChange = { raw ->
                            customEmojiText = if (raw.isEmpty()) "" else firstGrapheme(raw)
                        },
                        placeholder = {
                            Text(
                                "😊",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = firstGrapheme(customEmojiText)
                        if (chosen.isNotEmpty()) {
                            onIconChange(QrIcon(QrIconKind.EMOJI, chosen))
                            activeTab = IconPickerTab.EMOJI
                        }
                        showCustomEmojiDialog = false
                    },
                    enabled = customEmojiText.isNotBlank()
                ) { Text("Use emoji") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomEmojiDialog = false }) { Text("Cancel") }
            }
        )
    }

    cropSource?.let { src ->
        SquareCropDialog(
            bitmap = src,
            title = "Crop icon (square)",
            onConfirm = { crop ->
                cropSource = null
                scope.launch {
                    val saved = ImageStore.cropAndSavePng(
                        context = context,
                        src = src,
                        crop = crop,
                        subdir = "icons",
                        id = ownerId,
                        maxPx = ImageStore.MAX_ICON_PX
                    )
                    src.recycle()
                    if (saved != null) {
                        activeTab = IconPickerTab.IMAGE
                        onIconChange(QrIcon(QrIconKind.IMAGE, saved))
                    }
                }
            },
            onDismiss = {
                cropSource = null
                src.recycle()
            }
        )
    }
}
