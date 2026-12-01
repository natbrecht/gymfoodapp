package com.nathan.gymfoodapp.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nathan.gymfoodapp.MainActivity
import com.nathan.gymfoodapp.R
import com.nathan.gymfoodapp.data.model.SettingsData
import com.nathan.gymfoodapp.data.model.TimeRange
import com.nathan.gymfoodapp.data.model.toWeekDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

object GymNotificationHelper {

    const val CHANNEL_GYM_REMINDER = "iron_fuel_gym_reminders"
    const val CHANNEL_NUTRITION_REMINDER = "iron_fuel_nutrition_reminders"
    const val CHANNEL_REST_TIMER = "iron_fuel_rest_timer"

    const val ACTION_GYM_REMINDER = "com.nathan.gymfoodapp.ACTION_GYM_REMINDER"
    const val ACTION_NUTRITION_REMINDER = "com.nathan.gymfoodapp.ACTION_NUTRITION_REMINDER"

    private const val REQ_GYM_ALARM = 4101
    private const val REQ_NUTRITION_ALARM = 4102

    private const val NOTIF_ID_GYM = 5101
    private const val NOTIF_ID_NUTRITION = 5102
    private const val NOTIF_ID_REST_TIMER = 5103
    private const val NOTIF_ID_TEST = 5104

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val gymChannel = NotificationChannel(
            CHANNEL_GYM_REMINDER,
            "Gym Session Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts before your scheduled gym sessions"
        }

        val nutritionChannel = NotificationChannel(
            CHANNEL_NUTRITION_REMINDER,
            "Daily Fuel & Protein Check-In",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Evening reminders to hit your daily calorie and protein targets"
        }

        val restChannel = NotificationChannel(
            CHANNEL_REST_TIMER,
            "Rest Timer Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifies you when your set rest countdown finishes"
        }

        manager.createNotificationChannels(listOf(gymChannel, nutritionChannel, restChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun syncScheduledReminders(context: Context, settings: SettingsData) {
        ensureChannels(context)
        scheduleNextGymReminder(context, settings)
        scheduleNextNutritionReminder(context, settings)
    }

    fun scheduleNextGymReminder(context: Context, settings: SettingsData) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, GymReminderReceiver::class.java).apply {
            action = ACTION_GYM_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQ_GYM_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!settings.gymRemindersEnabled || settings.workoutDays.isEmpty()) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val now = LocalDateTime.now()
        val leadMinutes = settings.gymReminderMinutesBefore.coerceIn(0, 180).toLong()
        var nextTrigger: LocalDateTime? = null

        for (offset in 0L..7L) {
            val candidateDate = now.toLocalDate().plusDays(offset)
            val weekDay = candidateDate.dayOfWeek.toWeekDay()
            if (weekDay !in settings.workoutDays) continue

            val startTime = TimeRange.parseStart(settings.workoutTimeFor(weekDay))
                ?: TimeRange.parseStart(SettingsData.DEFAULT_WORKOUT_TIME)
                ?: LocalTime.NOON
            val sessionStart = LocalDateTime.of(candidateDate, startTime)
            val triggerAt = sessionStart.minusMinutes(leadMinutes)

            if (triggerAt.isAfter(now.plusSeconds(15))) {
                nextTrigger = triggerAt
                break
            }
        }

        if (nextTrigger != null) {
            val triggerMillis = nextTrigger
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        }
    }

