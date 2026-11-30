package com.example.data.repository

import android.content.Context
import com.example.data.local.OfflineIslamicData
import com.example.data.model.HisnCategory
import com.example.data.model.PostPrayerMode
import com.example.data.model.ZikrItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * 100% offline Hisn Al-Muslim (حصن المسلم) Adhkar loader backed by:
 * - `assets/hisn_almuslim.json`: complete 132-chapter authentic Hisn Al-Muslim dataset.
 * - `assets/adhkar.json`: dedicated separated Morning, Evening, and auto-detected Post-Prayer chapters.
 *
 * Parses asynchronously on [Dispatchers.IO] and caches in memory for instant navigation and
 * real-time diacritic-insensitive Arabic search across all 130+ categories and dhikr texts.
 */
object OfflineAdhkarRepository {

    private const val HISN_ASSET_FILE = "hisn_almuslim.json"
    private const val LEGACY_ADHKAR_ASSET_FILE = "adhkar.json"

    const val KEY_MORNING = "morning"
    const val KEY_EVENING = "evening"
    const val KEY_SLEEP = "hisn_2"
    const val KEY_WAKEUP = "hisn_3"
    const val KEY_POST_PRAYER = "hisn_27"

    const val MORNING_TITLE = "أذكار الصباح"
    const val EVENING_TITLE = "أذكار المساء"
    const val POST_PRAYER_TITLE = "أذكار بعد السلام من الصلاة المفروضة"
    const val POST_PRAYER_CATEGORY_NAME = POST_PRAYER_TITLE

    private const val LEGACY_POST_PRAYER_NAME = "أذكار بعد الصلاة"
    private val EXTRA_DIACRITICS_REGEX = Regex("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
    private val PUNCTUATION_NOISE_REGEX = Regex("[()\\[\\]﴿﴾«»\"'،؛:.!؟*\\-]+")

    @Volatile
    private var cachedHisnCategories: List<HisnCategory>? = null

    suspend fun loadHisnCategories(context: Context): List<HisnCategory> {
        cachedHisnCategories?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedHisnCategories?.let { return@withContext it }

            val appAssets = context.applicationContext.assets

            val hisnFromAsset = runCatching {
                val jsonText = appAssets.open(HISN_ASSET_FILE)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parseHisnAlMuslimJson(jsonText)
            }.getOrDefault(emptyList())

            val curatedFromAsset = runCatching {
                val jsonText = appAssets.open(LEGACY_ADHKAR_ASSET_FILE)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parseCuratedAdhkarJson(jsonText)
            }.getOrDefault(linkedMapOf())

            val combined = buildUnifiedCategoryList(
                hisnRawCategories = hisnFromAsset,
                curatedMap = curatedFromAsset
            )

            val finalResult = if (combined.isNotEmpty()) {
                combined
            } else {
                buildFallbackCategories(OfflineIslamicData.azkarCategories)
            }

            cachedHisnCategories = finalResult
            finalResult
        }
    }

