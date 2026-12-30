package io.github.d3x4.qrwallet.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object WidgetResetScheduler {
    const val ACTION_RESET_AMOUNT = "io.github.d3x4.qrwallet.ACTION_RESET_WIDGET_AMOUNT"

    /**
     * Schedules frequent smooth countdown ring updates:
     * - Above 60s remaining: wakes every 15s so the circular amber arc visibly shrinks
     * - At or below 60s remaining: wakes every 5s for smooth seconds + arc countdown
     * - At 0s: clears the temporary widget amount automatically.
     */
    fun scheduleNextTick(context: Context, appWidgetId: Int, expiresAtMs: Long) {
        val now = System.currentTimeMillis()
        val remaining = expiresAtMs - now
        if (remaining <= 0L) {
            schedule(context, appWidgetId, now + 200L)
            return
        }
        val step = when {
            remaining > 60_000L -> 15_000L
            remaining > 5_000L -> 5_000L
            else -> remaining
        }
        val nextTrigger = (now + step).coerceAtMost(expiresAtMs)
        schedule(context, appWidgetId, nextTrigger)
    }

    fun schedule(context: Context, appWidgetId: Int, triggerAtMs: Long) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, appWidgetId)
        alarm.cancel(pi)
        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()
            if (canExact) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }
    }

    fun cancel(context: Context, appWidgetId: Int) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarm.cancel(buildPendingIntent(context, appWidgetId))
    }

    private fun buildPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, WidgetResetReceiver::class.java).apply {
            action = ACTION_RESET_AMOUNT
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Handles countdown ring ticks & timed auto-reset of dynamic UPI widget amounts, and re-arms
 * surviving widget timers (or clears already-expired ones) after device reboot.
 */
class WidgetResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val manager = GlanceAppWidgetManager(context)
                when (action) {
                    WidgetResetScheduler.ACTION_RESET_AMOUNT -> {
                        val id = intent.getIntExtra(
                            AppWidgetManager.EXTRA_APPWIDGET_ID,
                            AppWidgetManager.INVALID_APPWIDGET_ID
                        )
                        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            val glanceId = runCatching { manager.getGlanceIdBy(id) }.getOrNull() ?: return@launch
                            val prefs = runCatching {
                                getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                            }.getOrNull()
                            val tempAmt = prefs?.get(QrWidgetKeys.TEMP_AMOUNT)
                            val expiresAt = prefs?.get(QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT)
                            if (tempAmt.isNullOrBlank() || expiresAt == null || expiresAt <= now + 500L) {
                                QrWidgetUpdater.clearWidgetAmount(context, id)
                            } else {
                                // Bump TEMP_AMOUNT_TICK so Glance always re-emits the newly shrunken ring bitmap
                                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { cur ->
                                    cur.toMutablePreferences().apply {
                                        this[QrWidgetKeys.TEMP_AMOUNT_TICK] = now
                                    }
                                }
                                WidgetResetScheduler.scheduleNextTick(context, id, expiresAt)
                                QrWidget().update(context, glanceId)
                            }
                        }
                    }
                    Intent.ACTION_BOOT_COMPLETED -> {
                        val glanceIds = manager.getGlanceIds(QrWidget::class.java)
                        for (glanceId in glanceIds) {
                            val appWidgetId = runCatching { manager.getAppWidgetId(glanceId) }
                                .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
                            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) continue
                            val prefs = runCatching {
                                getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                            }.getOrNull() ?: continue
                            val tempAmt = prefs[QrWidgetKeys.TEMP_AMOUNT]
                            val expiresAt = prefs[QrWidgetKeys.TEMP_AMOUNT_EXPIRES_AT]
                            if (!tempAmt.isNullOrBlank() && expiresAt != null) {
                                if (expiresAt <= now) {
                                    QrWidgetUpdater.clearWidgetAmount(context, appWidgetId)
                                } else {
                                    updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { cur ->
                                        cur.toMutablePreferences().apply {
                                            this[QrWidgetKeys.TEMP_AMOUNT_TICK] = now
                                        }
                                    }
                                    WidgetResetScheduler.scheduleNextTick(context, appWidgetId, expiresAt)
                                    QrWidget().update(context, glanceId)
                                }
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
