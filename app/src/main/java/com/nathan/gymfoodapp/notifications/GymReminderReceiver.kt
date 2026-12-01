package com.nathan.gymfoodapp.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlin.concurrent.thread
import com.nathan.gymfoodapp.data.model.NutritionDayLog
import com.nathan.gymfoodapp.data.model.SettingsData
import com.nathan.gymfoodapp.data.model.WorkoutSession
import com.nathan.gymfoodapp.data.StorageFiles
import com.nathan.gymfoodapp.data.model.toWeekDay
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

class GymReminderReceiver : BroadcastReceiver() {

    private val json = Json { ignoreUnknownKeys = true }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        // File IO and alarm scheduling must not block the main thread.
        val pending = goAsync()
        val appContext = context.applicationContext
        thread(name = "GymReminderReceiver") {
            try {
                handle(appContext, action)
            } catch (e: Exception) {
                Log.e("GymReminderReceiver", "Failed handling $action", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun handle(context: Context, action: String) {
        val settings = readJson<SettingsData>(File(context.filesDir, StorageFiles.SETTINGS)) ?: SettingsData()

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> {
                GymNotificationHelper.syncScheduledReminders(context, settings)
            }

            GymNotificationHelper.ACTION_GYM_REMINDER -> {
                // Schedule the next session first so a failure below can't break the alarm chain.
                GymNotificationHelper.scheduleNextGymReminder(context, settings)
                val today = LocalDate.now()
                val todayIso = today.toString()
                val workouts = readJson<List<WorkoutSession>>(File(context.filesDir, StorageFiles.WORKOUTS)) ?: emptyList()
                val alreadyWorkedOutToday = workouts.any { it.dateIso == todayIso }

                if (settings.gymRemindersEnabled && !alreadyWorkedOutToday) {
                    GymNotificationHelper.postGymSessionNotification(
                        context = context,
                        timeRange = settings.workoutTimeFor(today.dayOfWeek.toWeekDay()),
                        minutesBefore = settings.gymReminderMinutesBefore
                    )
                }
            }

            GymNotificationHelper.ACTION_NUTRITION_REMINDER -> {
                // Schedule tomorrow's check-in first so a failure below can't break the alarm chain.
                GymNotificationHelper.scheduleNextNutritionReminder(context, settings)
                if (settings.nutritionReminderEnabled) {
                    val todayIso = LocalDate.now().toString()
                    val nutritionDays = readJson<List<NutritionDayLog>>(File(context.filesDir, StorageFiles.NUTRITION)) ?: emptyList()
                    val todayLog = nutritionDays.find { it.dateIso == todayIso }
                    val loggedKcal = todayLog?.totalCalories ?: 0
                    val loggedProtein = todayLog?.totalProtein ?: 0
                    val goalKcal = settings.calorieGoal
                    val goalProtein = settings.proteinGoal

                    GymNotificationHelper.postNutritionCheckInNotification(
                        context = context,
                        loggedKcal = loggedKcal,
                        goalKcal = goalKcal,
                        loggedProtein = loggedProtein,
                        goalProtein = goalProtein
                    )
                }
            }
        }
    }

    private inline fun <reified T> readJson(file: File): T? {
        return try {
            if (file.exists()) json.decodeFromString<T>(file.readText()) else null
        } catch (_: Exception) {
            null
        }
    }
}
