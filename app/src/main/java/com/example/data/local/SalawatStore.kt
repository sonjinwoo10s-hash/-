package com.example.data.local

import android.content.Context
import com.example.data.model.SalawatReminderHistoryEntry
import com.example.data.model.SalawatSettings
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object SalawatStore {
    private const val PREF_NAME = "darb_salawat_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_INTERVAL_MIN = "interval_min"
    private const val KEY_PHRASE_ID = "phrase_id"
    private const val KEY_DAYS = "active_days"
    private const val KEY_QUIET_START = "quiet_start_hour"
    private const val KEY_QUIET_END = "quiet_end_hour"
    private const val KEY_MAX_PER_DAY = "max_per_day"
    private const val KEY_TODAY_COUNT = "today_sent_count"
    private const val KEY_TODAY_DATE = "today_date_key"
    private const val KEY_TOTAL_SENT = "total_sent_count"
    private const val KEY_USER_COUNTER = "user_counter"
    private const val KEY_HISTORY = "reminder_history_json"
    private const val MAX_HISTORY = 30

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun load(context: Context): SalawatSettings {
        val prefs = SafePrefs.getSharedPreferences(context, PREF_NAME)
        val rawDays = prefs.getString(KEY_DAYS, "1,2,3,4,5,6,7").orEmpty()
        val parsedDays = rawDays.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
        val savedDate = prefs.getString(KEY_TODAY_DATE, "").orEmpty()
        val currentKey = todayKey()
        val todayCount = if (savedDate == currentKey) prefs.getInt(KEY_TODAY_COUNT, 0) else 0

        return SalawatSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            intervalMinutes = prefs.getInt(KEY_INTERVAL_MIN, 60).coerceIn(15, 720),
            selectedPhraseId = prefs.getString(KEY_PHRASE_ID, "ibrahimiyyah") ?: "ibrahimiyyah",
            activeDaysOfWeek = parsedDays,
            quietStartHour = prefs.getInt(KEY_QUIET_START, 23).coerceIn(0, 23),
            quietEndHour = prefs.getInt(KEY_QUIET_END, 6).coerceIn(0, 23),
            maxPerDay = prefs.getInt(KEY_MAX_PER_DAY, 12).coerceIn(1, 48),
            todaySentCount = todayCount,
            todayDateKey = currentKey,
            totalSentCount = prefs.getInt(KEY_TOTAL_SENT, 0),
            userCounter = prefs.getInt(KEY_USER_COUNTER, 0)
        )
    }

    fun save(context: Context, settings: SalawatSettings) {
        val prefs = SafePrefs.getSharedPreferences(context, PREF_NAME)
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putInt(KEY_INTERVAL_MIN, settings.intervalMinutes.coerceIn(15, 720))
            .putString(KEY_PHRASE_ID, settings.selectedPhraseId)
            .putString(KEY_DAYS, settings.activeDaysOfWeek.sorted().joinToString(","))
            .putInt(KEY_QUIET_START, settings.quietStartHour.coerceIn(0, 23))
            .putInt(KEY_QUIET_END, settings.quietEndHour.coerceIn(0, 23))
            .putInt(KEY_MAX_PER_DAY, settings.maxPerDay.coerceIn(1, 48))
            .putInt(KEY_TODAY_COUNT, settings.todaySentCount)
            .putString(KEY_TODAY_DATE, todayKey())
            .putInt(KEY_TOTAL_SENT, settings.totalSentCount)
            .putInt(KEY_USER_COUNTER, settings.userCounter)
            .apply()
    }

    fun incrementUserCounter(context: Context, delta: Int = 1): SalawatSettings {
        val cur = load(context)
        val next = cur.copy(userCounter = (cur.userCounter + delta).coerceAtLeast(0))
        save(context, next)
        return next
    }

    fun resetUserCounter(context: Context): SalawatSettings {
        val cur = load(context)
        val next = cur.copy(userCounter = 0)
        save(context, next)
        return next
    }

    fun recordReminderSent(context: Context, phraseTitle: String, sourceLabel: String) {
        val cur = load(context)
        save(
            context,
            cur.copy(
                todaySentCount = cur.todaySentCount + 1,
                totalSentCount = cur.totalSentCount + 1,
                todayDateKey = todayKey()
            )
        )
        val history = loadHistory(context).toMutableList()
        history.add(0, SalawatReminderHistoryEntry(System.currentTimeMillis(), phraseTitle, sourceLabel))
        val trimmed = history.take(MAX_HISTORY)
        val arr = JSONArray()
        trimmed.forEach { entry ->
            arr.put(
                JSONObject()
                    .put("ts", entry.timestampMs)
                    .put("title", entry.phraseTitle)
                    .put("source", entry.sourceLabel)
            )
        }
        SafePrefs.getSharedPreferences(context, PREF_NAME)
            .edit()
            .putString(KEY_HISTORY, arr.toString())
            .apply()
    }

    fun loadHistory(context: Context): List<SalawatReminderHistoryEntry> {
        val raw = SafePrefs.getSharedPreferences(context, PREF_NAME).getString(KEY_HISTORY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        SalawatReminderHistoryEntry(
                            timestampMs = obj.optLong("ts"),
                            phraseTitle = obj.optString("title"),
                            sourceLabel = obj.optString("source")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Pure helper for checking quiet hours (supports overnight ranges like 23 -> 6).
     */
    fun isWithinQuietHours(hourOfDay: Int, quietStartHour: Int, quietEndHour: Int): Boolean {
        val h = hourOfDay.coerceIn(0, 23)
        val start = quietStartHour.coerceIn(0, 23)
        val end = quietEndHour.coerceIn(0, 23)
        if (start == end) return false
        return if (start < end) {
            h in start until end
        } else {
            h >= start || h < end
        }
    }

    fun shouldSendNow(settings: SalawatSettings, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!settings.enabled) return false
        if (settings.todaySentCount >= settings.maxPerDay) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        if (dow !in settings.activeDaysOfWeek) return false
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return !isWithinQuietHours(hour, settings.quietStartHour, settings.quietEndHour)
    }
}
