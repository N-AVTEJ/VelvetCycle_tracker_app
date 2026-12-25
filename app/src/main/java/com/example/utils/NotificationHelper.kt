package com.example.utils

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.constants.Translations
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object NotificationHelper {
    private const val TAG = "NotificationHelper"
    const val CHANNEL_ID = "VelvetCycleReminders"
    const val DEFAULT_CHANNEL_ID = "velvetcycle-default"
    const val CHANNEL_NAME = "VelvetCycle Reminders"

    const val ID_PERIOD_REMINDER = 1001
    const val ID_OVULATION_ALERT = 1002
    const val ID_DAILY_LOG = 1003
    const val ID_PAD_REMINDER = 1004
    const val ID_DAY_BEFORE_MORNING = 1005
    const val ID_DAY_BEFORE_EVENING = 1006

    fun createNotificationChannel(
        context: Context,
        language: String = StorageHelper(context).appLanguage
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channelName = Translations.t("notif_channel_name", language)

            val channel = NotificationChannel(CHANNEL_ID, channelName, importance).apply {
                description = Translations.t("notif_channel_desc", language)
            }
            notificationManager.createNotificationChannel(channel)

            // Default channel for Expo / system compatibility
            val defaultChannel = NotificationChannel(DEFAULT_CHANNEL_ID, channelName, importance).apply {
                description = Translations.t("notif_default_channel_desc", language)
            }
            notificationManager.createNotificationChannel(defaultChannel)
        }
    }

    fun scheduleAllNotifications(context: Context, storageHelper: StorageHelper) {
        val lang = storageHelper.appLanguage
        createNotificationChannel(context, lang)
        
        // Log current permission status
        val permissionStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val status = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (status == android.content.pm.PackageManager.PERMISSION_GRANTED) "GRANTED" else "DENIED"
        } else {
            "GRANTED (Android version < 13)"
        }
        Log.d(TAG, "Scheduling notifications. POST_NOTIFICATIONS permission status: $permissionStatus")

        val lastPeriodStart = storageHelper.lastPeriodStart
        val cycleLength = storageHelper.cycleLength
        
        Log.d(TAG, "User cycle info: lastPeriodStart = $lastPeriodStart, cycleLength = $cycleLength")

        // 1. Period Reminder
        if (storageHelper.periodReminderEnabled) {
            val daysBefore = storageHelper.periodReminderDaysBefore
            val timeParts = storageHelper.periodReminderTime.split(":")
            val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: 8
            val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0

            val nextPeriodDate = CycleEngine.getNextPeriodDateProjected(lastPeriodStart, cycleLength)
            var reminderDate = nextPeriodDate.minusDays(daysBefore.toLong())
            var triggerTime = getTriggerTimeMillis(reminderDate, hour, minute)
            
            if (triggerTime <= System.currentTimeMillis()) {
                // If the reminder for the current cycle is in the past, schedule for the next cycle
                val nextNextPeriodDate = nextPeriodDate.plusDays(cycleLength.toLong())
                reminderDate = nextNextPeriodDate.minusDays(daysBefore.toLong())
                triggerTime = getTriggerTimeMillis(reminderDate, hour, minute)
            }
            
            Log.d(TAG, "Calculated period reminder date: $reminderDate at $hour:$minute (Trigger Time: $triggerTime ms)")
            
            val periodBody = if (daysBefore == 1) {
                Translations.t("notif_period_tomorrow", lang)
            } else {
                Translations.t("notif_period_in_x_days", lang, daysBefore)
            }
            
            scheduleAlarm(
                context = context,
                id = ID_PERIOD_REMINDER,
                triggerTimeMs = triggerTime,
                title = Translations.t("notif_period_title", lang),
                body = periodBody
            )
        } else {
            Log.d(TAG, "Period reminder is disabled. Cancelling alarm.")
            cancelAlarm(context, ID_PERIOD_REMINDER)
        }

        // 2. Ovulation Alert: on ovulation day at 9:00 AM
        if (storageHelper.ovulationAlertEnabled) {
            val nextPeriodDate = CycleEngine.getNextPeriodDateProjected(lastPeriodStart, cycleLength)
            var ovulationDate = nextPeriodDate.minusDays(14)
            var triggerTime = getTriggerTimeMillis(ovulationDate, 9, 0)
            
            if (triggerTime <= System.currentTimeMillis()) {
                // If current cycle ovulation is in the past, schedule for the next cycle's ovulation day
                val nextNextPeriodDate = nextPeriodDate.plusDays(cycleLength.toLong())
                ovulationDate = nextNextPeriodDate.minusDays(14)
                triggerTime = getTriggerTimeMillis(ovulationDate, 9, 0)
            }
            
            Log.d(TAG, "Calculated ovulation alert date: $ovulationDate at 9:00 AM (Trigger Time: $triggerTime ms)")
            scheduleAlarm(
                context = context,
                id = ID_OVULATION_ALERT,
                triggerTimeMs = triggerTime,
                title = Translations.t("notif_ovulation_title", lang),
                body = Translations.t("notif_ovulation_body", lang)
            )
        } else {
            Log.d(TAG, "Ovulation alert is disabled. Cancelling alarm.")
            cancelAlarm(context, ID_OVULATION_ALERT)
        }

        // 3. Daily Log Reminder: every day at user-set time (default 9:00 PM / 21:00)
        if (storageHelper.dailyLogReminderEnabled) {
            val timeParts = storageHelper.dailyLogReminderTime.split(":")
            val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: 21
            val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0
            
            var triggerTime = getTriggerTimeMillis(LocalDate.now(), hour, minute)
            if (triggerTime < System.currentTimeMillis()) {
                // If past for today, schedule for tomorrow
                triggerTime = getTriggerTimeMillis(LocalDate.now().plusDays(1), hour, minute)
            }
            
            Log.d(TAG, "Calculated Daily Log reminder repeating trigger: Hour = $hour, Minute = $minute (Trigger Time: $triggerTime ms)")
            scheduleRepeatingAlarm(
                context = context,
                id = ID_DAILY_LOG,
                triggerTimeMs = triggerTime,
                intervalMs = AlarmManager.INTERVAL_DAY,
                title = Translations.t("notif_daily_title", lang),
                body = Translations.t("notif_daily_body", lang)
            )
        } else {
            Log.d(TAG, "Daily log reminder is disabled. Cancelling alarm.")
            cancelAlarm(context, ID_DAILY_LOG)
        }

        // 4. Pad Reminder: 2 days before predicted next period at 9:05 AM (offset slightly from period reminder)
        if (storageHelper.padReminderEnabled) {
            val nextPeriodDate = CycleEngine.getNextPeriodDateProjected(lastPeriodStart, cycleLength)
            var reminderDate = nextPeriodDate.minusDays(2)
            var triggerTime = getTriggerTimeMillis(reminderDate, 9, 5)
            
            if (triggerTime <= System.currentTimeMillis()) {
                // If 2 days before current projected period is already in the past, schedule for the next cycle
                val nextNextPeriodDate = nextPeriodDate.plusDays(cycleLength.toLong())
                reminderDate = nextNextPeriodDate.minusDays(2)
                triggerTime = getTriggerTimeMillis(reminderDate, 9, 5)
            }
            
            Log.d(TAG, "Calculated pad reminder date: $reminderDate at 9:05 AM (Trigger Time: $triggerTime ms)")
            scheduleAlarm(
                context = context,
                id = ID_PAD_REMINDER,
                triggerTimeMs = triggerTime,
                title = Translations.t("notif_pad_title", lang),
                body = Translations.t("notif_pad_body", lang)
            )
        } else {
            Log.d(TAG, "Pad reminder is disabled. Cancelling alarm.")
            cancelAlarm(context, ID_PAD_REMINDER)
        }

        // 5. Day Before Period — Morning Warning: 08:00 AM on prepDay
        var prepDay = CycleEngine.getPrepDay(lastPeriodStart, cycleLength)
        var morningTriggerTime = getTriggerTimeMillis(prepDay, 8, 0)
        if (morningTriggerTime <= System.currentTimeMillis()) {
            // If already passed for current cycle, project to the next cycle's prepDay
            val nextPeriodDate = CycleEngine.getNextPeriodDateProjected(lastPeriodStart, cycleLength)
            val nextPrepDay = nextPeriodDate.plusDays(cycleLength.toLong()).minusDays(1)
            morningTriggerTime = getTriggerTimeMillis(nextPrepDay, 8, 0)
        }
        Log.d(TAG, "Scheduling Day Before Period Morning alert at 08:00 AM: $morningTriggerTime ms")
        scheduleAlarm(
            context = context,
            id = ID_DAY_BEFORE_MORNING,
            triggerTimeMs = morningTriggerTime,
            title = Translations.t("notif_day_before_morning_title", lang),
            body = Translations.t("notif_day_before_morning_body", lang),
            channelId = DEFAULT_CHANNEL_ID
        )

        // 6. Day Before Period — Evening Reminder: 21:00 (9:00 PM) on prepDay
        var eveningTriggerTime = getTriggerTimeMillis(prepDay, 21, 0)
        if (eveningTriggerTime <= System.currentTimeMillis()) {
            val nextPeriodDate = CycleEngine.getNextPeriodDateProjected(lastPeriodStart, cycleLength)
            val nextPrepDay = nextPeriodDate.plusDays(cycleLength.toLong()).minusDays(1)
            eveningTriggerTime = getTriggerTimeMillis(nextPrepDay, 21, 0)
        }
        Log.d(TAG, "Scheduling Day Before Period Evening reminder at 21:00 (9:00 PM): $eveningTriggerTime ms")
        scheduleAlarm(
            context = context,
            id = ID_DAY_BEFORE_EVENING,
            triggerTimeMs = eveningTriggerTime,
            title = Translations.t("notif_day_before_evening_title", lang),
            body = Translations.t("notif_day_before_evening_body", lang),
            channelId = DEFAULT_CHANNEL_ID
        )
        
        Log.d(TAG, "All notifications successfully scheduled/updated with timezone safety.")
    }

    fun cancelAllNotifications(context: Context) {
        cancelAlarm(context, ID_PERIOD_REMINDER)
        cancelAlarm(context, ID_OVULATION_ALERT)
        cancelAlarm(context, ID_DAILY_LOG)
        cancelAlarm(context, ID_PAD_REMINDER)
        cancelAlarm(context, ID_DAY_BEFORE_MORNING)
        cancelAlarm(context, ID_DAY_BEFORE_EVENING)
        Log.d(TAG, "All notifications cancelled.")
    }

    fun rescheduleOnCycleUpdate(context: Context, storageHelper: StorageHelper) {
        cancelAllNotifications(context)
        scheduleAllNotifications(context, storageHelper)
    }

    private fun getTriggerTimeMillis(date: LocalDate, hour: Int, minute: Int): Long {
        val localDateTime = LocalDateTime.of(date, LocalTime.of(hour, minute))
        return localDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun scheduleAlarm(
        context: Context,
        id: Int,
        triggerTimeMs: Long,
        title: String,
        body: String,
        channelId: String = CHANNEL_ID
    ) {
        Log.d(TAG, "scheduleAlarm invoked for ID: $id. Trigger time: $triggerTimeMs ms (${java.time.Instant.ofEpochMilli(triggerTimeMs)})")
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("notif_id", id)
            putExtra("notif_title", title)
            putExtra("notif_body", body)
            putExtra("notif_channel_id", channelId)
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTimeMs, pendingIntent)
            }
            Log.d(TAG, "Successfully registered single alarm ID: $id using AlarmManager.")
        } catch (e: Exception) {
            Log.e(TAG, "Fatal error registering alarm ID: $id using AlarmManager", e)
        }
    }

    private fun scheduleRepeatingAlarm(
        context: Context,
        id: Int,
        triggerTimeMs: Long,
        intervalMs: Long,
        title: String,
        body: String
    ) {
        Log.d(TAG, "scheduleRepeatingAlarm invoked for ID: $id. Trigger time: $triggerTimeMs ms. Interval: $intervalMs ms")
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("notif_id", id)
            putExtra("notif_title", title)
            putExtra("notif_body", body)
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerTimeMs,
                intervalMs,
                pendingIntent
            )
            Log.d(TAG, "Successfully registered repeating alarm ID: $id using AlarmManager.")
        } catch (e: Exception) {
            Log.e(TAG, "Fatal error registering repeating alarm ID: $id using AlarmManager", e)
        }
    }

    private fun cancelAlarm(context: Context, id: Int) {
        Log.d(TAG, "cancelAlarm invoked for ID: $id")
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, NotificationReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                id,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
                Log.d(TAG, "Successfully cancelled and dismantled alarm ID: $id.")
            } else {
                Log.d(TAG, "No existing active alarm found for ID: $id when attempting to cancel.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error cancelling alarm ID: $id", e)
        }
    }

    fun scheduleTestNotificationIfNeeded(context: Context, storageHelper: StorageHelper) {
        if (!storageHelper.notificationTestSent) {
            storageHelper.notificationTestSent = true
            val lang = storageHelper.appLanguage
            val triggerTimeMs = System.currentTimeMillis() + 10_000L
            scheduleAlarm(
                context = context,
                id = 9999,
                triggerTimeMs = triggerTimeMs,
                title = Translations.t("notif_test_title", lang),
                body = Translations.t("notif_test_body", lang)
            )
            Log.d(TAG, "Scheduled test notification 10 seconds from now.")
        }
    }
}
