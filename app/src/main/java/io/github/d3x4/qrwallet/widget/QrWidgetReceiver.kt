package io.github.d3x4.qrwallet.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QrWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QrWidget()
}

class QrWidgetPinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val qrId = intent.getStringExtra(QrWidgetKeys.EXTRA_QR_ID) ?: return
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                QrWidgetUpdater.bindQrToWidget(context, appWidgetId, qrId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object QrWidgetUpdater {
    private const val ACTION_PIN_CALLBACK = "io.github.d3x4.qrwallet.ACTION_WIDGET_PINNED"

    suspend fun bindQrToWidget(context: Context, appWidgetId: Int, qrId: String) {
        bindQrsToWidget(context, appWidgetId, listOf(qrId))
    }

    suspend fun bindQrsToWidget(context: Context, appWidgetId: Int, qrIds: List<String>) {
        val clean = qrIds.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty()) return
        val manager = GlanceAppWidgetManager(context)
        val glanceId = manager.getGlanceIdBy(appWidgetId)
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                this[QrWidgetKeys.QR_ID] = clean.first()
                this[QrWidgetKeys.QR_IDS] = clean.joinToString(",")
                this[QrWidgetKeys.QR_INDEX] = 0
                this.remove(QrWidgetKeys.TEMP_AMOUNT)
                this.remove(QrWidgetKeys.TEMP_AMOUNT_SET_AT)
                this.remove(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
                this.remove(QrWidgetKeys.TEMP_AMOUNT_TICK)
            }
        }
        WidgetResetScheduler.cancel(context, appWidgetId)
        QrWidget().update(context, glanceId)
    }

    suspend fun clearWidgetAmount(context: Context, appWidgetId: Int) {
        updateWidgetAmount(context, appWidgetId, "", expiresAt = null)
    }

    suspend fun updateWidgetAmount(
        context: Context,
        appWidgetId: Int,
        amount: String,
        expiresAt: Long? = null
    ) {
        val manager = GlanceAppWidgetManager(context)
        val glanceId = manager.getGlanceIdBy(appWidgetId)
        val clean = amount.trim()
        val now = System.currentTimeMillis()
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (clean.isBlank()) {
                    remove(QrWidgetKeys.TEMP_AMOUNT)
                    remove(QrWidgetKeys.TEMP_AMOUNT_SET_AT)
                    remove(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
                    remove(QrWidgetKeys.TEMP_AMOUNT_TICK)
                } else {
                    this[QrWidgetKeys.TEMP_AMOUNT] = clean
                    if (expiresAt != null && expiresAt > now) {
                        this[QrWidgetKeys.TEMP_AMOUNT_SET_AT] = now
                        this[QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT] = expiresAt
                        this[QrWidgetKeys.TEMP_AMOUNT_TICK] = now
                    } else {
                        remove(QrWidgetKeys.TEMP_AMOUNT_SET_AT)
                        remove(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
                        remove(QrWidgetKeys.TEMP_AMOUNT_TICK)
                    }
                }
            }
        }
        if (clean.isNotBlank() && expiresAt != null && expiresAt > now) {
            WidgetResetScheduler.scheduleNextTick(context, appWidgetId, expiresAt)
        } else {
            WidgetResetScheduler.cancel(context, appWidgetId)
        }
        QrWidget().update(context, glanceId)
    }

    suspend fun clearAllTempAmounts(context: Context) {
        runCatching {
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(QrWidget::class.java)
            for (glanceId in glanceIds) {
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                    prefs.toMutablePreferences().apply {
                        remove(QrWidgetKeys.TEMP_AMOUNT)
                        remove(QrWidgetKeys.TEMP_AMOUNT_SET_AT)
                        remove(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
                        remove(QrWidgetKeys.TEMP_AMOUNT_TICK)
                    }
                }
                val appWidgetId = runCatching { manager.getAppWidgetId(glanceId) }
                    .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    WidgetResetScheduler.cancel(context, appWidgetId)
                }
            }
        }
    }

    suspend fun updateAll(context: Context) {
        runCatching { QrWidget().updateAll(context) }
    }

    /**
     * Triggers the system pin-widget dialog (API 26+) and pre-binds [qrId]
     * via [QrWidgetPinReceiver]. Returns false if unsupported by the launcher/OS.
     */
    fun requestPin(context: Context, qrId: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val appWidgetManager = AppWidgetManager.getInstance(context)
        if (!appWidgetManager.isRequestPinAppWidgetSupported) return false

        val provider = ComponentName(context, QrWidgetReceiver::class.java)
        val callbackIntent = Intent(context, QrWidgetPinReceiver::class.java).apply {
            action = ACTION_PIN_CALLBACK
            putExtra(QrWidgetKeys.EXTRA_QR_ID, qrId)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val successCallback = PendingIntent.getBroadcast(
            context,
            qrId.hashCode(),
            callbackIntent,
            flags
        )
        return appWidgetManager.requestPinAppWidget(provider, null, successCallback)
    }
}
