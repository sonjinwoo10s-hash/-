package com.example.data.repository

import android.content.Context
import android.os.Build
import com.example.data.model.LibraryBook
import com.example.data.model.LibraryBookReadingState
import com.example.data.model.LibraryCategoryKeys
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Repository for "المكتبة الدينية" (Islamic Digital Library):
 * - Loads bundled `assets/library_books.json` and supports optional remote JSON catalog refresh.
 * - Stores downloaded PDFs safely in `context.filesDir/library/{bookId}.pdf` using atomic
 *   `.pdf.tmp` -> `.pdf` writes with strict `> 20 KB` and `%PDF` header verification.
 * - Persists per-book last-read page and bookmarks in dedicated SharedPreferences.
 */
object IslamicLibraryRepository {

    const val MIN_VALID_PDF_BYTES: Long = 20_480L // 20 KB minimum valid PDF size

    private const val ASSETS_CATALOG_FILE = "library_books.json"
    private const val LIBRARY_DIR_NAME = "library"
    private const val PREVIEW_CACHE_DIR_NAME = "library_preview_cache"
    private const val CACHED_CATALOG_FILENAME = "library_catalog_cache.json"
    private const val READER_PREFS_NAME = "darb_library_reader_prefs"

    private val ARCHIVE_ORG_REGEX = Regex(
        pattern = """^https?://(?:www\.)?archive\.org/(?:download|details|embed)/([^/?#]+)""",
        option = RegexOption.IGNORE_CASE
    )

    private const val DEFAULT_REMOTE_CATALOG_URL =
        "https://raw.githubusercontent.com/sonjinwoo10s-hash/adhan-repo/main/library_books.json"

    private const val BROWSER_USER_AGENT = "Mozilla/5.0 (Linux; Android 13)"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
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

    private val headClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", BROWSER_USER_AGENT)
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    fun getLibraryDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, LIBRARY_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getPreviewCacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, PREVIEW_CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getBookPdfFile(context: Context, bookId: String): File {
        val safeId = sanitizeBookId(bookId)
        return File(getLibraryDir(context), "$safeId.pdf")
    }

    fun getCachedPreviewPdfFile(context: Context, bookId: String): File {
        val safeId = sanitizeBookId(bookId)
        return File(getPreviewCacheDir(context), "$safeId.pdf")
    }

    /**
     * Extracts `<identifier>` from an Archive.org URL (`archive.org/download/<identifier>/...`)
     * and returns `https://archive.org/embed/<identifier>`, or null for non-Archive.org URLs.
     */
    fun extractArchiveOrgEmbedUrl(pdfUrl: String): String? {
        val match = ARCHIVE_ORG_REGEX.find(pdfUrl.trim()) ?: return null
        val identifier = match.groupValues.getOrNull(1)?.trim().orEmpty()
        if (identifier.isEmpty()) return null
        return "https://archive.org/embed/$identifier"
    }

    fun getValidCachedPreviewPdfOrNull(context: Context, bookId: String): File? {
        if (bookId.isBlank()) return null
        val file = getCachedPreviewPdfFile(context, bookId)
        if (!file.exists()) return null
        if (isValidPdfFile(file)) return file
        runCatching { file.delete() }
        return null
    }

    /**
     * Promotes a verified preview PDF from `cacheDir` directly into permanent `filesDir/library/`
     * so saving for offline reading completes immediately without re-downloading.
     */
    suspend fun promoteCachedPreviewToOffline(context: Context, bookId: String): File? =
        withContext(Dispatchers.IO) {
            val cached = getValidCachedPreviewPdfOrNull(context, bookId) ?: return@withContext null
            val target = getBookPdfFile(context, bookId)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.tmp")
            runCatching {
                cached.copyTo(tmp, overwrite = true)
                if (!isValidPdfFile(tmp)) {
                    tmp.delete()
                    return@runCatching null
                }
                atomicMoveFile(tmp, target)
                if (isValidPdfFile(target)) target else null
            }.getOrNull()
        }

    private fun getCachedCatalogFile(context: Context): File {
        return File(getLibraryDir(context), CACHED_CATALOG_FILENAME)
    }

