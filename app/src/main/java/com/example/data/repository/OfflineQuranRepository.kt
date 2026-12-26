package com.example.data.repository

import android.content.Context
import com.example.data.model.SurahSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class MushafPageAyah(
    val surahNumber: Int,
    val surahName: String,
    val numberInSurah: Int,
    val globalNumber: Int,
    val text: String,
    val juz: Int,
    val page: Int,
    val searchText: String = "",
    val rawOriginalText: String = text,
    val lineStart: Int = 0,
    val lineEnd: Int = 0
)

data class MushafSurahBlock(
    val surahNumber: Int,
    val surahName: String,
    val revelationType: String,
    val totalSurahAyahs: Int,
    val startsOnThisPage: Boolean,
    val ayahs: List<MushafPageAyah>
)

data class MushafPageData(
    val pageNumber: Int,
    val primarySurahNumber: Int,
    val primarySurahName: String,
    val juzNumber: Int,
    val blocks: List<MushafSurahBlock>
)

data class OfflineMushafBook(
    val pages: List<MushafPageData>,
    val surahs: List<SurahSummary>,
    val surahStartPages: Map<Int, Int>,
    val juzStartPages: Map<Int, Int>,
    val loadedFromLocalCache: Boolean,
    val editionAttribution: String = OfflineQuranRepository.EDITION_ATTRIBUTION_AR,
    val isOfficialKfgqpcEdition: Boolean = false
) {
    fun findPageForAyah(surahNumber: Int, ayahNumber: Int): Int {
        if (ayahNumber <= 1) {
            return surahStartPages[surahNumber] ?: 1
        }
        for (page in pages) {
            for (block in page.blocks) {
                if (block.surahNumber == surahNumber &&
                    block.ayahs.any { it.numberInSurah == ayahNumber }
                ) {
                    return page.pageNumber
                }
            }
        }
        return surahStartPages[surahNumber] ?: 1
    }

    fun getAyahsForSurah(surahNumber: Int): List<MushafPageAyah> {
        val startIdx = ((surahStartPages[surahNumber] ?: 1) - 1).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        val result = ArrayList<MushafPageAyah>()
        var foundSurah = false
        for (i in startIdx until pages.size) {
            val page = pages[i]
            var matchedOnPage = false
            for (block in page.blocks) {
                if (block.surahNumber == surahNumber) {
                    matchedOnPage = true
                    foundSurah = true
                    result.addAll(block.ayahs)
                }
            }
            if (foundSurah && !matchedOnPage) {
                break
            }
        }
        return result
    }
}

object OfflineQuranRepository {

    const val QURAN_UTHMANI_URL = "https://api.alquran.cloud/v1/quran/quran-uthmani"
    const val KFGQPC_ASSET_FILE = "kfgqpc_hafs_v18.json"
    const val EDITION_ATTRIBUTION_AR = "مجمع الملك فهد لطباعة المصحف الشريف — مصحف المدينة المنورة (حفص عن عاصم v18)"
    const val KFGQPC_EXPECTED_SHA256 = "5d8bb91726e482839d0057633cb1973031e4d706fa9604eea5e08892f20ba140"
    const val KING_FAHD_LOCAL_OVERRIDE_FILE = "king_fahd_mushaf.json"
    const val KING_FAHD_SOURCE_NOTE_AR =
        "يعتمد التطبيق رسمياً على النص الرقمي لمجمع الملك فهد لطباعة المصحف الشريف (رواية حفص عن عاصم — الإصدار 18) مع الخط العثماني الرسمي المطابق دون أي تعديل أو تحريف في الحروف أو التشكيل أو علامات الوقف."
    private const val LOCAL_FILE_NAME = "quran_offline.json"
    private const val ASSET_FILE_NAME = "quran_offline.json"

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    val juzArabicNames: List<String> = listOf(
        "الجزء الأول", "الجزء الثاني", "الجزء الثالث", "الجزء الرابع", "الجزء الخامس",
        "الجزء السادس", "الجزء السابع", "الجزء الثامن", "الجزء التاسع", "الجزء العاشر",
        "الجزء الحادي عشر", "الجزء الثاني عشر", "الجزء الثالث عشر", "الجزء الرابع عشر", "الجزء الخامس عشر",
        "الجزء السادس عشر", "الجزء السابع عشر", "الجزء الثامن عشر", "الجزء التاسع عشر", "الجزء العشرون",
        "الجزء الحادي والعشرون", "الجزء الثاني والعشرون", "الجزء الثالث والعشرون", "الجزء الرابع والعشرون", "الجزء الخامس والعشرون",
        "الجزء السادس والعشرون", "الجزء السابع والعشرون", "الجزء الثامن والعشرون", "الجزء التاسع والعشرون", "الجزء الثلاثون"
    )

