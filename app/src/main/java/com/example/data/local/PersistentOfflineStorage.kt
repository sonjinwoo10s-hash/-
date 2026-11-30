package com.example.data.local

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed class LocalSurahAudioCheck {
    data class Valid(val file: File) : LocalSurahAudioCheck()
    data object Missing : LocalSurahAudioCheck()
    data object CorruptedDeleted : LocalSurahAudioCheck()
}

/**
 * Centralized persistent offline storage rooted strictly inside `context.applicationContext.filesDir`
 * (NEVER `cacheDir` or `externalCacheDir`), organized cleanly into dedicated subfolders:
 *  - `filesDir/offline_quran/`  (Mushaf JSON, timing JSONs, downloaded Surah MP3 recitations)
 *  - `filesDir/offline_tafsir/` (Downloaded offline Tafsir books)
 *  - `filesDir/offline_hadith/` (Downloaded Hadith collections, counts & favorites snapshots)
 *  - `filesDir/offline_adhan/`  (Downloaded Muezzin Adhan MP3 files, catalog & custom audio)
 *
 * Because all user downloads reside inside `filesDir`, clearing the app cache
 * ("مسح ذاكرة التخزين المؤقت") from Android Settings or cleaner apps NEVER deletes them.
 */
object PersistentOfflineStorage {

    const val MIN_VALID_AUDIO_BYTES: Long = 10_240L // 10 KB minimum valid Surah MP3 size

