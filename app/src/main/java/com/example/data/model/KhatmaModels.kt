package com.example.data.model

import kotlin.math.ceil
import kotlin.math.max

enum class KhatmaUnit(val arabicLabel: String, val totalUnits: Int) {
    PAGES("صفحة (٦٠٤)", 604),
    JUZ("جزء (٣٠)", 30),
    HIZB("حزب (٦٠)", 60),
    SURAHS("سورة (١١٤)", 114),
    VERSES("آية (٦٢٣٦)", 6236)
}

data class KhatmaDailyLog(
    val dayIndex: Int,
    val startPage: Int,
    val endPage: Int,
    val completed: Boolean = false,
    val completedAtMs: Long = 0L
)

data class KhatmaPlan(
    val id: String,
    val title: String,
    val totalDays: Int,
    val unit: KhatmaUnit = KhatmaUnit.PAGES,
    val startDateMillis: Long,
    val restDaysOfWeek: Set<Int> = emptySet(), // Calendar.SUNDAY..SATURDAY
    val reminderTimeText: String = "06:00",
    val completedPages: Int = 0,
    val streakDays: Int = 0,
    val lastCompletedDateKey: String = "",
    val isActive: Boolean = true,
    val isPaused: Boolean = false
) {
    val totalMushafPages: Int get() = 604

    val progressFraction: Float
        get() = (completedPages.toFloat() / totalMushafPages.toFloat()).coerceIn(0f, 1f)

    val remainingPages: Int
        get() = (totalMushafPages - completedPages).coerceAtLeast(0)

    val currentPage: Int
        get() = (completedPages + 1).coerceIn(1, totalMushafPages)

    val currentJuz: Int
        get() = (((currentPage - 1) / 20) + 1).coerceIn(1, 30)

    val currentHizb: Int
        get() = (((currentPage - 1) / 10) + 1).coerceIn(1, 60)

    val completedUnitsCount: Int
        get() = ((progressFraction * unit.totalUnits)).toInt().coerceIn(0, unit.totalUnits)

    val remainingUnitsCount: Int
        get() = (unit.totalUnits - completedUnitsCount).coerceAtLeast(0)

    val recommendedPagesPerDay: Int
        get() = ceil(totalMushafPages.toDouble() / max(1, effectiveReadingDays())).toInt().coerceAtLeast(1)

    fun effectiveReadingDays(): Int {
        if (restDaysOfWeek.isEmpty() || restDaysOfWeek.size >= 7) return max(1, totalDays)
        val activePerWeek = 7 - restDaysOfWeek.size
        return max(1, ceil(totalDays * (activePerWeek / 7.0)).toInt())
    }

    fun recommendedUnitsPerDay(): Int {
        return ceil(unit.totalUnits.toDouble() / max(1, effectiveReadingDays())).toInt().coerceAtLeast(1)
    }

    fun calculateDaysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        val elapsedDays = ((nowMillis - startDateMillis) / 86_400_000L).toInt().coerceAtLeast(0)
        return (totalDays - elapsedDays).coerceAtLeast(0)
    }

    /**
     * Recalculates daily pages required based on remaining pages and remaining days (catch-up mode).
     */
    fun calculateCatchUpPagesPerDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val rawDaysLeft = calculateDaysRemaining(nowMillis).coerceAtLeast(1)
        val effectiveDaysLeft = if (restDaysOfWeek.isEmpty() || restDaysOfWeek.size >= 7) {
            rawDaysLeft
        } else {
            val activePerWeek = 7 - restDaysOfWeek.size
            max(1, ceil(rawDaysLeft * (activePerWeek / 7.0)).toInt())
        }
        return ceil(remainingPages.toDouble() / effectiveDaysLeft.toDouble()).toInt().coerceIn(0, totalMushafPages)
    }

    fun todayReadingRange(nowMillis: Long = System.currentTimeMillis()): IntRange {
        if (remainingPages <= 0) return totalMushafPages..totalMushafPages
        val pagesToday = calculateCatchUpPagesPerDay(nowMillis).coerceAtLeast(1)
        val start = currentPage
        val end = (start + pagesToday - 1).coerceAtMost(totalMushafPages)
        return start..end
    }

    fun estimatedCompletionMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        if (remainingPages <= 0) return nowMillis
        val pace = recommendedPagesPerDay.coerceAtLeast(1)
        val daysNeeded = ceil(remainingPages.toDouble() / pace.toDouble()).toLong().coerceAtLeast(1L)
        return nowMillis + daysNeeded * 86_400_000L
    }

    fun isBehindSchedule(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val elapsedDays = ((nowMillis - startDateMillis) / 86_400_000L).toInt().coerceAtLeast(0)
        val expected = (elapsedDays * recommendedPagesPerDay).coerceAtMost(totalMushafPages)
        return completedPages + recommendedPagesPerDay < expected
    }
}