    private val medinanSurahNumbers: Set<Int> = setOf(
        2, 3, 4, 5, 8, 9, 13, 22, 24, 33, 47, 48, 49, 55, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 76, 98, 99, 110
    )

    fun getJuzArabicName(juzNumber: Int): String {
        return juzArabicNames.getOrElse(juzNumber - 1) { "الجزء $juzNumber" }
    }

    fun getLocalFile(context: Context): File {
        val target = File(com.example.data.local.PersistentOfflineStorage.quranDir(context), LOCAL_FILE_NAME)
        val legacy = File(context.applicationContext.filesDir, LOCAL_FILE_NAME)
        return com.example.data.local.PersistentOfflineStorage.migrateFileIfNeeded(legacy, target)
    }

    fun isCachedLocally(context: Context): Boolean {
        if (hasAsset(context, KFGQPC_ASSET_FILE)) return true
        val local = getLocalFile(context)
        if (local.exists() && local.length() > 100_000L) return true
        return hasAsset(context, ASSET_FILE_NAME)
    }

    private fun hasAsset(context: Context, assetName: String): Boolean {
        return try {
            context.assets.open(assetName).use { it.available() > 0 }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Loads the official King Fahd Glorious Quran Printing Complex Madinah Mushaf (Hafs 'an Asim v18)
     * strictly preserving every letter, diacritic, stop sign, and verse marker.
     * Priority:
     *  0) Authorized local override in `filesDir/quran/king_fahd_mushaf.json`
     *  1) Bundled official `assets/kfgqpc_hafs_v18.json` (6,236 ayahs, 114 surahs, 604 pages, 30 juz)
     *  2) Existing internal cache `filesDir/quran/quran_offline.json`
     *  3) Legacy bundled `assets/quran_offline.json`
     *  4) Fallback one-time download only if no bundled asset exists.
     */
    suspend fun loadOrDownloadMushaf(
        context: Context,
        onStatus: (String) -> Unit = {}
    ): Result<OfflineMushafBook> = withContext(Dispatchers.IO) {
        try {
            // 0. Optional authorized King Fahd Complex local edition override
            val kingFahdFile = File(com.example.data.local.PersistentOfflineStorage.quranDir(context), KING_FAHD_LOCAL_OVERRIDE_FILE)
            if (kingFahdFile.exists() && kingFahdFile.length() > 100_000L) {
                onStatus("جاري فتح نسخة مصحف المدينة المنورة المحلية...")
                val kfgqParsed = runCatching {
                    val rawText = kingFahdFile.readText(Charsets.UTF_8)
                    parseAnyQuranJson(rawText, loadedFromLocalCache = true, forceKfgqpcAttribution = true)
                }.getOrNull()
                if (kfgqParsed != null && QuranTextIntegrityVerifier.verify(kfgqParsed).isValid) {
                    return@withContext Result.success(kfgqParsed)
                }
            }

            // 1. Official bundled King Fahd Glorious Quran Printing Complex dataset (Hafs v18)
            if (hasAsset(context, KFGQPC_ASSET_FILE)) {
                onStatus("جاري فتح مصحف المدينة المنورة (مجمع الملك فهد)...")
                val kfgqResult = runCatching {
                    val rawBytes = context.assets.open(KFGQPC_ASSET_FILE).use { it.readBytes() }
                    val jsonText = rawBytes.toString(Charsets.UTF_8)
                    val parsed = parseAnyQuranJson(jsonText, loadedFromLocalCache = true, forceKfgqpcAttribution = true)
                    val report = QuranTextIntegrityVerifier.verify(parsed, rawBytes)
                    if (!report.isValid) {
                        throw IOException("فشل التحقق من سلامة النص القرآني: ${report.issues.joinToString()}")
                    }
                    parsed
                }
                if (kfgqResult.isSuccess) {
                    return@withContext kfgqResult
                }
            }

            // 2. Existing internal storage cache
            val localFile = getLocalFile(context)
            if (localFile.exists() && localFile.length() > 100_000L) {
                onStatus("جاري فتح المصحف الشريف أوفلاين...")
                val parsed = runCatching {
                    val jsonText = localFile.readText(Charsets.UTF_8)
                    parseAnyQuranJson(jsonText, loadedFromLocalCache = true)
                }.getOrNull()
                if (parsed != null && parsed.pages.size >= 600) {
                    return@withContext Result.success(parsed)
                }
            }

            // 3. Legacy bundled asset
            if (hasAsset(context, ASSET_FILE_NAME)) {
                onStatus("جاري قراءة المصحف المدمج أوفلاين...")
                val assetResult = runCatching {
                    val jsonText = context.assets.open(ASSET_FILE_NAME).bufferedReader(Charsets.UTF_8).use {
                        it.readText()
                    }
                    jsonText to parseAnyQuranJson(jsonText, loadedFromLocalCache = true)
                }.getOrNull()
                if (assetResult != null && assetResult.second.pages.size >= 600) {
                    runCatching { localFile.writeText(assetResult.first, Charsets.UTF_8) }
                    return@withContext Result.success(assetResult.second)
                }
            }

            // 4. First-launch download fallback if no asset is present
            onStatus("جاري تحميل المصحف الكامل (٦٠٤ صفحة) لمرة واحدة فقط...")
            val request = Request.Builder()
                .url(QURAN_UTHMANI_URL)
                .header("Accept", "application/json")
                .build()

            val downloadedJson = downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }
                response.body?.string() ?: throw IOException("Empty response body")
            }

            val parsed = parseAnyQuranJson(downloadedJson, loadedFromLocalCache = false)
            if (parsed.pages.size < 600) {
                throw IOException("بيانات المصحف غير مكتملة")
            }

            val tmpFile = File(localFile.parentFile, "$LOCAL_FILE_NAME.tmp")
            tmpFile.writeText(downloadedJson, Charsets.UTF_8)
            if (localFile.exists()) localFile.delete()
            if (!tmpFile.renameTo(localFile)) {
                localFile.writeText(downloadedJson, Charsets.UTF_8)
                tmpFile.delete()
            }

            Result.success(parsed.copy(loadedFromLocalCache = true))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Parses either the official KFGQPC JSON array format (`hafsData_v18.json`) or the wrapped
     * `data.surahs` JSON object format. Internal visibility allows JVM unit tests to verify
     * verbatim text integrity directly.
     */
    internal fun parseAnyQuranJson(
        jsonString: String,
        loadedFromLocalCache: Boolean,
        forceKfgqpcAttribution: Boolean = false
    ): OfflineMushafBook {
        val trimmed = jsonString.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return if (trimmed.startsWith("[")) {
            parseKfgqpcArrayJson(trimmed, loadedFromLocalCache)
        } else {
            val parsed = parseCompleteQuranJson(trimmed, loadedFromLocalCache)
            if (forceKfgqpcAttribution) {
                parsed.copy(editionAttribution = EDITION_ATTRIBUTION_AR, isOfficialKfgqpcEdition = true)
            } else {
                parsed
            }
        }
    }

    private data class SurahMeta(
        val number: Int,
        val name: String,
        val englishName: String,
        val revelationType: String,
        var totalAyahs: Int
    )

    /**
     * Parses official King Fahd Glorious Quran Printing Complex JSON array (`hafsData_v18.json`).
     * Preserves every Arabic letter, diacritic, sukoon, small alif, and stop symbol verbatim.
     */
    private fun parseKfgqpcArrayJson(
        jsonString: String,
        loadedFromLocalCache: Boolean
    ): OfflineMushafBook {
        val array = JSONArray(jsonString)
        val pageBuckets = HashMap<Int, MutableList<Pair<SurahMeta, MushafPageAyah>>>(604)
        val surahMetas = LinkedHashMap<Int, SurahMeta>(114)
        val surahStartPages = LinkedHashMap<Int, Int>(114)
        val juzStartPages = LinkedHashMap<Int, Int>(30)

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val globalId = obj.optInt("id", i + 1)
            val sNum = obj.optInt("sora", 0)
            if (sNum !in 1..114) continue
            val ayaNo = obj.optInt("aya_no", 1)
            val pageNum = obj.optInt("page", 1).coerceIn(1, 604)
            val juzNum = obj.optInt("jozz", 1).coerceIn(1, 30)
            val lineStart = obj.optInt("line_start", 0)
            val lineEnd = obj.optInt("line_end", 0)
            val sNameAr = obj.optString("sora_name_ar", "").ifBlank { "سورة $sNum" }
            val sNameEn = obj.optString("sora_name_en", "")
            val rawOriginal = obj.optString("aya_text", "")
            // Presentation layer strips ONLY trailing non-breaking space + verse digit so the ornate
            // UI ayah medallion never duplicates digits; rawOriginalText stays byte-for-byte intact.
            val displayVerbatimText = QuranTextIntegrityVerifier.stripTrailingAyahDigitsOnly(rawOriginal)
            val searchEmlaey = obj.optString("aya_text_emlaey", "")

            val meta = surahMetas.getOrPut(sNum) {
                SurahMeta(
                    number = sNum,
                    name = sNameAr,
                    englishName = sNameEn,
                    revelationType = if (sNum in medinanSurahNumbers) "Medinan" else "Meccan",
                    totalAyahs = 0
                )
            }
            if (ayaNo > meta.totalAyahs) meta.totalAyahs = ayaNo

            if (!surahStartPages.containsKey(sNum)) {
                surahStartPages[sNum] = pageNum
            }
            if (!juzStartPages.containsKey(juzNum)) {
                juzStartPages[juzNum] = pageNum
            }

            val ayah = MushafPageAyah(
                surahNumber = sNum,
                surahName = sNameAr,
                numberInSurah = ayaNo,
                globalNumber = globalId,
                text = displayVerbatimText,
                juz = juzNum,
                page = pageNum,
                searchText = searchEmlaey,
                rawOriginalText = rawOriginal,
                lineStart = lineStart,
                lineEnd = lineEnd
            )
            pageBuckets.getOrPut(pageNum) { ArrayList() }.add(meta to ayah)
        }

        val orderedPages = buildOrderedPages(pageBuckets)
        val surahSummaries = surahMetas.values
            .sortedBy { it.number }
            .map { meta ->
                SurahSummary(
                    number = meta.number,
                    name = meta.name,
                    englishName = meta.englishName,
                    numberOfAyahs = meta.totalAyahs,
                    revelationType = meta.revelationType,
                    startPage = surahStartPages[meta.number] ?: 1
                )
            }

        return OfflineMushafBook(
            pages = orderedPages,
            surahs = surahSummaries,
            surahStartPages = surahStartPages,
            juzStartPages = juzStartPages,
            loadedFromLocalCache = loadedFromLocalCache,
            editionAttribution = EDITION_ATTRIBUTION_AR,
            isOfficialKfgqpcEdition = true
        )
    }

    private fun buildOrderedPages(
        pageBuckets: HashMap<Int, MutableList<Pair<SurahMeta, MushafPageAyah>>>
    ): List<MushafPageData> {
        val orderedPages = ArrayList<MushafPageData>(604)
        for (pageNum in pageBuckets.keys.sorted()) {
            val entries = pageBuckets[pageNum].orEmpty()
            if (entries.isEmpty()) continue

            val blocks = ArrayList<MushafSurahBlock>()
            var currentMeta: SurahMeta? = null
            var currentAyahs = ArrayList<MushafPageAyah>()

            fun flushBlock() {
                val m = currentMeta ?: return
                if (currentAyahs.isEmpty()) return
                val startsHere = currentAyahs.first().numberInSurah == 1
                blocks.add(
                    MushafSurahBlock(
                        surahNumber = m.number,
                        surahName = m.name,
                        revelationType = m.revelationType,
                        totalSurahAyahs = m.totalAyahs,
                        startsOnThisPage = startsHere,
                        ayahs = currentAyahs
                    )
                )
            }

            for ((meta, ayah) in entries) {
                if (currentMeta?.number != meta.number) {
                    flushBlock()
                    currentMeta = meta
                    currentAyahs = ArrayList()
                }
                currentAyahs.add(ayah)
            }
            flushBlock()

            val firstAyah = entries.first().second
            orderedPages.add(
                MushafPageData(
                    pageNumber = pageNum,
                    primarySurahNumber = firstAyah.surahNumber,
                    primarySurahName = firstAyah.surahName,
                    juzNumber = firstAyah.juz,
                    blocks = blocks
                )
            )
        }
        return orderedPages
    }

    private val bismillahPrefixes = listOf(
        "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
        "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
        "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
        "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
    )

    private fun stripLeadingBasmalahIfNeeded(
        surahNumber: Int,
        numberInSurah: Int,
        rawText: String
    ): String {
        if (surahNumber == 1 || surahNumber == 9 || numberInSurah != 1) {
            return rawText.trim()
        }
        val trimmed = rawText.trimStart('\uFEFF', ' ', '\n', '\r')
        for (prefix in bismillahPrefixes) {
            if (trimmed.startsWith(prefix)) {
                return trimmed.removePrefix(prefix).trim()
            }
        }
        val words = trimmed.split(Regex("\\s+"))
        if (words.size > 4) {
            val firstFour = words.take(4).joinToString(" ")
            val normalized = firstFour
                .replace(Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]"), "")
                .replace('ٱ', 'ا')
            if (normalized == "بسم الله الرحمن الرحيم") {
                return words.drop(4).joinToString(" ").trim()
            }
        }
        return trimmed
    }

    private fun parseCompleteQuranJson(
        jsonString: String,
        loadedFromLocalCache: Boolean
    ): OfflineMushafBook {
        val root = JSONObject(jsonString)
        val dataObj = root.optJSONObject("data") ?: root
        val surahsArray = dataObj.optJSONArray("surahs")
            ?: throw IOException("تنسيق ملف المصحف غير صالح")

        val pageBuckets = HashMap<Int, MutableList<Pair<SurahMeta, MushafPageAyah>>>(604)
        val surahSummaries = ArrayList<SurahSummary>(114)
        val surahStartPages = LinkedHashMap<Int, Int>(114)
        val juzStartPages = LinkedHashMap<Int, Int>(30)

        for (i in 0 until surahsArray.length()) {
            val sObj = surahsArray.optJSONObject(i) ?: continue
            val sNum = sObj.optInt("number", i + 1)
            val sName = sObj.optString("name", "").ifBlank { "سورة $sNum" }
            val sEnglish = sObj.optString("englishName", "")
            val sRevType = sObj.optString("revelationType", "Meccan")
            val ayahsArray = sObj.optJSONArray("ayahs") ?: continue
            val totalAyahs = ayahsArray.length()

            val meta = SurahMeta(
                number = sNum,
                name = sName,
                englishName = sEnglish,
                revelationType = sRevType,
                totalAyahs = totalAyahs
            )

            var firstPageOfSurah = 1

            for (j in 0 until totalAyahs) {
                val aObj = ayahsArray.optJSONObject(j) ?: continue
                val globalNum = aObj.optInt("number", 0)
                val numInSurah = aObj.optInt("numberInSurah", j + 1)
                val pageNum = aObj.optInt("page", 1).coerceIn(1, 604)
                val juzNum = aObj.optInt("juz", 1).coerceIn(1, 30)
                val rawText = aObj.optString("text", "")
                val cleanedText = stripLeadingBasmalahIfNeeded(
                    surahNumber = sNum,
                    numberInSurah = numInSurah,
                    rawText = rawText
                )

                if (j == 0) {
                    firstPageOfSurah = pageNum
                    surahStartPages[sNum] = pageNum
                }
                if (!juzStartPages.containsKey(juzNum)) {
                    juzStartPages[juzNum] = pageNum
                }

                val ayah = MushafPageAyah(
                    surahNumber = sNum,
                    surahName = sName,
                    numberInSurah = numInSurah,
                    globalNumber = globalNum,
                    text = cleanedText,
                    juz = juzNum,
                    page = pageNum,
                    rawOriginalText = rawText
                )
                pageBuckets.getOrPut(pageNum) { ArrayList() }.add(meta to ayah)
            }

            surahSummaries.add(
                SurahSummary(
                    number = sNum,
                    name = sName,
                    englishName = sEnglish,
                    numberOfAyahs = totalAyahs,
                    revelationType = sRevType,
                    startPage = firstPageOfSurah
                )
            )
        }

        val orderedPages = buildOrderedPages(pageBuckets)

        return OfflineMushafBook(
            pages = orderedPages,
            surahs = surahSummaries,
            surahStartPages = surahStartPages,
            juzStartPages = juzStartPages,
            loadedFromLocalCache = loadedFromLocalCache,
            editionAttribution = "مصحف المدينة المنورة — حفص عن عاصم (الرسم العثماني)",
            isOfficialKfgqpcEdition = false
        )
    }
}
