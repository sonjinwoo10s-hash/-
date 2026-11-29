package com.example.data.repository

import android.content.Context
import com.example.data.local.OfflineIslamicData
import com.example.data.model.PostPrayerMode
import com.example.data.model.ZikrItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Calendar

/**
 * 100% offline Hisn Al-Muslim (حصن المسلم) Adhkar loader backed directly by `assets/adhkar.json`.
 * Loads strictly on-demand on [Dispatchers.IO] when the Azkar/Hisn Al-Muslim tab is opened
 * (zero startup RAM overhead) and precomputes diacritic-normalized Arabic search text for
 * instantaneous full-text filtering across all chapters.
 */
object OfflineAdhkarRepository {

    private const val ASSET_FILE_NAME = "adhkar.json"
    const val POST_PRAYER_CATEGORY_NAME = "أذكار بعد الصلاة"

    @Volatile
    private var cachedCategories: LinkedHashMap<String, List<ZikrItem>>? = null

    suspend fun loadCategories(context: Context): LinkedHashMap<String, List<ZikrItem>> {
        cachedCategories?.let { return it }
        return withContext(Dispatchers.IO) {
            val parsed = runCatching {
                val jsonText = context.applicationContext.assets.open(ASSET_FILE_NAME)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parseAdhkarJson(jsonText)
            }.getOrNull()

            val result = if (!parsed.isNullOrEmpty()) {
                parsed
            } else {
                enrichFallbackCategories(OfflineIslamicData.azkarCategories)
            }
            cachedCategories = result
            result
        }
    }

    fun clearMemoryCache() {
        cachedCategories = null
    }

    /**
     * Automatically detects the active Post-Prayer Adhkar mode from the app's calculated prayer times:
     * - Between Fajr Adhan and Dhuhr: [PostPrayerMode.FAJR]
     * - Between Maghrib Adhan and Isha: [PostPrayerMode.MAGHRIB]
     * - All other times: [PostPrayerMode.OTHER]
     */
    fun detectPostPrayerMode(
        timings24: Map<String, String>,
        now: Calendar = Calendar.getInstance()
    ): PostPrayerMode {
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val fajrMin = parseHHmmToMinutes(timings24["Fajr"])
        val dhuhrMin = parseHHmmToMinutes(timings24["Dhuhr"])
        val maghribMin = parseHHmmToMinutes(timings24["Maghrib"])
        val ishaMin = parseHHmmToMinutes(timings24["Isha"])

        return when {
            fajrMin != null && dhuhrMin != null && nowMinutes in fajrMin until dhuhrMin -> PostPrayerMode.FAJR
            maghribMin != null && ishaMin != null && nowMinutes in maghribMin until ishaMin -> PostPrayerMode.MAGHRIB
            else -> PostPrayerMode.OTHER
        }
    }

    /**
     * Resolves Post-Prayer items for [mode] by filtering mode-restricted items
     * and applying dynamic counts (e.g. 3x vs 1x for Al-Ikhlas, Al-Falaq, An-Nas).
     */
    fun resolvePostPrayerItems(
        rawItems: List<ZikrItem>,
        mode: PostPrayerMode
    ): List<ZikrItem> {
        return rawItems
            .filter { it.isVisibleForPostPrayerMode(mode) }
            .map { item ->
                val effective = item.effectiveCountForMode(mode)
                if (effective == item.requiredCount) item else item.copy(requiredCount = effective)
            }
    }

    private fun parseHHmmToMinutes(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().substringBefore(" ")
        val parts = cleaned.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    /**
     * Splits a user query into normalized Arabic search tokens (diacritic & hamza insensitive).
     */
    fun tokenizeQuery(rawQuery: String): List<String> {
        val normalized = OfflineIslamicData.normalizeArabic(rawQuery).lowercase()
        if (normalized.isBlank()) return emptyList()
        return normalized.split(Regex("\\s+")).filter { it.isNotBlank() }
    }

    /**
     * Returns true if all normalized query tokens match this dhikr's chapter, title, text, or virtue.
     */
    fun matchesQuery(item: ZikrItem, normalizedTokens: List<String>): Boolean {
        if (normalizedTokens.isEmpty()) return true
        val haystack = item.normalizedSearchText.ifBlank {
            OfflineIslamicData.normalizeArabic("${item.categoryName} ${item.title} ${item.text} ${item.virtue}")
                .lowercase()
        }
        return normalizedTokens.all { token -> haystack.contains(token) }
    }

    private fun enrichFallbackCategories(
        raw: LinkedHashMap<String, List<ZikrItem>>
    ): LinkedHashMap<String, List<ZikrItem>> {
        val out = LinkedHashMap<String, List<ZikrItem>>(raw.size)
        raw.forEach { (categoryName, items) ->
            out[categoryName] = items.map { item ->
                item.copy(
                    categoryName = categoryName,
                    normalizedSearchText = OfflineIslamicData.normalizeArabic(
                        "$categoryName ${item.title} ${item.text} ${item.virtue}"
                    ).lowercase()
                )
            }
        }
        return out
    }

    private fun parseAdhkarJson(jsonText: String): LinkedHashMap<String, List<ZikrItem>> = runCatching {
        val root = JSONObject(jsonText)
        val categoriesArr = root.optJSONArray("categories") ?: return@runCatching linkedMapOf()
        val result = LinkedHashMap<String, List<ZikrItem>>(categoriesArr.length())
        for (i in 0 until categoriesArr.length()) {
            runCatching {
                val catObj = categoriesArr.optJSONObject(i) ?: return@runCatching
                val name = catObj.optString("name", "").trim()
                if (name.isEmpty()) return@runCatching
                val itemsArr = catObj.optJSONArray("items") ?: return@runCatching
                val items = ArrayList<ZikrItem>(itemsArr.length())
                for (j in 0 until itemsArr.length()) {
                    runCatching {
                        val itemObj = itemsArr.optJSONObject(j) ?: return@runCatching
                        val id = itemObj.optString("id", "").trim()
                        val title = itemObj.optString("title", "").trim()
                        val text = itemObj.optString("text", "").trim()
                        val virtue = itemObj.optString("virtue", "").trim()
                        val count = itemObj.optInt("count", 1).coerceAtLeast(1)
                        val fajrMaghribCount = if (itemObj.has("fajrMaghribCount")) {
                            itemObj.optInt("fajrMaghribCount", count).coerceAtLeast(1)
                        } else {
                            null
                        }
                        val modesArr = itemObj.optJSONArray("prayerModes")
                        val prayerModes = if (modesArr != null && modesArr.length() > 0) {
                            buildSet {
                                for (k in 0 until modesArr.length()) {
                                    val m = modesArr.optString(k, "").trim()
                                    if (m.isNotEmpty()) add(m)
                                }
                            }
                        } else {
                            emptySet()
                        }
                        if (id.isNotEmpty() && text.isNotEmpty()) {
                            val searchBlob = OfflineIslamicData.normalizeArabic(
                                "$name $title $text $virtue"
                            ).lowercase()
                            items.add(
                                ZikrItem(
                                    id = id,
                                    text = text,
                                    virtue = virtue,
                                    requiredCount = count,
                                    categoryName = name,
                                    title = title,
                                    normalizedSearchText = searchBlob,
                                    prayerModes = prayerModes,
                                    fajrMaghribCount = fajrMaghribCount
                                )
                            )
                        }
                    }
                }
                if (items.isNotEmpty()) {
                    result[name] = items
                }
            }
        }
        result
    }.getOrDefault(linkedMapOf())
}
