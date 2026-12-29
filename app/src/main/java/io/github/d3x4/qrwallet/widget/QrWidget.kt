package io.github.d3x4.qrwallet.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.d3x4.qrwallet.MainActivity
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.MetaKeys
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.WalletRepository
import io.github.d3x4.qrwallet.qr.ImageStore
import io.github.d3x4.qrwallet.qr.QrGenerator

object QrWidgetKeys {
    val QR_ID = stringPreferencesKey("qr_id")
    val TEMP_AMOUNT = stringPreferencesKey("temp_amount")
    const val EXTRA_QR_ID = "extra_qr_id"
    const val EXTRA_QR_NAME = "extra_qr_name"
    const val EXTRA_UPI_ID = "extra_upi_id"
    const val EXTRA_AMOUNT = "extra_amount"
}

private val WidgetAmberBg = Color(0xFFFFC107)
private val WidgetAmberFg = Color(0xFF1F1400)
private val WidgetBrandTeal = Color(0xFF06303B)

class QrWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val items = WalletRepository(context).getState().items.associateBy { it.id }
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        provideContent {
            val prefs = currentState<Preferences>()
            val qrId = prefs[QrWidgetKeys.QR_ID]
            val item: QrItem? = qrId?.let { items[it] }
            val tempAmount = prefs[QrWidgetKeys.TEMP_AMOUNT]?.takeIf { it.isNotBlank() }
            val size = LocalSize.current

            val isWide = size.width >= 210.dp && size.width >= size.height * 1.38f && size.height >= 100.dp
            val showLabel = size.height >= 104.dp
            val showAmountBtn = item?.isDynamicUpi == true && size.height >= 120.dp &&
                appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID

            val qrSizeDp: Dp = if (isWide) {
                min(size.height - 20.dp, size.width * 0.44f).coerceAtLeast(64.dp)
            } else {
                val reserved = (if (showLabel) 46.dp else 18.dp) + (if (showAmountBtn) 32.dp else 0.dp)
                min(size.width - 20.dp, size.height - reserved).coerceAtLeast(64.dp)
            }
            val density = context.resources.displayMetrics.density
            // Stay <= 480 px to respect RemoteViews Binder transaction limits
            val targetPx = (qrSizeDp.value * density).toInt().coerceIn(180, 480)

            GlanceTheme {
                val effectiveAmount = if (item?.isDynamicUpi == true) tempAmount else null
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    if (item != null) {
                        data = Uri.parse("qrwallet://qr/${item.id}/$appWidgetId")
                        putExtra(QrWidgetKeys.EXTRA_QR_ID, item.id)
                        if (effectiveAmount != null) putExtra(QrWidgetKeys.EXTRA_AMOUNT, effectiveAmount)
                    } else {
                        data = Uri.parse("qrwallet://home")
                    }
                }

                // Concentric geometry: outer 24dp - 10dp padding = inner 14dp QR plate
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(24.dp)
                        .background(GlanceTheme.colors.widgetBackground)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (item == null) {
                        EmptyWidgetContent(
                            removed = !qrId.isNullOrBlank(),
                            openIntent = openIntent
                        )
                    } else {
                        val effectivePayload = if (item.isDynamicUpi && effectiveAmount != null) {
                            PayloadBuilder.buildUpiWithAmount(item, effectiveAmount)
                        } else {
                            item.payload
                        }
                        val themeBg = if (item.isImageQr) Color.White else Color(item.theme.bgArgb)
                        val bitmap = if (item.isImageQr) {
                            ImageStore.loadSavedBitmapSync(item.imagePath, targetPx)
                        } else {
                            QrGenerator.generate(
                                payload = effectivePayload,
                                targetSizePx = targetPx,
                                quietZoneModules = 3,
                                fgColor = item.theme.fgArgb,
                                bgColor = item.theme.bgArgb,
                                icon = if (item.isImageQr) QrIcon.NONE else item.icon,
                                context = context,
                                config = if (item.icon.isActive) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565,
                                useCache = false,
                                allowUpscale = false
                            )
                        }
                        val amountIntent = if (showAmountBtn) {
                            Intent(context, WidgetAmountActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                data = Uri.parse("qrwallet://widget-amount/$appWidgetId")
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                putExtra(QrWidgetKeys.EXTRA_QR_ID, item.id)
                                putExtra(QrWidgetKeys.EXTRA_QR_NAME, item.name)
                                putExtra(QrWidgetKeys.EXTRA_UPI_ID, item.meta[MetaKeys.UPI_ID].orEmpty())
                                if (effectiveAmount != null) {
                                    putExtra(QrWidgetKeys.EXTRA_AMOUNT, effectiveAmount)
                                }
                            }
                        } else null

                        val typeIconRes = widgetTypeIconRes(item)

                        if (isWide) {
                            Row(
                                modifier = GlanceModifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QrPlate(
                                    bitmap = bitmap,
                                    themeBg = themeBg,
                                    fgColor = Color(item.theme.fgArgb),
                                    contentDescription = item.name,
                                    openIntent = openIntent,
                                    modifier = GlanceModifier.size(qrSizeDp)
                                )
                                Spacer(GlanceModifier.width(12.dp))
                                Column(
                                    modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = GlanceModifier.fillMaxWidth()
                                            .clickable(actionStartActivity(openIntent))
                                    ) {
                                        Image(
                                            provider = ImageProvider(typeIconRes),
                                            contentDescription = null,
                                            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                                            modifier = GlanceModifier.size(14.dp)
                                        )
                                        Spacer(GlanceModifier.width(4.dp))
                                        Text(
                                            text = if (item.isDynamicUpi) "${item.displayLabel} · Dynamic" else item.displayLabel,
                                            maxLines = 1,
                                            style = TextStyle(
                                                color = GlanceTheme.colors.primary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        )
                                    }
                                    Spacer(GlanceModifier.height(2.dp))
                                    Text(
                                        text = item.name,
                                        maxLines = 2,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurface,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = GlanceModifier.fillMaxWidth()
                                            .clickable(actionStartActivity(openIntent))
                                    )
                                    if (amountIntent != null) {
                                        Spacer(GlanceModifier.height(8.dp))
                                        AmountPillButton(
                                            amount = effectiveAmount,
                                            intent = amountIntent,
                                            isWide = true
                                        )
                                    } else {
                                        Spacer(GlanceModifier.height(4.dp))
                                        Text(
                                            text = "Tap to open full screen",
                                            maxLines = 1,
                                            style = TextStyle(
                                                color = GlanceTheme.colors.onSurfaceVariant,
                                                fontSize = 11.sp
                                            ),
                                            modifier = GlanceModifier.clickable(actionStartActivity(openIntent))
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = GlanceModifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Unobstructed themed QR plate (never draw badges over the QR)
                                QrPlate(
                                    bitmap = bitmap,
                                    themeBg = themeBg,
                                    fgColor = Color(item.theme.fgArgb),
                                    contentDescription = item.name,
                                    openIntent = openIntent,
                                    modifier = GlanceModifier.defaultWeight().fillMaxWidth()
                                )
                                if (showLabel) {
                                    Spacer(GlanceModifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = GlanceModifier.fillMaxWidth()
                                            .clickable(actionStartActivity(openIntent))
                                    ) {
                                        Image(
                                            provider = ImageProvider(typeIconRes),
                                            contentDescription = null,
                                            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                                            modifier = GlanceModifier.size(12.dp)
                                        )
                                        Spacer(GlanceModifier.width(4.dp))
                                        Text(
                                            text = item.name,
                                            maxLines = 1,
                                            style = TextStyle(
                                                color = GlanceTheme.colors.onSurface,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                        )
                                    }
                                    if (!showAmountBtn) {
                                        Text(
                                            text = if (item.isDynamicUpi) {
                                                "${item.displayLabel} · Dynamic"
                                            } else {
                                                item.displayLabel
                                            },
                                            maxLines = 1,
                                            style = TextStyle(
                                                color = GlanceTheme.colors.onSurfaceVariant,
                                                fontSize = 10.sp,
                                                textAlign = TextAlign.Center
                                            ),
                                            modifier = GlanceModifier.fillMaxWidth()
                                        )
                                    }
                                }
                                if (amountIntent != null) {
                                    Spacer(GlanceModifier.height(5.dp))
                                    AmountPillButton(
                                        amount = effectiveAmount,
                                        intent = amountIntent,
                                        isWide = false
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

@Composable
private fun QrPlate(
    bitmap: Bitmap?,
    themeBg: Color,
    fgColor: Color,
    contentDescription: String,
    openIntent: Intent,
    modifier: GlanceModifier = GlanceModifier
) {
    Box(
        modifier = modifier
            .cornerRadius(14.dp)
            .background(ColorProvider(themeBg))
            .padding(5.dp)
            .clickable(actionStartActivity(openIntent)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.fillMaxSize()
            )
        } else {
            Text(
                text = "QR unavailable",
                style = TextStyle(
                    color = ColorProvider(fgColor),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}

class ClearAmountActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                remove(QrWidgetKeys.TEMP_AMOUNT)
            }
        }
        QrWidget().update(context, glanceId)
    }
}

@Composable
private fun AmountPillButton(amount: String?, intent: Intent, isWide: Boolean) {
    if (amount == null) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(28.dp)
                .cornerRadius(14.dp)
                .background(ColorProvider(WidgetAmberBg))
                .clickable(actionStartActivity(intent)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "₹ Set amount",
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(WidgetAmberFg),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
        }
    } else {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(28.dp)
                    .cornerRadius(14.dp)
                    .background(ColorProvider(WidgetAmberBg))
                    .clickable(actionStartActivity(intent)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isWide) "₹ $amount · Edit" else "₹ $amount",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(WidgetAmberFg),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
            }
            Spacer(GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .cornerRadius(14.dp)
                    .background(GlanceTheme.colors.secondaryContainer)
                    .clickable(actionRunCallback<ClearAmountActionCallback>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_reset),
                    contentDescription = "Clear amount",
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
                    modifier = GlanceModifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyWidgetContent(removed: Boolean, openIntent: Intent) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(6.dp)
            .clickable(actionStartActivity(openIntent)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(40.dp)
                .cornerRadius(12.dp)
                .background(ColorProvider(WidgetBrandTeal)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.logo_mark),
                contentDescription = "QR Wallet",
                modifier = GlanceModifier.size(28.dp)
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        Text(
            text = if (removed) "QR removed" else "No QR selected",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            text = "Tap to open QR Wallet",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        )
    }
}

private fun widgetTypeIconRes(item: QrItem): Int {
    if (item.type == QrType.SOCIAL && item.socialPlatform != null) {
        return QrGenerator.presetDrawableRes(item.socialPlatform!!.iconKey) ?: R.drawable.ic_social
    }
    return when (item.type) {
        QrType.UPI -> R.drawable.ic_upi
        QrType.SOCIAL -> R.drawable.ic_social
        QrType.CONTACT -> R.drawable.ic_contact
        QrType.LOCATION -> R.drawable.ic_location
        QrType.LINK -> R.drawable.ic_link
        QrType.TEXT -> R.drawable.ic_text
        QrType.IMAGE -> R.drawable.ic_image
    }
}
