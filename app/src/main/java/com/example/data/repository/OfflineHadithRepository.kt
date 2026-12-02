package com.example.data.repository

import android.content.Context
import android.os.Build
import android.util.JsonReader
import android.util.JsonToken
import com.example.data.local.HadithLibraryData
import com.example.data.model.HadithBookCollection
import com.example.data.model.HadithBookItem
import com.example.data.model.HadithChapters
import com.example.data.model.HadithSection
import com.example.data.model.LibraryHadith
import com.example.data.model.OfflineHadithBookMeta
import com.example.data.model.ParsedHadithBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Offline-first repository for "موسوعة الحديث الشريف" connected exclusively to our `adhan-repo`:
 * - Catalog Index: `https://raw.githubusercontent.com/sonjinwoo10s-hash/adhan-repo/main/hadith/hadith_index.json`
 * - Primary Book JSON: `https://raw.githubusercontent.com/sonjinwoo10s-hash/adhan-repo/main/hadith/{slug}.min.json`
 * - Fallback CDN Mirror: `https://cdn.jsdelivr.net/gh/sonjinwoo10s-hash/adhan-repo@main/hadith/{slug}.min.json`
 * - Local Atomic Cache: `context.filesDir/hadith/{slug}.min.json`
 */
object OfflineHadithRepository {

    const val HADITH_INDEX_RAW_URL =
        "https://raw.githubusercontent.com/sonjinwoo10s-hash/adhan-repo/main/hadith/hadith_index.json"
    private const val HADITH_INDEX_CDN_URL =
        "https://cdn.jsdelivr.net/gh/sonjinwoo10s-hash/adhan-repo@main/hadith/hadith_index.json"

    private const val HADITH_RAW_BASE_URL =
        "https://raw.githubusercontent.com/sonjinwoo10s-hash/adhan-repo/main/hadith/"
    private const val HADITH_CDN_BASE_URL =
        "https://cdn.jsdelivr.net/gh/sonjinwoo10s-hash/adhan-repo@main/hadith/"

    private const val BROWSER_USER_AGENT = "Mozilla/5.0 (Linux; Android 13)"
    private const val HADITH_DIR_NAME = "hadith"
    private const val INDEX_CACHE_FILE = "hadith_index.json"
    private const val META_COUNTS_FILE = "hadith_meta_counts.json"
    private const val FAVORITES_SNAPSHOT_FILE = "hadith_favorites.json"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", BROWSER_USER_AGENT)
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    // Low-RAM memory cache: cleared immediately when leaving a book/screen
    private val memoryCache = ConcurrentHashMap<String, ParsedHadithBook>()

    fun clearMemoryCache() {
        memoryCache.clear()
    }

    fun getHadithDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, HADITH_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun sanitizeSlug(slug: String): String {
        val cleaned = slug.trim()
            .removeSuffix(".min.json")
            .removeSuffix(".json")
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.ifBlank { "hadith_book" }
    }

    /**
     * Exact persistent offline book path: `context.filesDir/hadith/{slug}.min.json`.
     */
    fun getLocalBookFile(context: Context, slug: String): File {
        val safeSlug = sanitizeSlug(slug)
        return File(getHadithDir(context), "$safeSlug.min.json")
    }

    private fun getIndexCacheFile(context: Context): File =
        File(getHadithDir(context), INDEX_CACHE_FILE)

    private fun getMetaCountsFile(context: Context): File =
        File(getHadithDir(context), META_COUNTS_FILE)

    private fun getFavoritesFile(context: Context): File {
        val target = File(getHadithDir(context), FAVORITES_SNAPSHOT_FILE)
        val legacy = File(
            com.example.data.local.PersistentOfflineStorage.hadithDir(context),
            FAVORITES_SNAPSHOT_FILE
        )
        return com.example.data.local.PersistentOfflineStorage.migrateFileIfNeeded(legacy, target)
    }

    /**
     * Safely cleans up legacy removed book files without touching user favorites or downloaded books.
     */
    fun cleanupLegacyRemovedBooks(context: Context) {
        val removedIds = listOf("riyadussalihin")
        for (legacyId in removedIds) {
            runCatching {
                val fileName = "hadith_${legacyId}.json"
                val oldDirFile = File(com.example.data.local.PersistentOfflineStorage.hadithDir(context), fileName)
                if (oldDirFile.exists()) oldDirFile.delete()
                val rootFile = File(context.applicationContext.filesDir, fileName)
                if (rootFile.exists()) rootFile.delete()
            }
        }
    }

