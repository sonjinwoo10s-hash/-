package com.example.data.local

import android.content.Context
import com.example.data.model.KhatmaPlan
import com.example.data.model.KhatmaUnit
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object KhatmaStore {
    private const val PREF_NAME = "darb_khatma_planner_prefs"
    private const val KEY_PLANS_JSON = "khatma_plans_json"
    private const val KEY_ACTIVE_PLAN_ID = "active_plan_id"

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun loadPlans(context: Context): List<KhatmaPlan> {
        val raw = SafePrefs.getSharedPreferences(context, PREF_NAME).getString(KEY_PLANS_JSON, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val restStr = obj.optString("restDays", "")
                    val restDays = restStr.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                    val unitName = obj.optString("unit", KhatmaUnit.PAGES.name)
                    val unit = runCatching { KhatmaUnit.valueOf(unitName) }.getOrDefault(KhatmaUnit.PAGES)
                    add(
                        KhatmaPlan(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            title = obj.optString("title", "ختمة القرآن الكريم"),
                            totalDays = obj.optInt("totalDays", 30).coerceIn(1, 365),
                            unit = unit,
                            startDateMillis = obj.optLong("startDateMillis", System.currentTimeMillis()),
                            restDaysOfWeek = restDays,
                            reminderTimeText = obj.optString("reminderTimeText", "06:00"),
                            completedPages = obj.optInt("completedPages", 0).coerceIn(0, 604),
                            streakDays = obj.optInt("streakDays", 0).coerceAtLeast(0),
                            lastCompletedDateKey = obj.optString("lastCompletedDateKey", ""),
                            isActive = obj.optBoolean("isActive", true),
                            isPaused = obj.optBoolean("isPaused", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePlans(context: Context, plans: List<KhatmaPlan>, activePlanId: String? = null) {
        val arr = JSONArray()
        plans.forEach { plan ->
            arr.put(
                JSONObject()
                    .put("id", plan.id)
                    .put("title", plan.title)
                    .put("totalDays", plan.totalDays)
                    .put("unit", plan.unit.name)
                    .put("startDateMillis", plan.startDateMillis)
                    .put("restDays", plan.restDaysOfWeek.sorted().joinToString(","))
                    .put("reminderTimeText", plan.reminderTimeText)
                    .put("completedPages", plan.completedPages.coerceIn(0, 604))
                    .put("streakDays", plan.streakDays)
                    .put("lastCompletedDateKey", plan.lastCompletedDateKey)
                    .put("isActive", plan.isActive)
                    .put("isPaused", plan.isPaused)
            )
        }
        val edit = SafePrefs.getSharedPreferences(context, PREF_NAME).edit()
            .putString(KEY_PLANS_JSON, arr.toString())
        if (activePlanId != null) {
            edit.putString(KEY_ACTIVE_PLAN_ID, activePlanId)
        }
        edit.apply()
    }

    fun getActivePlanId(context: Context): String? {
        return SafePrefs.getSharedPreferences(context, PREF_NAME).getString(KEY_ACTIVE_PLAN_ID, null)
    }

    fun createPlan(
        context: Context,
        title: String,
        totalDays: Int,
        unit: KhatmaUnit = KhatmaUnit.PAGES,
        reminderTimeText: String = "06:00",
        restDaysOfWeek: Set<Int> = emptySet()
    ): KhatmaPlan {
        val safeDays = totalDays.coerceIn(1, 365)
        val plan = KhatmaPlan(
            id = "khatma_${System.currentTimeMillis()}",
            title = title.trim().ifBlank { "ختمة $safeDays يوماً" },
            totalDays = safeDays,
            unit = unit,
            startDateMillis = System.currentTimeMillis(),
            restDaysOfWeek = restDaysOfWeek,
            reminderTimeText = reminderTimeText.ifBlank { "06:00" },
            completedPages = 0,
            streakDays = 0,
            lastCompletedDateKey = "",
            isActive = true,
            isPaused = false
        )
        val updated = loadPlans(context).toMutableList()
        updated.add(0, plan)
        savePlans(context, updated, activePlanId = plan.id)
        return plan
    }

    fun markPagesCompleted(context: Context, planId: String, newCompletedPages: Int): List<KhatmaPlan> {
        val currentKey = todayKey()
        val updated = loadPlans(context).map { plan ->
            if (plan.id != planId) {
                plan
            } else {
                val clamped = newCompletedPages.coerceIn(0, 604)
                val nextStreak = if (clamped > plan.completedPages && plan.lastCompletedDateKey != currentKey) {
                    plan.streakDays + 1
                } else {
                    plan.streakDays
                }
                plan.copy(
                    completedPages = clamped,
                    streakDays = nextStreak,
                    lastCompletedDateKey = if (clamped > plan.completedPages) currentKey else plan.lastCompletedDateKey,
                    isPaused = false
                )
            }
        }
        savePlans(context, updated, activePlanId = planId)
        return updated
    }

    fun recalculateCatchUp(context: Context, planId: String): List<KhatmaPlan> {
        val now = System.currentTimeMillis()
        val updated = loadPlans(context).map { plan ->
            if (plan.id != planId) {
                plan
            } else {
                val remainingDays = plan.calculateDaysRemaining(now).coerceAtLeast(1)
                val shiftBack = (plan.totalDays - remainingDays).coerceAtLeast(0)
                plan.copy(startDateMillis = now - shiftBack * 86_400_000L, isPaused = false)
            }
        }
        savePlans(context, updated, activePlanId = planId)
        return updated
    }

    fun togglePause(context: Context, planId: String): List<KhatmaPlan> {
        val updated = loadPlans(context).map { plan ->
            if (plan.id == planId) plan.copy(isPaused = !plan.isPaused) else plan
        }
        savePlans(context, updated, activePlanId = planId)
        return updated
    }

    fun deletePlan(context: Context, planId: String): List<KhatmaPlan> {
        val updated = loadPlans(context).filterNot { it.id == planId }
        savePlans(context, updated, activePlanId = updated.firstOrNull()?.id)
        return updated
    }
}
