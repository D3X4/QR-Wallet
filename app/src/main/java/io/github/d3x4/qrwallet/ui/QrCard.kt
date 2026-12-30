package io.github.d3x4.qrwallet.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.QrEcLevel
import io.github.d3x4.qrwallet.data.QrEyeStyle
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrIconKind
import io.github.d3x4.qrwallet.data.QrIconSize
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.QrPatternStyle
import io.github.d3x4.qrwallet.data.QrTheme
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.SocialPlatform
import io.github.d3x4.qrwallet.qr.ImageStore
import io.github.d3x4.qrwallet.qr.QrGenerator
import io.github.d3x4.qrwallet.qr.QrRenderResult
import io.github.d3x4.qrwallet.ui.theme.AmberAccent
import io.github.d3x4.qrwallet.ui.theme.AmberOnAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun QrPreviewBox(
    payload: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    theme: QrTheme = QrTheme.CLASSIC,
    customFgArgb: Int? = null,
    customBgArgb: Int? = null,
    customEyeArgb: Int? = null,
    patternStyle: QrPatternStyle = QrPatternStyle.SQUARE,
    eyeStyle: QrEyeStyle = QrEyeStyle.SQUARE,
    icon: QrIcon = QrIcon.NONE,
    iconSize: QrIconSize = QrIconSize.MEDIUM,
    ecLevel: QrEcLevel = QrEcLevel.AUTO,
    imagePath: String? = null,
    targetPx: Int = 360,
    quietZoneModules: Int = 3,
    onIconDropped: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val isImage = !imagePath.isNullOrBlank() || payload.startsWith("image://")
    val hasIcon = !isImage && icon.isActive
    val effectiveFg = customFgArgb ?: theme.fgArgb
    val effectiveBg = customBgArgb ?: theme.bgArgb
    var loaded by remember(
        payload, theme, effectiveFg, effectiveBg, customEyeArgb, patternStyle, eyeStyle,
        icon, iconSize, ecLevel, imagePath, targetPx, quietZoneModules
    ) {
        mutableStateOf(false)
    }
    val renderResult by produceState(
        initialValue = QrRenderResult(null),
        payload,
        theme,
        effectiveFg,
        effectiveBg,
        customEyeArgb,
        patternStyle,
        eyeStyle,
        icon,
        iconSize,
        ecLevel,
        imagePath,
        targetPx,
        quietZoneModules
    ) {
        value = if (isImage) {
            QrRenderResult(ImageStore.loadSavedBitmap(imagePath, targetPx), iconDropped = false)
        } else {
            withContext(Dispatchers.Default) {
                QrGenerator.render(
                    context = context,
                    payload = payload,
                    targetSizePx = targetPx,
                    quietZoneModules = quietZoneModules,
                    fgColor = effectiveFg,
                    bgColor = effectiveBg,
                    eyeColor = customEyeArgb,
                    patternStyle = patternStyle,
                    eyeStyle = eyeStyle,
                    icon = icon,
                    iconSize = iconSize,
                    ecLevelOverride = ecLevel
                )
            }
        }
        loaded = true
    }

    LaunchedEffect(renderResult.iconDropped) {
        onIconDropped?.invoke(renderResult.iconDropped)
    }

    val plateBg = if (isImage) Color.White else Color(effectiveBg)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(plateBg)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        val bmp = renderResult.bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                // Use Medium filtering when a smooth anti-aliased icon is drawn inside the >=720px QR
                filterQuality = if (isImage || hasIcon) FilterQuality.Medium else FilterQuality.None
            )
        } else if (loaded && isImage) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    painter = painterResource(R.drawable.ic_image),
                    contentDescription = "Image missing",
                    tint = Color.DarkGray,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Image missing",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.DarkGray
                )
            }
        }
    }
}

