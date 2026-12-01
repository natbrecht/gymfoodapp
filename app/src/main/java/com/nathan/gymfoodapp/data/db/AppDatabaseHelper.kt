package com.nathan.gymfoodapp.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import androidx.core.database.sqlite.transaction
import com.nathan.gymfoodapp.data.model.BodyweightEntry
import com.nathan.gymfoodapp.data.model.FoodLogEntry
import com.nathan.gymfoodapp.data.model.LoggedExercise
import com.nathan.gymfoodapp.data.model.NutritionDayLog
import com.nathan.gymfoodapp.data.model.WorkoutSession
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * SQLite mirror of workouts, nutrition days and bodyweight logs. The JSON files are the source of
 * truth; this copy is only read back when a JSON file is missing or unreadable (see
 * AppRepository.pickSource). Nothing queries it otherwise.
 */
class AppDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        runCatching {
            db.enableWriteAheadLogging()
            db.execSQL("PRAGMA synchronous = NORMAL")
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS workout_sessions (
                id TEXT PRIMARY KEY,
                date_iso TEXT NOT NULL,
                day_name TEXT NOT NULL,
                duration_minutes INTEGER NOT NULL,
                time_range TEXT NOT NULL,
                exercises_json TEXT NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_workout_sessions_date ON workout_sessions(date_iso)")

        // Denormalized exercise log table removed in v2: it was written on every save but never read.

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS nutrition_days (
                date_iso TEXT PRIMARY KEY,
                day_name TEXT NOT NULL,
                entries_json TEXT NOT NULL,
                total_calories INTEGER NOT NULL,
                total_protein INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS bodyweight_logs (
                date_iso TEXT PRIMARY KEY,
                weight_kg REAL NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Incremental, additive migrations. Add a new `if (oldVersion < N)` block per schema change.
        if (oldVersion < 2) {
            db.execSQL("DROP TABLE IF EXISTS workout_exercise_logs")
        }
    }

    fun getAllWorkouts(): List<WorkoutSession> {
        val result = mutableListOf<WorkoutSession>()
        val db = readableDatabase
        db.rawQuery(
            "SELECT id, date_iso, day_name, duration_minutes, time_range, exercises_json FROM workout_sessions ORDER BY date_iso DESC, sort_order ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val dateIso = cursor.getString(1)
                val dayName = cursor.getString(2)
                val durationMinutes = cursor.getInt(3)
                val timeRange = cursor.getString(4)
                val exercisesJson = cursor.getString(5)
                val exercises = runCatching {
                    json.decodeFromString<List<LoggedExercise>>(exercisesJson)
                }.getOrElse {
                    // Skip instead of loading an emptied session, which would later overwrite good data.
                    Log.e("AppDatabaseHelper", "Skipping undecodable workout $id", it)
                    continue
                }
                result.add(
                    WorkoutSession(
                        id = id,
                        dateIso = dateIso,
                        dayName = dayName,
                        durationMinutes = durationMinutes,
                        timeRange = timeRange,
                        exercises = exercises
                    )
                )
            }
        }
        return result
    }

    fun replaceAllWorkouts(sessions: List<WorkoutSession>) {
        syncTable("workout_sessions", "id", sessions.mapIndexed { index, session ->
            session.id to ContentValues().apply {
                put("id", session.id)
                put("date_iso", session.dateIso)
                put("day_name", session.dayName)
                put("duration_minutes", session.durationMinutes)
                put("time_range", session.timeRange)
                put("exercises_json", json.encodeToString(session.exercises))
                put("sort_order", index)
            }
        })
    }

    /**
     * Brings [table] in line with [rows] (key to values) inside one transaction: inserts new rows,
     * updates only rows that changed and deletes rows that no longer exist, instead of
     * wiping and rewriting the whole table on every edit.
     */
    private fun syncTable(table: String, keyColumn: String, rows: List<Pair<String, ContentValues>>) {
        val db = writableDatabase
        db.transaction {
            val existing = HashMap<String, String>()
            db.rawQuery("SELECT * FROM $table", null).use { c ->
                val names = c.columnNames.sorted()
                val keyIdx = c.getColumnIndexOrThrow(keyColumn)
                while (c.moveToNext()) {
                    existing[c.getString(keyIdx)] =
                        names.joinToString("\u0001") { c.getString(c.getColumnIndexOrThrow(it)) ?: "" }
                }
            }
            val wanted = HashSet<String>()
            for ((key, cv) in rows) {
                wanted.add(key)
                val signature = cv.keySet().sorted().joinToString("\u0001") { cv.get(it)?.toString() ?: "" }
                if (existing[key] == signature) continue
                db.insertWithOnConflict(table, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            for (key in existing.keys) {
                if (key !in wanted) db.delete(table, "$keyColumn = ?", arrayOf(key))
            }
        }
    }

    fun getAllNutritionDays(): List<NutritionDayLog> {
        val result = mutableListOf<NutritionDayLog>()
        val db = readableDatabase
        db.rawQuery(
            "SELECT date_iso, day_name, entries_json FROM nutrition_days ORDER BY date_iso DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val dateIso = cursor.getString(0)
                val dayName = cursor.getString(1)
                val entriesJson = cursor.getString(2)
                val entries = runCatching {
                    json.decodeFromString<List<FoodLogEntry>>(entriesJson)
                }.getOrElse {
                    Log.e("AppDatabaseHelper", "Skipping undecodable nutrition day $dateIso", it)
                    continue
                }
                result.add(NutritionDayLog(dateIso = dateIso, dayName = dayName, entries = entries))
            }
        }
        return result
    }

    fun replaceAllNutritionDays(days: List<NutritionDayLog>) {
        syncTable("nutrition_days", "date_iso", days.map { day ->
            day.dateIso to ContentValues().apply {
                put("date_iso", day.dateIso)
                put("day_name", day.dayName)
                put("entries_json", json.encodeToString(day.entries))
                put("total_calories", day.totalCalories)
                put("total_protein", day.totalProtein)
            }
        })
    }

    fun getAllBodyweightLogs(): List<BodyweightEntry> {
        val result = mutableListOf<BodyweightEntry>()
        val db = readableDatabase
        db.rawQuery(
            "SELECT date_iso, weight_kg FROM bodyweight_logs ORDER BY date_iso DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    BodyweightEntry(
                        dateIso = cursor.getString(0),
                        weightKg = cursor.getDouble(1)
                    )
                )
            }
        }
        return result
    }

    fun replaceAllBodyweightLogs(entries: List<BodyweightEntry>) {
        syncTable("bodyweight_logs", "date_iso", entries.map { entry ->
            entry.dateIso to ContentValues().apply {
                put("date_iso", entry.dateIso)
                put("weight_kg", entry.weightKg)
            }
        })
    }

    companion object {
        private const val DB_NAME = "gymfood_history.db"
        private const val DB_VERSION = 2
    }
}