    /**
     * Builds our own repository URLs exclusively for a book's `{slug}.min.json`:
     * 1. Primary: `https://raw.githubusercontent.com/sonjinwoo10s-hash/adhan-repo/main/hadith/{slug}.min.json`
     * 2. Index-specified `url` (only if it points to `sonjinwoo10s-hash/adhan-repo`)
     * 3. Fallback CDN Mirror: `https://cdn.jsdelivr.net/gh/sonjinwoo10s-hash/adhan-repo@main/hadith/{slug}.min.json`
     */
    private fun candidateBookUrls(book: HadithBookItem): List<String> {
        val safeSlug = sanitizeSlug(book.slug)
        val primaryRaw = "${HADITH_RAW_BASE_URL}$safeSlug.min.json"
        val fallbackCdn = "${HADITH_CDN_BASE_URL}$safeSlug.min.json"
        val indexUrl = book.url.trim()
        return buildList {
            add(primaryRaw)
            if (indexUrl.startsWith("https://") &&
                indexUrl.contains("sonjinwoo10s-hash/adhan-repo", ignoreCase = true)
            ) {
                add(indexUrl)
            }
            add(fallbackCdn)
        }.distinct()
    }

    // -------------------------------------------------------------------------
    // Dynamic Hadith Catalog (`hadith_index.json`)
    // -------------------------------------------------------------------------

    suspend fun loadCachedCatalog(context: Context): List<HadithBookItem> = withContext(Dispatchers.IO) {
        val cacheFile = getIndexCacheFile(context)
        if (cacheFile.exists() && cacheFile.length() > 10L) {
            val cached = runCatching { parseIndexJson(cacheFile.readText(Charsets.UTF_8)) }
                .getOrDefault(emptyList())
            if (cached.isNotEmpty()) return@withContext cached
        }
        HadithBookItem.DEFAULT_FALLBACK_CATALOG
    }

