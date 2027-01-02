package io.github.d3x4.qrwallet.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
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
    val QR_IDS = stringPreferencesKey("qr_ids")
    val QR_INDEX = intPreferencesKey("qr_index")
    val TEMP_AMOUNT = stringPreferencesKey("temp_amount")
    val TEMP_AMOUNT_SET_AT = longPreferencesKey("temp_amount_set_at")
    val TEMP_AMOUNT_EXPIRES_AT = longPreferencesKey("temp_amount_expires_at")
    val TEMP_AMOUNT_TICK = longPreferencesKey("temp_amount_tick")
    const val EXTRA_QR_ID = "extra_qr_id"
    const val EXTRA_QR_NAME = "extra_qr_name"
    const val EXTRA_UPI_ID = "extra_upi_id"
    const val EXTRA_AMOUNT = "extra_amount"
    val PARAM_SWITCH_DELTA = ActionParameters.Key<Int>("switch_delta")
}

private val WidgetAmberBg = Color(0xFFFFC107)
private val WidgetAmberFg = Color(0xFF1F1400)
private val WidgetBrandBlack = Color(0xFF000000)

class QrWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val items = WalletRepository(context).getState().items.associateBy { it.id }
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        // Proactively clear expired temporary amount state even if Doze delayed the alarm
        val currentPrefs = runCatching {
            getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        }.getOrNull()
        val savedExpires = currentPrefs?.get(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
        if (savedExpires != null && savedExpires <= System.currentTimeMillis()) {
            runCatching {
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                    prefs.toMutablePreferences().apply {
                        remove(QrWidgetKeys.TEMP_AMOUNT)
                        remove(QrWidgetKeys.TEMP_AMOUNT_SET_AT)
                        remove(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
                        remove(QrWidgetKeys.TEMP_AMOUNT_TICK)
                    }
                }
            }
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetResetScheduler.cancel(context, appWidgetId)
            }
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val qrIds = prefs[QrWidgetKeys.QR_IDS]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.take(3)
                ?.takeIf { it.isNotEmpty() }
                ?: listOfNotNull(prefs[QrWidgetKeys.QR_ID]?.takeIf { it.isNotBlank() })
            val currentIndex = if (qrIds.isNotEmpty()) {
                (prefs[QrWidgetKeys.QR_INDEX] ?: 0).coerceIn(0, qrIds.lastIndex)
            } else 0
            val qrId = qrIds.getOrNull(currentIndex)
            val hasMultiple = qrIds.size > 1
            val item: QrItem? = qrId?.let { items[it] }
            // Read TEMP_AMOUNT_TICK so Glance invalidates and redraws the shrinking ring on every tick
            val tickMs = prefs[QrWidgetKeys.TEMP_AMOUNT_TICK]
            val now = maxOf(System.currentTimeMillis(), tickMs ?: 0L)
            val setAt = prefs[QrWidgetKeys.TEMP_AMOUNT_SET_AT]
            val expiresAt = prefs[QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT]
            val isExpired = expiresAt != null && expiresAt <= now
            val tempAmount = if (isExpired) null else prefs[QrWidgetKeys.TEMP_AMOUNT]?.takeIf { it.isNotBlank() }
            val remainingMs = if (tempAmount != null && expiresAt != null) (expiresAt - now).coerceAtLeast(0L) else null
            val countdownLabel = remainingMs?.let(::formatMinimalCountdown)
            val countdownProgress = if (remainingMs != null && expiresAt != null && setAt != null && expiresAt > setAt) {
                (remainingMs.toFloat() / (expiresAt - setAt).toFloat()).coerceIn(0f, 1f)
            } else null
            val size = LocalSize.current

            // Wide mode only for true horizontal widgets; otherwise render a clean full-bleed rounded card
            val isWide = size.width >= 210.dp && size.width >= size.height * 1.42f && size.height >= 100.dp
            val outerPadH = 8.dp
            val outerPadV = 6.dp
            val showLabel = size.height >= (if (!isWide && hasMultiple) 130.dp else 108.dp)
            val showAmountBtn = item?.isDynamicUpi == true &&
                appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
                size.height >= (if (isWide) (if (hasMultiple) 130.dp else 104.dp) else if (hasMultiple) 160.dp else 136.dp)

            val qrSizeDp: Dp = if (isWide) {
                min(size.height - outerPadV * 2, size.width * 0.45f).coerceAtLeast(64.dp)
            } else {
                // Honest per-section vertical budget (+4dp safety buffer) so bottom buttons never crop
                val reserved = (outerPadV * 2) +
                    (if (showLabel) 22.dp else 0.dp) +
                    (if (showAmountBtn) 34.dp else 0.dp) +
                    (if (hasMultiple) 34.dp else 0.dp) +
                    4.dp
                min(size.width - outerPadH * 2, size.height - reserved).coerceAtLeast(60.dp)
            }
            val controlsWidthDp: Dp = if (qrSizeDp < 130.dp) {
                (size.width - outerPadH * 2).coerceAtLeast(qrSizeDp)
            } else {
                qrSizeDp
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

                // Clean full-bleed rounded card (concentric 22dp outer / 14dp inner plate)
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(22.dp)
                        .background(GlanceTheme.colors.widgetBackground)
                        .padding(horizontal = outerPadH, vertical = outerPadV),
                    contentAlignment = Alignment.Center
                ) {
                    if (item == null) {
                            EmptyWidgetContent(
                                removed = !qrId.isNullOrBlank(),
                                openIntent = openIntent,
                                switchCurrent = if (hasMultiple) currentIndex + 1 else null,
                                switchTotal = if (hasMultiple) qrIds.size else null
                            )
                        } else {
                            val effectivePayload = if (item.isDynamicUpi && effectiveAmount != null) {
                                PayloadBuilder.buildUpiWithAmount(item, effectiveAmount)
                            } else {
                                item.payload
                            }
                            val themeBg = if (item.isImageQr) Color.White else Color(item.effectiveBgArgb)
                            val bitmap = if (item.isImageQr) {
                                ImageStore.loadSavedBitmapSync(item.imagePath, targetPx)
                            } else {
                                QrGenerator.generate(
                                    payload = effectivePayload,
                                    targetSizePx = targetPx,
                                    quietZoneModules = 3,
                                    fgColor = item.effectiveFgArgb,
                                    bgColor = item.effectiveBgArgb,
                                    eyeColor = item.customEyeArgb,
                                    patternStyle = item.patternStyle,
                                    eyeStyle = item.eyeStyle,
                                    icon = if (item.isImageQr) QrIcon.NONE else item.icon,
                                    iconSize = item.iconSize,
                                    ecLevelOverride = item.ecLevel,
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
                                        fgColor = Color(item.effectiveFgArgb),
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
                                            if (item.type == QrType.UPI) {
                                                Image(
                                                    provider = ImageProvider(R.drawable.ic_upi_logo),
                                                    contentDescription = "UPI",
                                                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
                                                    modifier = GlanceModifier.width(36.dp).height(10.dp)
                                                )
                                                if (item.isDynamicUpi) {
                                                    Spacer(GlanceModifier.width(4.dp))
                                                    Text(
                                                        text = "· Dynamic",
                                                        maxLines = 1,
                                                        style = TextStyle(
                                                            color = GlanceTheme.colors.primary,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    )
                                                }
                                            } else {
                                                Image(
                                                    provider = ImageProvider(typeIconRes),
                                                    contentDescription = null,
                                                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                                                    modifier = GlanceModifier.size(14.dp)
                                                )
                                                Spacer(GlanceModifier.width(4.dp))
                                                Text(
                                                    text = item.displayLabel,
                                                    maxLines = 1,
                                                    style = TextStyle(
                                                        color = GlanceTheme.colors.primary,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                )
                                            }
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
                                            Spacer(GlanceModifier.height(if (hasMultiple) 5.dp else 8.dp))
                                            AmountPillButton(
                                                amount = effectiveAmount,
                                                countdownLabel = countdownLabel,
                                                countdownProgress = countdownProgress,
                                                intent = amountIntent,
                                                isWide = true,
                                                modifier = GlanceModifier.fillMaxWidth()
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
                                        if (hasMultiple) {
                                            Spacer(GlanceModifier.height(5.dp))
                                            SwitchQrBar(
                                                current = currentIndex + 1,
                                                total = qrIds.size,
                                                modifier = GlanceModifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = GlanceModifier.width(controlsWidthDp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    QrPlate(
                                        bitmap = bitmap,
                                        themeBg = themeBg,
                                        fgColor = Color(item.effectiveFgArgb),
                                        contentDescription = item.name,
                                        openIntent = openIntent,
                                        modifier = GlanceModifier.size(qrSizeDp)
                                    )
                                    if (showLabel) {
                                        Spacer(GlanceModifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = GlanceModifier.fillMaxWidth()
                                                .clickable(actionStartActivity(openIntent))
                                        ) {
                                            if (item.type == QrType.UPI) {
                                                Image(
                                                    provider = ImageProvider(R.drawable.ic_upi_logo),
                                                    contentDescription = "UPI",
                                                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
                                                    modifier = GlanceModifier.width(34.dp).height(9.5.dp)
                                                )
                                                Spacer(GlanceModifier.width(5.dp))
                                            } else {
                                                Image(
                                                    provider = ImageProvider(typeIconRes),
                                                    contentDescription = null,
                                                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                                                    modifier = GlanceModifier.size(13.dp)
                                                )
                                                Spacer(GlanceModifier.width(5.dp))
                                            }
                                            Text(
                                                text = item.name,
                                                maxLines = 1,
                                                style = TextStyle(
                                                    color = GlanceTheme.colors.onSurface,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center
                                                )
                                            )
                                        }
                                    }
                                    if (amountIntent != null) {
                                        Spacer(GlanceModifier.height(4.dp))
                                        AmountPillButton(
                                            amount = effectiveAmount,
                                            countdownLabel = countdownLabel,
                                            countdownProgress = countdownProgress,
                                            intent = amountIntent,
                                            isWide = false,
                                            modifier = GlanceModifier.fillMaxWidth()
                                        )
                                    }
                                    if (hasMultiple) {
                                        Spacer(GlanceModifier.height(4.dp))
                                        SwitchQrBar(
                                            current = currentIndex + 1,
                                            total = qrIds.size,
                                            modifier = GlanceModifier.fillMaxWidth()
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
                remove(QrWidgetKeys.TEMP_AMOUNT_SET_AT)
                remove(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
                remove(QrWidgetKeys.TEMP_AMOUNT_TICK)
            }
        }
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetResetScheduler.cancel(context, appWidgetId)
        }
        QrWidget().update(context, glanceId)
    }
}

class SwitchQrActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[QrWidgetKeys.PARAM_SWITCH_DELTA] ?: 1
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val ids = prefs[QrWidgetKeys.QR_IDS]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.take(3)
                .orEmpty()
            if (ids.size <= 1) return@updateAppWidgetState prefs
            val current = (prefs[QrWidgetKeys.QR_INDEX] ?: 0).coerceIn(0, ids.lastIndex)
            val next = (current + delta + ids.size) % ids.size
            prefs.toMutablePreferences().apply {
                this[QrWidgetKeys.QR_INDEX] = next
                this[QrWidgetKeys.QR_ID] = ids[next]
                remove(QrWidgetKeys.TEMP_AMOUNT)
                remove(QrWidgetKeys.TEMP_AMOUNT_SET_AT)
                remove(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
                remove(QrWidgetKeys.TEMP_AMOUNT_TICK)
            }
        }
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetResetScheduler.cancel(context, appWidgetId)
        }
        QrWidget().update(context, glanceId)
    }
}

@Composable
private fun SwitchQrBar(
    current: Int,
    total: Int,
    modifier: GlanceModifier = GlanceModifier
) {
    Row(
        modifier = modifier
            .height(30.dp)
            .cornerRadius(15.dp)
            .background(GlanceTheme.colors.secondaryContainer),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .cornerRadius(15.dp)
                .clickable(
                    actionRunCallback<SwitchQrActionCallback>(
                        actionParametersOf(QrWidgetKeys.PARAM_SWITCH_DELTA to -1)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_chevron_left),
                contentDescription = "Previous QR",
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
                modifier = GlanceModifier.size(18.dp)
            )
        }
        Text(
            text = "$current/$total",
            maxLines = 1,
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            modifier = GlanceModifier.padding(horizontal = 6.dp)
        )
        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .cornerRadius(15.dp)
                .clickable(
                    actionRunCallback<SwitchQrActionCallback>(
                        actionParametersOf(QrWidgetKeys.PARAM_SWITCH_DELTA to 1)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_chevron_right),
                contentDescription = "Next QR",
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
                modifier = GlanceModifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AmountPillButton(
    amount: String?,
    countdownLabel: String?,
    countdownProgress: Float?,
    intent: Intent,
    isWide: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    if (amount == null) {
        Box(
            modifier = modifier
                .height(30.dp)
                .cornerRadius(15.dp)
                .background(ColorProvider(WidgetAmberBg))
                .clickable(actionStartActivity(intent)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Set ₹ Amount",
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
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (countdownLabel != null && countdownProgress != null) {
                val ringBmp = renderCountdownRingBitmap(
                    label = countdownLabel,
                    progress = countdownProgress,
                    sizePx = 96
                )
                Image(
                    provider = ImageProvider(ringBmp),
                    contentDescription = "Auto-reset in $countdownLabel",
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.size(30.dp)
                )
                Spacer(GlanceModifier.width(4.dp))
            }
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(30.dp)
                    .cornerRadius(15.dp)
                    .background(ColorProvider(WidgetAmberBg))
                    .clickable(actionStartActivity(intent)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isWide) "₹$amount · Edit" else "₹$amount",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(WidgetAmberFg),
                        fontSize = if (isWide) 11.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
            }
            Spacer(GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .size(30.dp)
                    .cornerRadius(15.dp)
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

/**
 * Renders a crisp transparent circular countdown ring bitmap (sweeping amber arc from 12 o'clock
 * with centered minimal text like "3M" or "45s") for Glance home-screen widgets.
 */
private fun renderCountdownRingBitmap(label: String, progress: Float, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val stroke = sizePx * 0.105f
    val pad = stroke / 2f + 2f
    val rect = RectF(pad, pad, sizePx - pad, sizePx - pad)

    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = 0x45FFC107
    }
    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
        color = 0xFFFFC107.toInt()
    }
    val bgFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xCC111417.toInt()
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = if (label.length >= 3) sizePx * 0.27f else sizePx * 0.31f
    }

    canvas.drawCircle(sizePx / 2f, sizePx / 2f, (sizePx - stroke) / 2f - 2f, bgFillPaint)
    canvas.drawOval(rect, trackPaint)
    val sweep = (progress.coerceIn(0f, 1f) * 360f).coerceAtLeast(10f)
    canvas.drawArc(rect, -90f, sweep, false, arcPaint)
    val fm = textPaint.fontMetrics
    val baseline = sizePx / 2f - (fm.ascent + fm.descent) / 2f
    canvas.drawText(label, sizePx / 2f, baseline, textPaint)
    return bmp
}

/** Minimal countdown text matching "12M" / "3M" / "45s" / "9s" (no leading zeros). */
internal fun formatMinimalCountdown(remainingMs: Long): String {
    val totalSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
    return if (totalSec >= 60L) {
        val mins = ((totalSec + 59L) / 60L).toInt()
        "${mins}M"
    } else {
        "${totalSec}s"
    }
}

@Composable
private fun EmptyWidgetContent(
    removed: Boolean,
    openIntent: Intent,
    switchCurrent: Int? = null,
    switchTotal: Int? = null
) {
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
                .background(ColorProvider(WidgetBrandBlack)),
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
        if (switchCurrent != null && switchTotal != null) {
            Spacer(GlanceModifier.height(8.dp))
            SwitchQrBar(
                current = switchCurrent,
                total = switchTotal,
                modifier = GlanceModifier.fillMaxWidth()
            )
        }
    }
}

private fun widgetTypeIconRes(item: QrItem): Int {
    if (item.type == QrType.SOCIAL && item.socialPlatform != null) {
        return QrGenerator.presetDrawableRes(item.socialPlatform!!.iconKey) ?: R.drawable.ic_social
    }
    return when (item.type) {
        QrType.UPI -> R.drawable.ic_upi_arrows
        QrType.WIFI -> R.drawable.ic_wifi
        QrType.SOCIAL -> R.drawable.ic_social
        QrType.CONTACT -> R.drawable.ic_contact
        QrType.EMAIL -> R.drawable.ic_email
        QrType.PHONE -> R.drawable.ic_phone
        QrType.LOCATION -> R.drawable.ic_location
        QrType.LINK -> R.drawable.ic_link
        QrType.TEXT -> R.drawable.ic_text
        QrType.IMAGE -> R.drawable.ic_image
    }
}
