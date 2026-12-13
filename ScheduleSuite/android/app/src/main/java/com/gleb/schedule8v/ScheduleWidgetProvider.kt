package com.gleb.schedule8v

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
        scheduleNextMinuteTick(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNextMinuteTick(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelMinuteTick(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_TICK ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            updateAllWidgets(context)
            scheduleNextMinuteTick(context)
        }
    }

    companion object {
        const val ACTION_TICK = "com.gleb.schedule8v.ACTION_TICK"

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            for (id in ids) {
                updateSingleWidget(context, mgr, id)
            }
        }

        private fun updateSingleWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val state = ScheduleData.computeState(context, Calendar.getInstance())
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)

            views.setTextViewText(R.id.tv_day_badge, state.dayTitle)
            views.setTextViewText(R.id.tv_status_pill, state.statusPill)

            if (state.currentLesson != null) {
                val cur = state.currentLesson
                views.setViewVisibility(R.id.box_current, View.VISIBLE)
                views.setTextViewText(R.id.tv_current_subject, cur.displayTitle())
                views.setTextViewText(
                    R.id.tv_current_time,
                    "${cur.startFormatted()}–${cur.endFormatted()} • осталось ${state.currentRemainingMin} мин"
                )
                views.setProgressBar(R.id.pb_lesson, 100, state.currentProgressPct, false)
            } else {
                views.setViewVisibility(R.id.box_current, View.GONE)
            }

            views.setTextViewText(R.id.tv_next_subject, state.nextSubject)
            views.setTextViewText(R.id.tv_next_time, state.nextTime)

            val openIntent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)

            mgr.updateAppWidget(widgetId, views)
        }

        fun scheduleNextMinuteTick(context: Context) {
            val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ScheduleWidgetProvider::class.java).apply { action = ACTION_TICK }
            val pi = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val nextMin = Calendar.getInstance().apply {
                set(Calendar.SECOND, 1)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MINUTE, 1)
            }.timeInMillis

            alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi)
        }

        private fun cancelMinuteTick(context: Context) {
            val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ScheduleWidgetProvider::class.java).apply { action = ACTION_TICK }
            val pi = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmMgr.cancel(pi)
        }
    }
}