    suspend fun refreshCatalogFromRemote(context: Context): Result<List<HadithBookItem>> =
        withContext(Dispatchers.IO) {
            val cacheBucket = System.currentTimeMillis() / 300_000L
            val indexUrls = listOf(
                "$HADITH_INDEX_RAW_URL?t=$cacheBucket",
                "$HADITH_INDEX_CDN_URL?t=$cacheBucket"
            )
            var lastError: Throwable? = null

            for (url in indexUrls) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("Accept", "application/json")
                        .header("Cache-Control", "no-cache")
                        .header("User-Agent", BROWSER_USER_AGENT)
                        .build()

                    val rawJson = httpClient.newCall(req).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IOException("HTTP ${response.code}")
                        }
                        response.body?.string()?.trim()
                            ?: throw IOException("استجابة فارغة من فهرس الحديث")
                    }

                    val parsed = parseIndexJson(rawJson)
                    if (parsed.isEmpty()) {
                        throw IOException("فهرس كتب الحديث فارغ")
                    }

                    val target = getIndexCacheFile(context)
                    target.parentFile?.mkdirs()
                    val tmp = File(target.parentFile, "$INDEX_CACHE_FILE.tmp")
                    tmp.writeText(rawJson, Charsets.UTF_8)
                    atomicMoveFile(tmp, target)

                    return@withContext Result.success(parsed)
                } catch (e: Exception) {
                    lastError = e
                }
            }

            Result.failure(lastError ?: IOException("تعذّر تحديث فهرس كتب الحديث"))
        }

    fun parseIndexJson(rawJson: String): List<HadithBookItem> {
        return runCatching {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList()
            val array = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("books")
                        ?: obj.optJSONArray("items")
                        ?: obj.optJSONArray("hadith")
                        ?: obj.optJSONArray("data")
                        ?: return@runCatching emptyList()
                }
                else -> return@runCatching emptyList()
            }

            val fallbackByNorm = HadithBookItem.DEFAULT_FALLBACK_CATALOG.associateBy { it.normalizedId }
            val result = mutableListOf<HadithBookItem>()
            val seenSlugs = mutableSetOf<String>()

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val rawSlug = obj.optString("slug", obj.optString("id", "")).trim()
                val cleanSlug = sanitizeSlug(rawSlug)
                val title = obj.optString("title", obj.optString("arabicTitle", "")).trim()
                if (rawSlug.isEmpty() || title.isEmpty()) continue
                if (!seenSlugs.add(cleanSlug)) continue

                val normId = cleanSlug.lowercase().removePrefix("ara-")
                val fb = fallbackByNorm[normId]

                val author = obj.optString("author", "").trim()
                    .ifEmpty { fb?.author ?: "من كتب السنة النبوية" }
                val sizeLabel = obj.optString("sizeLabel", obj.optString("size_label", "")).trim()
                    .ifEmpty { fb?.sizeLabel.orEmpty() }
                val url = obj.optString("url", "").trim()
                val subtitle = obj.optString("subtitle", obj.optString("description", "")).trim()
                    .ifEmpty { fb?.subtitle.orEmpty() }
                val expectedCount = obj.optInt("count", obj.optInt("expectedCount", fb?.expectedCount ?: 0))
                    .coerceAtLeast(0)

                result.add(
                    HadithBookItem(
                        slug = cleanSlug,
                        title = title,
                        author = author,
                        sizeLabel = sizeLabel,
                        url = url,
                        subtitle = subtitle,
                        expectedCount = expectedCount
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    // -------------------------------------------------------------------------
    // Offline Status & Atomic Download (`context.filesDir/hadith/{slug}.min.json`)
    // -------------------------------------------------------------------------

    fun isBookDownloaded(context: Context, book: HadithBookItem): Boolean {
        val file = getLocalBookFile(context, book.slug)
        return file.exists() && file.length() > 1_024L
    }

    fun getAllBookStatuses(
        context: Context,
        books: List<HadithBookItem>
    ): Map<String, OfflineHadithBookMeta> {
        val savedCounts = readSavedCounts(context)
        return books.associate { book ->
            val file = getLocalBookFile(context, book.slug)
            val downloaded = file.exists() && file.length() > 1_024L
            val count = if (downloaded) {
                memoryCache[book.slug]?.hadiths?.size
                    ?: savedCounts[book.slug]
                    ?: book.expectedCount
            } else {
                book.expectedCount
            }
            book.slug to OfflineHadithBookMeta(
                bookSlug = book.slug,
                isDownloaded = downloaded,
                actualCount = count,
                fileSizeBytes = if (downloaded) file.length() else 0L
            )
        }
    }

    /**
     * Normalizes Arabic text for accurate offline search without harakat/tashkeel,
     * and converts Arabic-Indic digits (٠-٩) to ASCII (0-9) for Hadith number search.
     */
    fun normalizeArabicForSearch(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u0610'..'\u061A',
                in '\u064B'..'\u065F',
                '\u0670',
                in '\u06D6'..'\u06ED',
                '\u0640' -> Unit // Strip diacritics / harakat / tatweel
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ى' -> sb.append('ي')
                '٠' -> sb.append('0')
                '١' -> sb.append('1')
                '٢' -> sb.append('2')
                '٣' -> sb.append('3')
                '٤' -> sb.append('4')
                '٥' -> sb.append('5')
                '٦' -> sb.append('6')
                '٧' -> sb.append('7')
                '٨' -> sb.append('8')
                '٩' -> sb.append('9')
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString().trim()
    }

    /**
     * Downloads a Hadith book JSON from our `adhan-repo` (raw primary + jsDelivr mirror)
     * and atomically saves it to `context.filesDir/hadith/{slug}.min.json`.
     */
    suspend fun downloadBookOffline(
        context: Context,
        book: HadithBookItem,
        onProgress: (Float) -> Unit
    ): Result<ParsedHadithBook> = withContext(Dispatchers.IO) {
        val targetFile = getLocalBookFile(context, book.slug)
        targetFile.parentFile?.mkdirs()
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")

        val urls = candidateBookUrls(book)
        val estimatedBytes = parseSizeLabelToBytes(book.sizeLabel) ?: 4_500_000L
        var lastError: Throwable? = null

        for (url in urls) {
            try {
                if (tmpFile.exists()) tmpFile.delete()
                onProgress(0.02f)

                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", BROWSER_USER_AGENT)
                    .build()

                var httpFailureMsg: String? = null
                httpClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) {
                        httpFailureMsg = "تعذّر تحميل ${book.title} (رمز ${response.code})"
                        return@use
                    }
                    val body = response.body
                    if (body == null) {
                        httpFailureMsg = "استجابة فارغة من الخادم"
                        return@use
                    }

                    val contentLength = body.contentLength()
                    val totalEstimate = if (contentLength > 0L) contentLength else estimatedBytes
                    var bytesReadTotal = 0L
                    var lastReported = 0.02f

                    BufferedInputStream(body.byteStream(), 32 * 1024).use { input ->
                        FileOutputStream(tmpFile).use { fos ->
                            BufferedOutputStream(fos, 32 * 1024).use { output ->
                                val buffer = ByteArray(32 * 1024)
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    bytesReadTotal += read
                                    val fraction = (bytesReadTotal.toFloat() / totalEstimate.toFloat())
                                        .coerceIn(0.02f, 0.86f)
                                    if (fraction - lastReported >= 0.02f) {
                                        lastReported = fraction
                                        onProgress(fraction)
                                    }
                                }
                                output.flush()
                            }
                            runCatching { fos.fd.sync() }
                        }
                    }
                }

                if (httpFailureMsg != null) {
                    lastError = IOException(httpFailureMsg)
                    continue
                }

                if (!tmpFile.exists() || tmpFile.length() < 128L) {
                    lastError = IOException("الملف المحمّل فارغ أو غير مكتمل")
                    continue
                }

                onProgress(0.90f)
                val parsed = runCatching { parseHadithJsonFile(tmpFile, book) }
                    .getOrElse { parseErr ->
                        lastError = IOException(
                            "تعذّر تحليل بيانات ${book.title}: ${parseErr.localizedMessage ?: "تنسيق غير صالح"}"
                        )
                        ParsedHadithBook(emptyList(), emptyList())
                    }

                if (parsed.hadiths.isEmpty()) {
                    runCatching { tmpFile.delete() }
                    if (lastError == null) {
                        lastError = IOException("لم يُعثر على أحاديث صالحة داخل ملف ${book.title}")
                    }
                    continue
                }

                onProgress(0.96f)
                atomicMoveFile(tmpFile, targetFile)

                memoryCache[book.slug] = parsed
                saveBookCount(context, book.slug, parsed.hadiths.size)
                onProgress(1.0f)
                return@withContext Result.success(parsed)
            } catch (e: Exception) {
                runCatching { tmpFile.delete() }
                lastError = e
            }
        }

        runCatching { tmpFile.delete() }
        Result.failure(
            lastError ?: IOException("تعذّر تحميل ${book.title}، تأكد من الاتصال بالإنترنت ثم حاول مجدداً")
        )
    }

    /**
     * Loads a downloaded Hadith book strictly from internal storage (`filesDir/hadith/{slug}.min.json`).
     */
    suspend fun loadBookFromLocalStorage(
        context: Context,
        book: HadithBookItem
    ): Result<ParsedHadithBook> = withContext(Dispatchers.IO) {
        memoryCache[book.slug]?.let { cached ->
            if (cached.hadiths.isNotEmpty()) return@withContext Result.success(cached)
        }

        val localFile = getLocalBookFile(context, book.slug)
        if (!localFile.exists() || localFile.length() <= 1_024L) {
            return@withContext Result.failure(IOException("الكتاب غير محمّل بعد"))
        }

        return@withContext try {
            val parsed = parseHadithJsonFile(localFile, book)
            if (parsed.hadiths.isEmpty()) {
                Result.failure(IOException("الملف المحلي تالف، يرجى إعادة التحميل"))
            } else {
                memoryCache[book.slug] = parsed
                saveBookCount(context, book.slug, parsed.hadiths.size)
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Deletes the offline JSON file for a book to free internal storage.
     */
    suspend fun deleteBookOffline(
        context: Context,
        book: HadithBookItem
    ): Boolean = withContext(Dispatchers.IO) {
        memoryCache.remove(book.slug)
        removeBookCount(context, book.slug)
        val file = getLocalBookFile(context, book.slug)
        if (file.exists()) file.delete() else true
    }

    // -------------------------------------------------------------------------
    // Streaming JSON Parser (`metadata.sections` + `hadiths`)
    // -------------------------------------------------------------------------

    private fun parseHadithJsonFile(file: File, book: HadithBookItem): ParsedHadithBook {
        val sectionsMap = LinkedHashMap<String, String>()
        val rawEntries = ArrayList<RawHadithEntry>(book.expectedCount.coerceAtLeast(64))

        InputStreamReader(BufferedInputStream(FileInputStream(file), 32 * 1024), Charsets.UTF_8).use { isr ->
            JsonReader(isr).use { reader ->
                reader.isLenient = true
                when (reader.peek()) {
                    JsonToken.BEGIN_OBJECT -> {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "metadata" -> readMetadataSections(reader, sectionsMap)
                                "hadiths", "data", "items" -> readHadithsArray(reader, rawEntries)
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                    }
                    JsonToken.BEGIN_ARRAY -> {
                        readHadithsArray(reader, rawEntries)
                    }
                    else -> return ParsedHadithBook(emptyList(), emptyList())
                }
            }
        }

        val offlineEnrichment = HadithLibraryData.offlineForBookSlug(book.slug).associateBy { it.number }
        val seenUids = HashSet<String>(rawEntries.size)
        val sectionCounts = LinkedHashMap<String, Int>()
        val hadiths = ArrayList<LibraryHadith>(rawEntries.size)

        rawEntries.forEachIndexed { idx, raw ->
            val cleanedText = raw.text.trim()
            if (cleanedText.isEmpty()) return@forEachIndexed
            val num = if (raw.hadithNumber > 0) raw.hadithNumber else (idx + 1)
            val arNum = if (raw.arabicNumber > 0) raw.arabicNumber else num
            var uid = "${book.slug}_$num"
            if (!seenUids.add(uid)) {
                uid = "${book.slug}_${num}_$idx"
                seenUids.add(uid)
            }

            val secKey = raw.refBook?.trim().orEmpty()
            val secTitle = if (secKey.isNotEmpty()) sectionsMap[secKey].orEmpty().trim() else ""
            if (secKey.isNotEmpty()) {
                sectionCounts[secKey] = (sectionCounts[secKey] ?: 0) + 1
            }

            val enrichment = offlineEnrichment[num]
            val title = enrichment?.title?.takeIf { it.isNotBlank() } ?: secTitle
            val narrator = enrichment?.narrator.orEmpty()
            val chapter = secTitle.ifBlank {
                enrichment?.chapter ?: HadithChapters.classifyChapter(cleanedText, secTitle)
            }
            val explanation = enrichment?.explanation.orEmpty()

            val searchBlob = normalizeArabicForSearch("$num $arNum $secTitle $title $narrator $cleanedText")
            hadiths.add(
                LibraryHadith(
                    uid = uid,
                    bookSlug = book.slug,
                    bookTitle = book.title,
                    number = num,
                    arabicNumber = arNum,
                    sectionNumber = secKey,
                    sectionTitle = secTitle,
                    referenceBook = raw.refBookInt,
                    referenceHadith = raw.refHadithInt,
                    chapter = chapter,
                    title = title,
                    narrator = narrator,
                    text = cleanedText,
                    explanation = explanation,
                    source = "${book.title} • حديث رقم $arNum",
                    normalizedSearchText = searchBlob
                )
            )
        }

        // Build ordered chapter/section list from metadata.sections + actual counts
        val orderedSections = buildList {
            sectionsMap.entries
                .sortedWith(compareBy<Map.Entry<String, String>> { it.key.toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it.key })
                .forEach { (secNum, secTitle) ->
                    val count = sectionCounts[secNum] ?: 0
                    if (secTitle.isNotBlank() && count > 0) {
                        add(HadithSection(number = secNum, title = secTitle, hadithCount = count))
                    }
                }
            // Include any referenced section numbers that had hadiths even if metadata omitted a title
            sectionCounts.entries
                .sortedWith(compareBy<Map.Entry<String, Int>> { it.key.toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it.key })
                .forEach { (secNum, count) ->
                    if (count > 0 && none { it.number == secNum }) {
                        val fallbackTitle = sectionsMap[secNum]?.takeIf { it.isNotBlank() }
                            ?: if (secNum == "0") "مقدمة وأحاديث عامة" else "الباب رقم $secNum"
                        add(HadithSection(number = secNum, title = fallbackTitle, hadithCount = count))
                    }
                }
        }

        return ParsedHadithBook(
            sections = orderedSections,
            hadiths = hadiths
        )
    }

    private data class RawHadithEntry(
        val hadithNumber: Int,
        val arabicNumber: Int,
        val text: String,
        val refBook: String?,
        val refBookInt: Int,
        val refHadithInt: Int
    )

    private fun readMetadataSections(reader: JsonReader, sectionsMap: MutableMap<String, String>) {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return
        }
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            if (name == "sections") {
                when (reader.peek()) {
                    JsonToken.BEGIN_OBJECT -> {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            val key = reader.nextName().trim()
                            if (reader.peek() == JsonToken.STRING) {
                                val value = reader.nextString().trim()
                                if (value.isNotEmpty()) sectionsMap[key] = value
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                    }
                    JsonToken.BEGIN_ARRAY -> {
                        var idx = 0
                        reader.beginArray()
                        while (reader.hasNext()) {
                            if (reader.peek() == JsonToken.STRING) {
                                val value = reader.nextString().trim()
                                if (value.isNotEmpty()) sectionsMap[idx.toString()] = value
                            } else {
                                reader.skipValue()
                            }
                            idx++
                        }
                        reader.endArray()
                    }
                    else -> reader.skipValue()
                }
            } else {
                reader.skipValue()
            }
        }
        reader.endObject()
    }

    private fun readHadithsArray(reader: JsonReader, out: MutableList<RawHadithEntry>) {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            reader.skipValue()
            return
        }
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue()
                continue
            }
            var hadithNum = 0
            var arabicNum = 0
            var text = ""
            var refBook: String? = null
            var refBookInt = 0
            var refHadithInt = 0

            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "hadithnumber", "number", "id" -> {
                        val v = readLenientInt(reader)
                        if (hadithNum == 0 && v > 0) hadithNum = v
                    }
                    "arabicnumber" -> arabicNum = readLenientInt(reader)
                    "text", "arab", "arabic" -> {
                        val candidate = if (reader.peek() == JsonToken.STRING) reader.nextString() else {
                            reader.skipValue(); ""
                        }
                        if (text.isBlank() && candidate.isNotBlank()) text = candidate
                    }
                    "reference" -> {
                        if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "book" -> {
                                        when (reader.peek()) {
                                            JsonToken.NUMBER -> {
                                                val v = runCatching { reader.nextDouble().toInt() }.getOrDefault(0)
                                                refBookInt = v
                                                refBook = v.toString()
                                            }
                                            JsonToken.STRING -> {
                                                val s = reader.nextString().trim()
                                                refBook = s
                                                refBookInt = s.toIntOrNull() ?: 0
                                            }
                                            else -> reader.skipValue()
                                        }
                                    }
                                    "hadith" -> {
                                        refHadithInt = readLenientInt(reader)
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                        } else {
                            reader.skipValue()
                        }
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()

            val effectiveNumber = if (hadithNum > 0) hadithNum else arabicNum
            val effectiveArabic = if (arabicNum > 0) arabicNum else effectiveNumber
            if (text.isNotBlank()) {
                out.add(
                    RawHadithEntry(
                        hadithNumber = effectiveNumber,
                        arabicNumber = effectiveArabic,
                        text = text,
                        refBook = refBook,
                        refBookInt = refBookInt,
                        refHadithInt = refHadithInt
                    )
                )
            }
        }
        reader.endArray()
    }

    private fun readLenientInt(reader: JsonReader): Int {
        return when (reader.peek()) {
            JsonToken.NUMBER -> runCatching { reader.nextDouble().toInt() }.getOrDefault(0)
            JsonToken.STRING -> runCatching {
                val raw = reader.nextString().trim()
                raw.toDoubleOrNull()?.toInt()
                    ?: Regex("\\d+").find(raw)?.value?.toIntOrNull()
                    ?: 0
            }.getOrDefault(0)
            else -> {
                reader.skipValue()
                0
            }
        }
    }

    private fun parseSizeLabelToBytes(sizeLabel: String): Long? {
        val clean = sizeLabel.trim().uppercase(Locale.US)
        if (clean.isEmpty()) return null
        val number = Regex("""[\d.]+""").find(clean)?.value?.toDoubleOrNull() ?: return null
        return when {
            clean.contains("MB") -> (number * 1024.0 * 1024.0).toLong()
            clean.contains("KB") -> (number * 1024.0).toLong()
            else -> null
        }
    }

    private fun atomicMoveFile(tmp: File, target: File) {
        val moved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
                true
            }.getOrElse {
                runCatching {
                    Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    true
                }.getOrDefault(false)
            }
        } else {
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
        if (!moved) {
            tmp.copyTo(target, overwrite = true)
            runCatching { tmp.delete() }
        }
    }

    // ---- Lightweight persisted counts index ----

    private fun readSavedCounts(context: Context): Map<String, Int> {
        val f = getMetaCountsFile(context)
        if (!f.exists()) return emptyMap()
        return runCatching {
            val obj = JSONObject(f.readText(Charsets.UTF_8))
            val map = HashMap<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optInt(k, 0)
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun saveBookCount(context: Context, bookSlug: String, count: Int) {
        runCatching {
            val f = getMetaCountsFile(context)
            val obj = if (f.exists()) {
                runCatching { JSONObject(f.readText(Charsets.UTF_8)) }.getOrDefault(JSONObject())
            } else {
                JSONObject()
            }
            obj.put(bookSlug, count)
            f.writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    private fun removeBookCount(context: Context, bookSlug: String) {
        runCatching {
            val f = getMetaCountsFile(context)
            if (!f.exists()) return
            val obj = JSONObject(f.readText(Charsets.UTF_8))
            obj.remove(bookSlug)
            f.writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    // ---- Offline Favorites Snapshot Persistence (always instant on Favorites tab) ----

    suspend fun loadSavedFavorites(context: Context): List<LibraryHadith> = withContext(Dispatchers.IO) {
        val f = getFavoritesFile(context)
        if (!f.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(f.readText(Charsets.UTF_8))
            val list = ArrayList<LibraryHadith>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val bookSlug = obj.optString("bookSlug", obj.optString("bookId", "")).trim()
                if (bookSlug.isEmpty()) continue
                val fallbackTitle = HadithBookCollection.fromSlugOrId(bookSlug)?.arabicTitle ?: "الحديث الشريف"
                val bookTitle = obj.optString("bookTitle", "").trim().ifEmpty { fallbackTitle }
                val num = obj.optInt("number", 0)
                val arNum = obj.optInt("arabicNumber", num).takeIf { it > 0 } ?: num
                val text = obj.optString("text", "")
                if (text.isBlank()) continue
                val title = obj.optString("title", "")
                val narrator = obj.optString("narrator", "")
                val sectionNumber = obj.optString("sectionNumber", "")
                val sectionTitle = obj.optString("sectionTitle", "")
                list.add(
                    LibraryHadith(
                        uid = obj.optString("uid", "${bookSlug}_$num"),
                        bookSlug = bookSlug,
                        bookTitle = bookTitle,
                        number = num,
                        arabicNumber = arNum,
                        sectionNumber = sectionNumber,
                        sectionTitle = sectionTitle,
                        referenceBook = obj.optInt("referenceBook", 0),
                        referenceHadith = obj.optInt("referenceHadith", 0),
                        chapter = obj.optString("chapter", HadithChapters.GENERAL),
                        title = title,
                        narrator = narrator,
                        text = text,
                        explanation = obj.optString("explanation", ""),
                        source = obj.optString("source", "$bookTitle • حديث رقم $arNum"),
                        normalizedSearchText = normalizeArabicForSearch("$num $arNum $bookTitle $sectionTitle $title $narrator $text")
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    suspend fun saveFavorites(context: Context, favorites: List<LibraryHadith>) = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray()
            favorites.forEach { h ->
                arr.put(
                    JSONObject().apply {
                        put("uid", h.uid)
                        put("bookSlug", h.bookSlug)
                        put("bookTitle", h.bookTitle)
                        put("number", h.number)
                        put("arabicNumber", h.arabicNumber)
                        put("sectionNumber", h.sectionNumber)
                        put("sectionTitle", h.sectionTitle)
                        put("referenceBook", h.referenceBook)
                        put("referenceHadith", h.referenceHadith)
                        put("chapter", h.chapter)
                        put("title", h.title)
                        put("narrator", h.narrator)
                        put("text", h.text)
                        put("explanation", h.explanation)
                        put("source", h.source)
                    }
                )
            }
            val target = getFavoritesFile(context)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "$FAVORITES_SNAPSHOT_FILE.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            atomicMoveFile(tmp, target)
        }
    }

    fun formatFileSizeArabic(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = bytes / 1024.0
        return if (kb < 1024.0) {
            String.format(Locale.US, "%.0f KB", kb)
        } else {
            String.format(Locale.US, "%.1f MB", kb / 1024.0)
        }
    }
}