    /**
     * Strictly verifies that [file] exists, is > 20 KB, and starts with a valid `%PDF` header.
     */
    fun isValidPdfFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || !file.canRead()) return false
        if (file.length() <= MIN_VALID_PDF_BYTES) return false
        return try {
            val header = ByteArray(16)
            val bytesRead = FileInputStream(file).use { it.read(header) }
            if (bytesRead < 4) return false
            val prefix = String(header, 0, bytesRead, Charsets.ISO_8859_1)
            prefix.contains("%PDF")
        } catch (_: Exception) {
            false
        }
    }

    fun getValidBookPdfOrNull(context: Context, bookId: String): File? {
        if (bookId.isBlank()) return null
        val file = getBookPdfFile(context, bookId)
        if (!file.exists()) return null
        if (isValidPdfFile(file)) return file
        // Auto-clean corrupted or truncated files
        runCatching { file.delete() }
        return null
    }

    fun getDownloadedBookSizes(context: Context): Map<String, Long> {
        val dir = getLibraryDir(context)
        val files = dir.listFiles() ?: return emptyMap()
        val result = LinkedHashMap<String, Long>()
        files.forEach { file ->
            if (file.isFile && file.name.endsWith(".pdf", ignoreCase = true) && isValidPdfFile(file)) {
                result[file.nameWithoutExtension] = file.length()
            }
        }
        return result
    }

    fun deleteDownloadedBook(context: Context, bookId: String): Boolean {
        val file = getBookPdfFile(context, bookId)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        runCatching { if (tmp.exists()) tmp.delete() }
        return runCatching { if (file.exists()) file.delete() else true }.getOrDefault(false)
    }

    /**
     * Loads the book catalog from the locally cached remote `library_books.json` when available,
     * falling back to bundled `assets/library_books.json` only when offline before first sync.
     */
    suspend fun loadCatalog(context: Context): List<LibraryBook> = withContext(Dispatchers.IO) {
        val remoteCached = runCatching {
            val cacheFile = getCachedCatalogFile(context)
            if (cacheFile.exists() && cacheFile.length() > 10L) {
                parseBooksJson(cacheFile.readText(Charsets.UTF_8))
            } else emptyList()
        }.getOrDefault(emptyList())

        if (remoteCached.isNotEmpty()) return@withContext remoteCached
        loadBundledCatalog(context)
    }

    private fun loadBundledCatalog(context: Context): List<LibraryBook> {
        return runCatching {
            context.applicationContext.assets.open(ASSETS_CATALOG_FILE).bufferedReader(Charsets.UTF_8).use {
                parseBooksJson(it.readText())
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Fresh catalog sync from `adhan-repo/main/library_books.json` with `Cache-Control: no-cache`
     * and `?t=${System.currentTimeMillis() / 300000}`, cached atomically for offline use.
     */
    suspend fun refreshCatalogFromRemote(
        context: Context,
        remoteUrl: String = DEFAULT_REMOTE_CATALOG_URL
    ): Result<List<LibraryBook>> = withContext(Dispatchers.IO) {
        runCatching {
            val cacheBuster = System.currentTimeMillis()
            val cacheBustedUrl = if (remoteUrl.contains("?")) {
                "$remoteUrl&t=$cacheBuster"
            } else {
                "$remoteUrl?t=$cacheBuster"
            }
            val request = Request.Builder()
                .url(cacheBustedUrl)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .header("Pragma", "no-cache")
                .header("User-Agent", BROWSER_USER_AGENT)
                .build()

            val rawJson = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}")
                }
                response.body?.string()?.trim()
                    ?: throw IllegalStateException("Empty catalog response")
            }

            val parsed = parseBooksJson(rawJson)
            if (parsed.isEmpty()) {
                throw IllegalStateException("قائمة الكتب فارغة")
            }

            // Atomically persist fresh remote catalog locally
            val target = getCachedCatalogFile(context)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "$CACHED_CATALOG_FILENAME.tmp")
            tmp.writeText(rawJson, Charsets.UTF_8)
            atomicMoveFile(tmp, target)

            parsed
        }
    }

    /**
     * Performs a lightweight HTTP HEAD request with browser User-Agent and redirect support.
     * Gracefully returns null on 404/405 or any failure so downloads fall back to `book.sizeLabel`
     * and proceed directly with GET.
     */
    suspend fun fetchRemoteFileSizeBytes(pdfUrl: String): Long? = withContext(Dispatchers.IO) {
        val cleanUrl = pdfUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return@withContext null
        runCatching {
            // Pass already-encoded pdfUrl directly without URLEncoder.encode()
            val request = Request.Builder()
                .url(cleanUrl)
                .head()
                .header("User-Agent", BROWSER_USER_AGENT)
                .build()
            headClient.newCall(request).execute().use { response ->
                if (response.code == 404 || response.code == 405 || !response.isSuccessful) {
                    return@use null
                }
                val len = response.header("Content-Length")?.toLongOrNull()
                if (len != null && len > MIN_VALID_PDF_BYTES) len else null
            }
        }.getOrNull()
    }

    /**
     * Atomically downloads a book's PDF into `filesDir/library/{bookId}.pdf` for permanent offline use.
     */
    suspend fun downloadBookPdf(
        context: Context,
        book: LibraryBook,
        isCancelled: () -> Boolean,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<File> = downloadBookPdfToDestination(
        target = getBookPdfFile(context, book.id),
        book = book,
        isCancelled = isCancelled,
        onProgress = onProgress
    )

    /**
     * Atomically downloads a book's PDF into `cacheDir/library_preview_cache/{bookId}.pdf` for
     * instant online reading directly in the native `PdfRenderer` viewer.
     */
    suspend fun downloadBookPdfToCache(
        context: Context,
        book: LibraryBook,
        isCancelled: () -> Boolean,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<File> = downloadBookPdfToDestination(
        target = getCachedPreviewPdfFile(context, book.id),
        book = book,
        isCancelled = isCancelled,
        onProgress = onProgress
    )

    private suspend fun downloadBookPdfToDestination(
        target: File,
        book: LibraryBook,
        isCancelled: () -> Boolean,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val urls = book.allCandidateUrls()
            .filter { it.startsWith("http://") || it.startsWith("https://") }
        if (urls.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("رابط الكتاب غير صالح"))
        }

        var lastError: Throwable? = null
        for (url in urls) {
            if (isCancelled()) {
                return@withContext Result.failure(CancellationException("تم إلغاء التحميل"))
            }
            val attempt = downloadSinglePdf(
                target = target,
                url = url,
                isCancelled = isCancelled,
                onProgress = onProgress
            )
            if (attempt.isSuccess) return@withContext attempt
            val err = attempt.exceptionOrNull()
            if (err is CancellationException) return@withContext attempt
            lastError = err
        }
        Result.failure(lastError ?: IllegalStateException("تعذر تحميل ملف الكتاب"))
    }

    private fun downloadSinglePdf(
        target: File,
        url: String,
        isCancelled: () -> Boolean,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<File> = runCatching {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        if (tmp.exists()) runCatching { tmp.delete() }

        // Pass already-encoded pdfUrl directly to OkHttp without URLEncoder.encode()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/pdf, application/octet-stream;q=0.9, */*;q=0.8")
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("تعذر تحميل الملف (HTTP ${response.code})")
                }
                val contentType = response.header("Content-Type")?.lowercase(Locale.US).orEmpty()
                if (contentType.contains("text/html") ||
                    contentType.contains("text/plain") ||
                    contentType.contains("application/json")
                ) {
                    throw IllegalStateException("الرابط لا يشير إلى ملف PDF صالح")
                }
                val body = response.body ?: throw IllegalStateException("استجابة فارغة من الخادم")
                val totalBytes = body.contentLength()
                var bytesRead = 0L
                var lastReportMs = 0L

                BufferedInputStream(body.byteStream(), 32 * 1024).use { input ->
                    FileOutputStream(tmp).use { fos ->
                        BufferedOutputStream(fos, 32 * 1024).use { bos ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                if (isCancelled()) {
                                    throw CancellationException("تم إلغاء التحميل")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                bos.write(buffer, 0, read)
                                bytesRead += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs >= 120L || (totalBytes > 0L && bytesRead >= totalBytes)) {
                                    lastReportMs = now
                                    onProgress(bytesRead, totalBytes)
                                }
                            }
                            bos.flush()
                        }
                        runCatching { fos.fd.sync() }
                    }
                }
                onProgress(bytesRead, totalBytes)
            }

            if (isCancelled()) {
                runCatching { tmp.delete() }
                throw CancellationException("تم إلغاء التحميل")
            }

            if (!isValidPdfFile(tmp)) {
                runCatching { tmp.delete() }
                throw IllegalStateException("الملف المحمّل تالف أو ليس بصيغة PDF صالحة")
            }

            atomicMoveFile(tmp, target)

            if (!isValidPdfFile(target)) {
                runCatching { target.delete() }
                throw IllegalStateException("تعذر التحقق من ملف PDF بعد الحفظ")
            }
            target
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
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

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    // -------------------------------------------------------------------------
    // Per-Book Last Read Page & Bookmark Persistence
    // -------------------------------------------------------------------------

    private fun readerPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(READER_PREFS_NAME, Context.MODE_PRIVATE)

    fun getReadingState(context: Context, bookId: String): LibraryBookReadingState {
        val prefs = readerPrefs(context)
        val safeId = sanitizeBookId(bookId)
        val lastPage = prefs.getInt("last_page_$safeId", 0).coerceAtLeast(0)
        val bookmarkRaw = prefs.getInt("bookmark_$safeId", -1)
        val totalPages = prefs.getInt("total_pages_$safeId", 0).coerceAtLeast(0)
        return LibraryBookReadingState(
            lastPage = lastPage,
            bookmarkedPage = if (bookmarkRaw >= 0) bookmarkRaw else null,
            totalPages = totalPages
        )
    }

    fun getAllReadingStates(context: Context, bookIds: Collection<String>): Map<String, LibraryBookReadingState> {
        val map = LinkedHashMap<String, LibraryBookReadingState>()
        bookIds.forEach { id ->
            val st = getReadingState(context, id)
            if (st.lastPage > 0 || st.bookmarkedPage != null || st.totalPages > 0) {
                map[id] = st
            }
        }
        return map
    }

    fun saveLastReadPage(context: Context, bookId: String, pageIndex: Int, totalPages: Int) {
        val safeId = sanitizeBookId(bookId)
        readerPrefs(context).edit()
            .putInt("last_page_$safeId", pageIndex.coerceAtLeast(0))
            .apply {
                if (totalPages > 0) putInt("total_pages_$safeId", totalPages)
            }
            .apply()
    }

    fun toggleBookmarkPage(context: Context, bookId: String, pageIndex: Int): Int? {
        val safeId = sanitizeBookId(bookId)
        val prefs = readerPrefs(context)
        val current = prefs.getInt("bookmark_$safeId", -1)
        val next = if (current == pageIndex) -1 else pageIndex.coerceAtLeast(0)
        prefs.edit().putInt("bookmark_$safeId", next).apply()
        return if (next >= 0) next else null
    }

    // -------------------------------------------------------------------------
    // JSON Parsing
    // -------------------------------------------------------------------------

    fun parseBooksJson(rawJson: String): List<LibraryBook> {
        return runCatching {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList()
            val array = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("books")
                        ?: obj.optJSONArray("items")
                        ?: obj.optJSONArray("data")
                        ?: return@runCatching emptyList()
                }
                else -> return@runCatching emptyList()
            }

            val result = mutableListOf<LibraryBook>()
            val seenIds = mutableSetOf<String>()
            for (i in 0 until array.length()) {
                runCatching {
                    val obj = array.optJSONObject(i) ?: return@runCatching
                    val id = sanitizeBookId(obj.optString("id", ""))
                    val title = obj.optString("title", "").trim()
                    val author = obj.optString("author", "").trim()
                    val rawCategory = if (obj.isNull("category")) "" else obj.optString("category", "")
                    val category = LibraryCategoryKeys.normalizeCategory(rawCategory)
                    val description = obj.optString("description", "").trim()
                    val pdfUrl = obj.optString("pdfUrl", obj.optString("pdf_url", "")).trim()
                    val pagesCount = obj.optInt("pagesCount", obj.optInt("pages_count", 0)).coerceAtLeast(0)
                    val sizeLabel = obj.optString("sizeLabel", obj.optString("size_label", "")).trim()

                    val fallbacks = mutableListOf<String>()
                    val fbArr = obj.optJSONArray("fallbackPdfUrls") ?: obj.optJSONArray("fallback_urls")
                    if (fbArr != null) {
                        for (j in 0 until fbArr.length()) {
                            val fb = fbArr.optString(j, "").trim()
                            if (fb.isNotEmpty()) fallbacks.add(fb)
                        }
                    }

                    if (id.isEmpty() || title.isEmpty() || pdfUrl.isEmpty()) return@runCatching
                    if (!seenIds.add(id)) return@runCatching

                    result.add(
                        LibraryBook(
                            id = id,
                            title = title,
                            author = author.ifEmpty { "المكتبة الإسلامية" },
                            category = category,
                            description = description,
                            pdfUrl = pdfUrl,
                            pagesCount = pagesCount,
                            sizeLabel = sizeLabel,
                            fallbackPdfUrls = fallbacks
                        )
                    )
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun mergeCatalogs(primary: List<LibraryBook>, fallback: List<LibraryBook>): List<LibraryBook> {
        val byId = LinkedHashMap<String, LibraryBook>()
        primary.forEach { byId[it.id] = it }
        fallback.forEach { if (!byId.containsKey(it.id)) byId[it.id] = it }
        return byId.values.toList()
    }

    private fun sanitizeBookId(rawId: String): String {
        val cleaned = rawId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "book_item" }
    }
}