    fun scheduleNextNutritionReminder(context: Context, settings: SettingsData) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, GymReminderReceiver::class.java).apply {
            action = ACTION_NUTRITION_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQ_NUTRITION_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!settings.nutritionReminderEnabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val now = LocalDateTime.now()
        val hour = settings.nutritionReminderHour.coerceIn(6, 23)
        var target = LocalDateTime.of(now.toLocalDate(), LocalTime.of(hour, 0))
        if (!target.isAfter(now.plusSeconds(15))) {
            target = target.plusDays(1)
        }

        val triggerMillis = target
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerMillis,
            pendingIntent
        )
    }

    fun notifyRestTimerComplete(
        context: Context,
        exerciseName: String,
        equipment: String,
        weightKg: Double
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val weightStr = if (weightKg % 1.0 == 0.0) weightKg.toInt().toString() else weightKg.toString()
        val launchIntent = buildLaunchIntent(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_REST_TIMER)
            .setSmallIcon(R.drawable.ic_stat_iron_fuel)
            .setContentTitle("⏱️ Rest Complete — Next Set Ready!")
            .setContentText("$exerciseName ($equipment) • $weightStr kg")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(launchIntent)
            .build()

        post(context, NOTIF_ID_REST_TIMER, notification)
    }

    fun postGymSessionNotification(
        context: Context,
        timeRange: String,
        minutesBefore: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val todayName = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val title = if (minutesBefore <= 0) {
            "🏋️ Gym Session Starting Now ($timeRange)"
        } else {
            "🏋️ Gym Session in $minutesBefore min ($timeRange)"
        }
        val body = "Time to crush your $todayName session. Tap to open Iron & Fuel and load your routine."

        val notification = NotificationCompat.Builder(context, CHANNEL_GYM_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_iron_fuel)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(buildLaunchIntent(context))
            .build()

        post(context, NOTIF_ID_GYM, notification)
    }

    fun postNutritionCheckInNotification(
        context: Context,
        loggedKcal: Int,
        goalKcal: Int,
        loggedProtein: Int,
        goalProtein: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val remainingProtein = (goalProtein - loggedProtein).coerceAtLeast(0)
        val remainingKcal = (goalKcal - loggedKcal).coerceAtLeast(0)

        val (title, body) = when {
            loggedKcal == 0 && loggedProtein == 0 -> {
                "🥩 Daily Fuel Check-In" to
                    "You haven't logged any meals today yet. Target: $goalKcal kcal & ${goalProtein}g protein."
            }
            remainingProtein > 0 -> {
                "🥩 ${remainingProtein}g Protein Left Today" to
                    "Logged $loggedKcal / $goalKcal kcal • ${loggedProtein}g / ${goalProtein}g protein (${remainingKcal} kcal remaining)."
            }
            else -> {
                "🔥 Protein Goal Hit! (${loggedProtein}g / ${goalProtein}g)" to
                    "Great fueling today: $loggedKcal / $goalKcal kcal logged."
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_NUTRITION_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_iron_fuel)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(buildLaunchIntent(context))
            .build()

        post(context, NOTIF_ID_NUTRITION, notification)
    }

    fun sendTestNotification(context: Context, settings: SettingsData): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val schedule = settings.workoutTimeFor(LocalDate.now().dayOfWeek.toWeekDay())
        val body = "Gym reminders (${
            if (settings.gymRemindersEnabled) "${settings.gymReminderMinutesBefore}m before $schedule" else "Off"
        }) • Fuel check-in (${
            if (settings.nutritionReminderEnabled) "${settings.nutritionReminderHour}:00" else "Off"
        }) are ready!"

        val notification = NotificationCompat.Builder(context, CHANNEL_GYM_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_iron_fuel)
            .setContentTitle("⚡ Iron & Fuel Notifications Active")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(buildLaunchIntent(context))
            .build()

        return post(context, NOTIF_ID_TEST, notification)
    }

    /**
     * Single place that posts notifications: re-checks the permission (it can be revoked at any
     * time) and swallows the SecurityException that a revocation race could still throw.
     */
    @SuppressLint("MissingPermission") // checked on the line above the call
    private fun post(context: Context, id: Int, notification: Notification): Boolean {
        if (!hasNotificationPermission(context)) return false
        return runCatching { NotificationManagerCompat.from(context).notify(id, notification) }.isSuccess
    }

    private fun buildLaunchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