@Composable
fun QrTypeIcon(
    type: QrType,
    modifier: Modifier = Modifier,
    socialPlatform: SocialPlatform? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    if (type == QrType.SOCIAL && socialPlatform != null) {
        val resId = QrGenerator.presetDrawableRes(socialPlatform.iconKey) ?: R.drawable.ic_social
        Icon(painterResource(resId), socialPlatform.label, modifier, tint)
        return
    }
    when (type) {
        QrType.UPI -> Icon(painterResource(R.drawable.ic_upi_arrows), type.label, modifier, tint)
        QrType.WIFI -> Icon(painterResource(R.drawable.ic_wifi), type.label, modifier, tint)
        QrType.SOCIAL -> Icon(painterResource(R.drawable.ic_social), type.label, modifier, tint)
        QrType.CONTACT -> Icon(Icons.Default.Person, type.label, modifier, tint)
        QrType.EMAIL -> Icon(painterResource(R.drawable.ic_email), type.label, modifier, tint)
        QrType.PHONE -> Icon(painterResource(R.drawable.ic_phone), type.label, modifier, tint)
        QrType.LOCATION -> Icon(Icons.Default.Place, type.label, modifier, tint)
        QrType.LINK -> Icon(painterResource(R.drawable.ic_link), type.label, modifier, tint)
        QrType.TEXT -> Icon(painterResource(R.drawable.ic_text), type.label, modifier, tint)
        QrType.IMAGE -> Icon(painterResource(R.drawable.ic_image), type.label, modifier, tint)
    }
}

@Composable
private fun SmallIconBadge(icon: QrIcon) {
    when (icon.kind) {
        QrIconKind.PRESET -> QrGenerator.presetDrawableRes(icon.value)?.let { resId ->
            val tint = if (QrGenerator.isColorBrandIcon(icon.value)) Color.Unspecified else MaterialTheme.colorScheme.primary
            Icon(painterResource(resId), null, Modifier.size(14.dp), tint = tint)
        }
        QrIconKind.EMOJI -> Text(icon.value, style = MaterialTheme.typography.labelSmall)
        QrIconKind.IMAGE -> {
            val bmp by produceState<Bitmap?>(null, icon.value) {
                value = ImageStore.loadSavedBitmap(icon.value, 64)
            }
            bmp?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(14.dp).clip(RoundedCornerShape(4.dp))
                )
            }
        }
        QrIconKind.NONE -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QrCard(
    item: QrItem,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onPinWidget: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // 1) Clean QR plate in its own background color with nothing drawn on top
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
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                targetPx = 320,
                quietZoneModules = 2
            )
            Spacer(Modifier.height(10.dp))
            // 2) Name row: single line with ellipsis + overflow menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More actions",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (item.isFavorite) "Remove favorite" else "Add to favorites") },
                            leadingIcon = {
                                if (item.isFavorite) {
                                    Icon(Icons.Default.Star, null, Modifier.size(18.dp), tint = AmberAccent)
                                } else {
                                    Icon(painterResource(R.drawable.ic_star_outline), null, Modifier.size(18.dp))
                                }
                            },
                            onClick = { menuOpen = false; onToggleFavorite() }
                        )
                        if (item.isImageQr) {
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onRename() }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Edit") },
                                leadingIcon = { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onEdit() }
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicate") },
                                leadingIcon = {
                                    Icon(painterResource(R.drawable.ic_copy), null, Modifier.size(18.dp))
                                },
                                onClick = { menuOpen = false; onDuplicate() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Share PNG") },
                            leadingIcon = { Icon(Icons.Default.Share, null, Modifier.size(18.dp)) },
                            onClick = { menuOpen = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text("Save to gallery") },
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_save_alt), null, Modifier.size(18.dp))
                            },
                            onClick = { menuOpen = false; onSave() }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to home screen") },
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_widgets), null, Modifier.size(18.dp))
                            },
                            onClick = { menuOpen = false; onPinWidget() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Delete,
                                    null,
                                    Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = { menuOpen = false; onDelete() }
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            // 3) Info row (FlowRow wraps gracefully at 1.3x font scale & 320 dp width)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        if (item.type == QrType.UPI) {
                            Icon(
                                painter = painterResource(R.drawable.ic_upi_logo),
                                contentDescription = "UPI",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(34.dp).height(9.5.dp).padding(vertical = 0.dp)
                            )
                        } else {
                            QrTypeIcon(
                                type = item.type,
                                socialPlatform = item.socialPlatform,
                                modifier = Modifier.size(12.dp),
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
                    }
                }
                if (item.isFavorite) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Favorite",
                        tint = AmberAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                if (item.isImageQr && item.icon.isActive) {
                    SmallIconBadge(item.icon)
                }
                if (item.isDynamicUpi) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AmberAccent
                    ) {
                        Text(
                            text = "Dynamic",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AmberOnAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