    private const val DIR_QURAN = "offline_quran"
    private const val DIR_QURAN_AUDIO = "audio"
    private const val DIR_QURAN_TIMINGS = "timings"
    private const val DIR_TAFSIR = "offline_tafsir"
    private const val DIR_HADITH = "offline_hadith"
    private const val DIR_ADHAN = "offline_adhan"
    private const val DIR_ADHAN_CUSTOM = "custom"

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun quranDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_QURAN).ensureDir()

    fun quranAudioDir(context: Context): File =
        File(quranDir(context), DIR_QURAN_AUDIO).ensureDir()

    fun quranTimingsDir(context: Context): File =
        File(quranDir(context), DIR_QURAN_TIMINGS).ensureDir()

    fun tafsirDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_TAFSIR).ensureDir()

    fun hadithDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_HADITH).ensureDir()

    fun adhanDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_ADHAN).ensureDir()

    fun adhanCustomDir(context: Context): File =
        File(adhanDir(context), DIR_ADHAN_CUSTOM).ensureDir()

    /**
     * Transparently moves a legacy file from an older path into its organized `filesDir/offline_*`
     * destination on first access so existing users keep all previously downloaded offline data.
     */
    fun migrateFileIfNeeded(legacyFile: File, targetFile: File): File {
        if (!targetFile.exists() && legacyFile.exists() && legacyFile.isFile && legacyFile.length() > 0L) {
            runCatching {
                targetFile.parentFile?.mkdirs()
                if (!legacyFile.renameTo(targetFile)) {
                    legacyFile.copyTo(targetFile, overwrite = true)
                    legacyFile.delete()
                }
            }
        }
        return targetFile
    }

    fun surahAudioKey(reciterId: String, surahNumber: Int): String {
        val safeReciter = sanitizeSegment(reciterId)
        val padded = surahNumber.coerceIn(1, 114).toString().padStart(3, '0')
        return "${safeReciter}_$padded"
    }

    /**
     * Persistent offline Surah MP3 path: `filesDir/offline_quran/audio/{safeReciterId}_{001}.mp3`.
     */
    fun getOfflineSurahAudioFile(context: Context, reciterId: String, surahNumber: Int): File {
        return File(quranAudioDir(context), "${surahAudioKey(reciterId, surahNumber)}.mp3")
    }

    /**
     * Strictly verifies that [file] exists, is > 10 KB, and is NOT an HTML/XML/JSON error page
     * saved accidentally by a broken redirect or CDN error response.
     */
    fun isValidAudioFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || !file.canRead()) return false
        if (file.length() <= MIN_VALID_AUDIO_BYTES) return false
        return try {
            val header = ByteArray(512)
            val bytesRead = FileInputStream(file).use { fis -> fis.read(header) }
            if (bytesRead < 16) return false
            !looksLikeTextOrHtmlError(header, bytesRead)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Validates a downloaded local Surah audio file before playback.
     * If the file exists on disk but is truncated (<= 10 KB) or corrupted/HTML, deletes it
     * automatically and returns [LocalSurahAudioCheck.CorruptedDeleted].
     */
    fun validateOrDeleteCorruptedSurahAudio(
        context: Context,
        reciterId: String,
        surahNumber: Int
    ): LocalSurahAudioCheck {
        val file = getOfflineSurahAudioFile(context, reciterId, surahNumber)
        if (!file.exists()) return LocalSurahAudioCheck.Missing
        if (isValidAudioFile(file)) {
            return LocalSurahAudioCheck.Valid(file)
        }
        runCatching { file.delete() }
        return LocalSurahAudioCheck.CorruptedDeleted
    }

    fun isSurahAudioDownloaded(context: Context, reciterId: String, surahNumber: Int): Boolean {
        val f = getOfflineSurahAudioFile(context, reciterId, surahNumber)
        return isValidAudioFile(f)
    }

    /**
     * Dynamically scans `filesDir/offline_quran/audio/` for all verified (> 10 KB, valid audio)
     * downloaded MP3s and returns their normalized `{safeReciterId}_{001}` keys.
     */
    fun getDownloadedSurahKeys(context: Context): Set<String> {
        val dir = quranAudioDir(context)
        val files = dir.listFiles() ?: return emptySet()
        return files
            .asSequence()
            .filter { it.isFile && it.name.endsWith(".mp3", ignoreCase = true) && isValidAudioFile(it) }
            .map { it.name.removeSuffix(".mp3") }
            .toSet()
    }

    private val headClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Fetches the exact remote audio file size via HTTP `HEAD` (`Content-Length` header).
     * Falls back to a lightweight 1-byte `Range` probe (`Content-Range: bytes 0-0/TOTAL`)
     * if the CDN omits `Content-Length` on `HEAD` requests.
     */
    suspend fun fetchRemoteFileSizeBytes(streamUrl: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val headReq = Request.Builder()
                .url(streamUrl)
                .head()
                .header("Accept-Encoding", "identity")
                .build()
            headClient.newCall(headReq).execute().use { response ->
                if (response.isSuccessful) {
                    val headerLen = response.header("Content-Length")?.trim()?.toLongOrNull()
                    if (headerLen != null && headerLen > 0L) {
                        return@withContext headerLen
                    }
                    val bodyLen = response.body?.contentLength() ?: -1L
                    if (bodyLen > 0L) {
                        return@withContext bodyLen
                    }
                }
            }

            // Secondary lightweight 1-byte Range probe if server omits Content-Length on HEAD
            val rangeReq = Request.Builder()
                .url(streamUrl)
                .get()
                .header("Range", "bytes=0-0")
                .header("Accept-Encoding", "identity")
                .build()
            headClient.newCall(rangeReq).execute().use { response ->
                val contentRange = response.header("Content-Range")
                val totalFromRange = contentRange?.substringAfterLast('/')?.trim()?.toLongOrNull()
                if (totalFromRange != null && totalFromRange > 0L) {
                    return@withContext totalFromRange
                }
                val contentLen = response.header("Content-Length")?.trim()?.toLongOrNull()
                if (contentLen != null && contentLen > 1L) {
                    return@withContext contentLen
                }
            }
            null
        }.getOrNull()
    }

    fun formatFileSizeMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb >= 0.1) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.2f MB", mb.coerceAtLeast(0.05))
        }
    }

    fun estimateSurahSizeBytes(ayahCount: Int): Long {
        val safeAyahs = ayahCount.coerceAtLeast(3)
        // Average 128kbps recitation is ~110 KB per ayah
        return safeAyahs.toLong() * 112_000L
    }

    /**
     * Safe atomic Surah MP3 download into `filesDir/offline_quran/audio/{key}.mp3.tmp`:
     * 1. Rejects non-2xx or HTML/text/JSON Content-Type error responses.
     * 2. Streams directly with an 8 KB buffer, inspecting the opening bytes for HTML error pages.
     * 3. Flushes, fsyncs, and closes streams completely before checking size > 10 KB & audio integrity.
     * 4. Atomically renames `.mp3.tmp` -> `.mp3` so partial files can never be played.
     */
    suspend fun downloadSurahAudioOffline(
        context: Context,
        reciterId: String,
        surahNumber: Int,
        streamUrl: String,
        onProgress: (Float) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        val target = getOfflineSurahAudioFile(context, reciterId, surahNumber)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        runCatching { if (tmp.exists()) tmp.delete() }

        try {
            val request = Request.Builder()
                .url(streamUrl)
                .header("Accept", "audio/mpeg, audio/*;q=0.9, */*;q=0.8")
                .header("Accept-Encoding", "identity")
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("HTTP ${response.code}"))
                }
                val contentType = response.header("Content-Type")?.lowercase(Locale.US).orEmpty()
                if (contentType.contains("text/html") ||
                    contentType.contains("text/plain") ||
                    contentType.contains("application/json") ||
                    contentType.contains("application/xml") ||
                    contentType.contains("text/xml")
                ) {
                    return@withContext Result.failure(IOException("استجابة غير صوتية من الخادم"))
                }

                val body = response.body ?: return@withContext Result.failure(IOException("استجابة فارغة"))
                val expectedBytes = body.contentLength()
                if (expectedBytes in 1L..MIN_VALID_AUDIO_BYTES) {
                    return@withContext Result.failure(IOException("الملف الصوتي غير مكتمل أو تالف"))
                }

                var totalBytes = 0L
                var lastReportedPct = -1
                var checkedOpeningBytes = false

                BufferedInputStream(body.byteStream(), 8 * 1024).use { input ->
                    FileOutputStream(tmp).use { fos ->
                        BufferedOutputStream(fos, 8 * 1024).use { output ->
                            val buffer = ByteArray(8 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                if (!checkedOpeningBytes) {
                                    checkedOpeningBytes = true
                                    if (looksLikeTextOrHtmlError(buffer, read)) {
                                        throw IOException("الخادم أعاد صفحة خطأ بدلاً من الملف الصوتي")
                                    }
                                }
                                output.write(buffer, 0, read)
                                totalBytes += read
                                if (expectedBytes > 0L) {
                                    val pct = ((totalBytes * 100L) / expectedBytes).toInt().coerceIn(0, 100)
                                    if (pct != lastReportedPct) {
                                        lastReportedPct = pct
                                        onProgress(pct / 100f)
                                    }
                                }
                            }
                            output.flush()
                        }
                        runCatching { fos.fd.sync() }
                    }
                }

                if (expectedBytes > MIN_VALID_AUDIO_BYTES && totalBytes < expectedBytes) {
                    runCatching { tmp.delete() }
                    return@withContext Result.failure(IOException("انقطع تحميل السورة قبل اكتماله"))
                }
                if (totalBytes <= MIN_VALID_AUDIO_BYTES || !isValidAudioFile(tmp)) {
                    runCatching { tmp.delete() }
                    return@withContext Result.failure(IOException("ملف السورة تالف أو غير مكتمل"))
                }
                onProgress(1f)
            }

            atomicMoveFile(tmp, target)
            if (!isValidAudioFile(target)) {
                runCatching { target.delete() }
                return@withContext Result.failure(IOException("تعذّر التحقق من سلامة الملف المحفوظ"))
            }
            Result.success(target)
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            Result.failure(e)
        }
    }

    private fun atomicMoveFile(tmp: File, target: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
                return
            } catch (_: Exception) {
                // Fall back to standard replace move if filesystem does not support ATOMIC_MOVE
                try {
                    Files.move(
                        tmp.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                    return
                } catch (_: Exception) {
                    // Fall through to File.renameTo / copy fallback
                }
            }
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    /**
     * Detects HTML/XML/JSON/text error responses disguised as `.mp3` files.
     * Valid MP3 (`ID3` or `0xFF 0xE0..0xFF`), M4A/MP4 (`ftyp`), OGG (`OggS`), WAV (`RIFF`),
     * and FLAC (`fLaC`) files pass immediately.
     */
    private fun looksLikeTextOrHtmlError(bytes: ByteArray, length: Int): Boolean {
        if (length <= 0) return true
        val inspectLen = length.coerceAtMost(512)

        // Fast-path accept known binary audio headers
        if (inspectLen >= 3 &&
            bytes[0] == 'I'.code.toByte() &&
            bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()
        ) {
            return false // ID3v2 MP3 tag
        }
        if (inspectLen >= 2 &&
            (bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xE0) == 0xE0
        ) {
            return false // Raw MPEG audio frame sync
        }
        if (inspectLen >= 4) {
            val magic4 = String(bytes, 0, 4, Charsets.ISO_8859_1)
            if (magic4 == "OggS" || magic4 == "RIFF" || magic4 == "fLaC") {
                return false
            }
        }
        if (inspectLen >= 8 && String(bytes, 4, 4, Charsets.ISO_8859_1) == "ftyp") {
            return false // M4A / MP4 audio container
        }

        // Check if opening text resembles HTML, XML, or JSON error payload
        val snippet = String(bytes, 0, inspectLen, Charsets.UTF_8)
            .trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            .lowercase(Locale.US)

        if (snippet.startsWith("<!doctype") ||
            snippet.startsWith("<html") ||
            snippet.startsWith("<head") ||
            snippet.startsWith("<body") ||
            snippet.startsWith("<?xml") ||
            snippet.startsWith("<error") ||
            snippet.startsWith("{") ||
            snippet.startsWith("[") ||
            snippet.contains("<html") ||
            snippet.contains("<!doctype html") ||
            snippet.contains("<title>") ||
            snippet.contains("404 not found") ||
            snippet.contains("403 forbidden") ||
            snippet.contains("access denied")
        ) {
            return true
        }
        return false
    }

    private fun File.ensureDir(): File {
        if (!exists()) mkdirs()
        return this
    }

    private fun sanitizeSegment(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.ifBlank { "default" }
    }
}