    fun clearMemoryCache() {
        cachedHisnCategories = null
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

    fun resolveCategoryItems(category: HisnCategory, mode: PostPrayerMode): List<ZikrItem> {
        return if (category.isPostPrayer) {
            resolvePostPrayerItems(category.items, mode)
        } else {
            category.items
        }
    }

    /**
     * Normalizes Arabic text for diacritic-insensitive search:
     * removes tashkeel/Quranic marks, normalizes alef variants (أ/إ/آ/ٱ -> ا),
     * taa marbuta (ة -> ه), alef maqsura (ى -> ي), and hamza carriers (ؤ -> و, ئ -> ي).
     */
    fun normalizeArabicForSearch(raw: String): String {
        if (raw.isBlank()) return ""
        val base = OfflineIslamicData.normalizeArabic(raw)
        return base
            .replace(EXTRA_DIACRITICS_REGEX, "")
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .replace(PUNCTUATION_NOISE_REGEX, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }

    /**
     * Splits a user query into normalized Arabic search tokens (diacritic & hamza insensitive).
     */
    fun tokenizeQuery(rawQuery: String): List<String> {
        val normalized = normalizeArabicForSearch(rawQuery)
        if (normalized.isBlank()) return emptyList()
        return normalized.split(" ").filter { it.isNotBlank() }
    }

    /**
     * Returns true if all normalized query tokens match this dhikr's chapter, title, text, or virtue.
     */
    fun matchesQuery(item: ZikrItem, normalizedTokens: List<String>): Boolean {
        if (normalizedTokens.isEmpty()) return true
        val haystack = item.normalizedSearchText.ifBlank {
            normalizeArabicForSearch("${item.categoryName} ${item.title} ${item.text} ${item.virtue}")
        }
        return normalizedTokens.all { token -> haystack.contains(token) }
    }

    fun matchesCategoryTitle(category: HisnCategory, normalizedTokens: List<String>): Boolean {
        if (normalizedTokens.isEmpty()) return true
        val haystack = category.normalizedTitle.ifBlank { normalizeArabicForSearch(category.title) }
        return normalizedTokens.all { token -> haystack.contains(token) }
    }

    fun matchesCategoryOrItems(category: HisnCategory, normalizedTokens: List<String>): Boolean {
        if (normalizedTokens.isEmpty()) return true
        if (matchesCategoryTitle(category, normalizedTokens)) return true
        return category.items.any { matchesQuery(it, normalizedTokens) }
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
     * Builds the unified list of 130+ categories:
     * - Dedicated separated Morning Adhkar ("أذكار الصباح") and Evening Adhkar ("أذكار المساء")
     * - Sleep ("أذكار النوم") and Waking Up ("أذكار الاستيقاظ من النوم") from `hisn_almuslim.json`
     * - Post-Prayer Adhkar ("أذكار بعد السلام من الصلاة المفروضة") with automatic Fajr/Maghrib/Other mode
     * - Complete Hisn Al-Muslim chapters (all 132 chapters from `hisn_almuslim.json`)
     */
    private fun buildUnifiedCategoryList(
        hisnRawCategories: List<HisnCategory>,
        curatedMap: LinkedHashMap<String, List<ZikrItem>>
    ): List<HisnCategory> {
        val result = ArrayList<HisnCategory>(hisnRawCategories.size + 4)
        val byKey = hisnRawCategories.associateBy { it.key }
        val consumedKeys = mutableSetOf<String>()

        // 1. Morning Adhkar (complete vocalized separated set from adhkar.json)
        val morningItems = curatedMap[MORNING_TITLE]
        if (!morningItems.isNullOrEmpty()) {
            val mapped = morningItems.map { item ->
                item.copy(
                    categoryName = MORNING_TITLE,
                    categoryKey = KEY_MORNING,
                    normalizedSearchText = normalizeArabicForSearch(
                        "$MORNING_TITLE ${item.title} ${item.text} ${item.virtue}"
                    )
                )
            }
            result.add(
                HisnCategory(
                    key = KEY_MORNING,
                    id = 1001,
                    title = MORNING_TITLE,
                    items = mapped,
                    normalizedTitle = normalizeArabicForSearch(MORNING_TITLE),
                    isPostPrayer = false
                )
            )
        }

        // 2. Evening Adhkar (complete vocalized separated set from adhkar.json)
        val eveningItems = curatedMap[EVENING_TITLE]
        if (!eveningItems.isNullOrEmpty()) {
            val mapped = eveningItems.map { item ->
                item.copy(
                    categoryName = EVENING_TITLE,
                    categoryKey = KEY_EVENING,
                    normalizedSearchText = normalizeArabicForSearch(
                        "$EVENING_TITLE ${item.title} ${item.text} ${item.virtue}"
                    )
                )
            }
            result.add(
                HisnCategory(
                    key = KEY_EVENING,
                    id = 1002,
                    title = EVENING_TITLE,
                    items = mapped,
                    normalizedTitle = normalizeArabicForSearch(EVENING_TITLE),
                    isPostPrayer = false
                )
            )
        }

        // 3. Sleep Adhkar (from hisn_almuslim.json id=2)
        byKey[KEY_SLEEP]?.let { sleepCat ->
            result.add(sleepCat)
            consumedKeys.add(KEY_SLEEP)
        }

        // 4. Waking Up Adhkar (from hisn_almuslim.json id=3)
        byKey[KEY_WAKEUP]?.let { wakeupCat ->
            result.add(wakeupCat)
            consumedKeys.add(KEY_WAKEUP)
        }

        // 5. Post-Prayer Adhkar (auto Fajr/Maghrib/Other mode from adhkar.json, falling back to hisn_27)
        val curatedPostPrayer = curatedMap[LEGACY_POST_PRAYER_NAME]
        val rawHisnPostPrayer = byKey[KEY_POST_PRAYER]
        val postPrayerItems = when {
            !curatedPostPrayer.isNullOrEmpty() -> curatedPostPrayer.map { item ->
                item.copy(
                    categoryName = POST_PRAYER_TITLE,
                    categoryKey = KEY_POST_PRAYER,
                    normalizedSearchText = normalizeArabicForSearch(
                        "$POST_PRAYER_TITLE ${item.title} ${item.text} ${item.virtue}"
                    )
                )
            }
            rawHisnPostPrayer != null -> rawHisnPostPrayer.items.map { item ->
                item.copy(
                    categoryName = POST_PRAYER_TITLE,
                    categoryKey = KEY_POST_PRAYER
                )
            }
            else -> emptyList()
        }
        if (postPrayerItems.isNotEmpty()) {
            result.add(
                HisnCategory(
                    key = KEY_POST_PRAYER,
                    id = 27,
                    title = POST_PRAYER_TITLE,
                    items = postPrayerItems,
                    normalizedTitle = normalizeArabicForSearch(
                        "$POST_PRAYER_TITLE أذكار بعد الصلاة الأذكار بعد السلام من الصلاة"
                    ),
                    isPostPrayer = !curatedPostPrayer.isNullOrEmpty()
                )
            )
            consumedKeys.add(KEY_POST_PRAYER)
        }

        // 6. All remaining authentic chapters from hisn_almuslim.json (in original Hisn Al-Muslim order)
        for (cat in hisnRawCategories) {
            if (cat.key !in consumedKeys) {
                result.add(cat)
            }
        }

        return result
    }

    /**
     * Parses `assets/hisn_almuslim.json` where root is a JSONArray of:
     * `{ "id": Int, "category": String, "array": [ { "id": Int, "text": String, "count": Int } ] }`
     * Gracefully ignores any extra fields (such as `audio`, `filename`) and safely handles missing fields.
     */
    private fun parseHisnAlMuslimJson(jsonText: String): List<HisnCategory> = runCatching {
        val rootArray = JSONArray(jsonText)
        val categories = ArrayList<HisnCategory>(rootArray.length())
        for (i in 0 until rootArray.length()) {
            runCatching {
                val catObj = rootArray.optJSONObject(i) ?: return@runCatching
                val catId = catObj.optInt("id", i + 1)
                val catTitle = catObj.optString("category", "").trim()
                if (catTitle.isEmpty()) return@runCatching
                val catKey = "hisn_$catId"
                val itemsArr = catObj.optJSONArray("array") ?: return@runCatching
                val items = ArrayList<ZikrItem>(itemsArr.length())

                for (j in 0 until itemsArr.length()) {
                    runCatching {
                        val itemObj = itemsArr.optJSONObject(j) ?: return@runCatching
                        val itemId = itemObj.optInt("id", j + 1)
                        val rawText = itemObj.optString("text", "").trim()
                        if (rawText.isEmpty()) return@runCatching
                        val cleanedText = rawText
                            .replace(Regex("[ \\t]+"), " ")
                            .trim()
                        val count = itemObj.optInt("count", 1).coerceAtLeast(1)
                        val globalItemId = "${catKey}_$itemId"
                        val normalizedSearch = normalizeArabicForSearch("$catTitle $cleanedText")
                        items.add(
                            ZikrItem(
                                id = globalItemId,
                                text = cleanedText,
                                virtue = "",
                                requiredCount = count,
                                categoryName = catTitle,
                                title = "",
                                normalizedSearchText = normalizedSearch,
                                categoryKey = catKey
                            )
                        )
                    }
                }

                if (items.isNotEmpty()) {
                    categories.add(
                        HisnCategory(
                            key = catKey,
                            id = catId,
                            title = catTitle,
                            items = items,
                            normalizedTitle = normalizeArabicForSearch(catTitle),
                            isPostPrayer = false
                        )
                    )
                }
            }
        }
        categories
    }.getOrDefault(emptyList())

    private fun parseCuratedAdhkarJson(jsonText: String): LinkedHashMap<String, List<ZikrItem>> = runCatching {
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
                            val searchBlob = normalizeArabicForSearch("$name $title $text $virtue")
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

    private fun buildFallbackCategories(
        raw: LinkedHashMap<String, List<ZikrItem>>
    ): List<HisnCategory> {
        var idx = 1
        return raw.entries.map { (name, items) ->
            val key = when (name) {
                MORNING_TITLE -> KEY_MORNING
                EVENING_TITLE -> KEY_EVENING
                LEGACY_POST_PRAYER_NAME -> KEY_POST_PRAYER
                else -> "fallback_${idx}"
            }
            val mapped = items.map { item ->
                item.copy(
                    categoryName = name,
                    categoryKey = key,
                    normalizedSearchText = normalizeArabicForSearch("$name ${item.title} ${item.text} ${item.virtue}")
                )
            }
            HisnCategory(
                key = key,
                id = idx++,
                title = name,
                items = mapped,
                normalizedTitle = normalizeArabicForSearch(name),
                isPostPrayer = (key == KEY_POST_PRAYER)
            )
        }
    }
}
