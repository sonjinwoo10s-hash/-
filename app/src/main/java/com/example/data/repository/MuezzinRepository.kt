package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.data.local.OfflineIslamicData
import com.example.data.local.PersistentOfflineStorage
import com.example.data.model.MuezzinItem
import com.example.data.model.MuezzinRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Manages syncing the Muezzin Library from the remote GitHub JSON repository,
 * caching the JSON catalog in internal storage (`muezzins_cache.json`),
 * and downloading/serving individual Adhan MP3 files in `filesDir/adhan/{id}.mp3`
 * for 100% offline playback.
 */
object MuezzinRepository {

    val DEFAULT_MUEZZIN_REPO_URL: String
        get() = com.example.security.SecureConfigVault.muezzinsEndpoint

    private const val CATALOG_FILENAME = "muezzins.json"
    private const val LEGACY_CACHE_JSON_FILENAME = "muezzins_cache.json"
    private const val ADHAN_CACHE_DIR = "adhan"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun getCatalogCacheFile(context: Context): File {
        val appCtx = context.applicationContext
        val target = File(appCtx.filesDir, CATALOG_FILENAME)
        if (!target.exists() || target.length() <= 2L) {
            val legacyInAdhanDir = File(
                com.example.data.local.PersistentOfflineStorage.adhanDir(appCtx),
                LEGACY_CACHE_JSON_FILENAME
            )
            val legacyInFilesDir = File(appCtx.filesDir, LEGACY_CACHE_JSON_FILENAME)
            if (legacyInAdhanDir.exists() && legacyInAdhanDir.length() > 2L) {
                com.example.data.local.PersistentOfflineStorage.migrateFileIfNeeded(legacyInAdhanDir, target)
            } else if (legacyInFilesDir.exists() && legacyInFilesDir.length() > 2L) {
                com.example.data.local.PersistentOfflineStorage.migrateFileIfNeeded(legacyInFilesDir, target)
            }
        }
        return target
    }

    fun hasCatalogCache(context: Context): Boolean {
        val file = getCatalogCacheFile(context)
        if (file.exists() && file.length() > 2L) return true
        return runCatching {
            context.applicationContext.assets.open(CATALOG_FILENAME).use { true }
        }.getOrDefault(false)
    }

    fun getAdhanCacheDir(context: Context): File =
        com.example.data.local.PersistentOfflineStorage.adhanDir(context)

    /**
     * Returns the exact offline cached MP3 file path: `offline_adhan/adhan_{id}.mp3`.
     * Seamlessly migrates legacy `{id}.mp3` files from earlier versions so users keep cached files.
     */
    fun getCachedAdhanFile(context: Context, muezzinId: String): File {
        val safeId = sanitizeId(muezzinId)
        val dir = getAdhanCacheDir(context)
        val target = File(dir, "adhan_$safeId.mp3")
        val legacySameDir = File(dir, "$safeId.mp3")
        val legacyOldDir = File(File(context.applicationContext.filesDir, ADHAN_CACHE_DIR), "$safeId.mp3")
        if (!target.exists() || target.length() == 0L) {
            if (legacySameDir.exists() && legacySameDir.length() > 0L) {
                return com.example.data.local.PersistentOfflineStorage.migrateFileIfNeeded(legacySameDir, target)
            }
            if (legacyOldDir.exists() && legacyOldDir.length() > 0L) {
                return com.example.data.local.PersistentOfflineStorage.migrateFileIfNeeded(legacyOldDir, target)
            }
        }
        return target
    }

    fun isNetworkAvailable(context: Context): Boolean {
        return runCatching {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching true
            val network = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
        }.getOrDefault(true)
    }

    /**
     * Returns the verified offline cached MP3 file if it exists, is > 10 KB, and is valid audio.
     * Automatically deletes truncated or corrupted HTML error files.
     */
    fun getValidCachedAdhanFileOrNull(context: Context, muezzinId: String): File? {
        if (muezzinId.isBlank()) return null
        val file = getCachedAdhanFile(context, muezzinId)
        if (!file.exists()) return null
        if (PersistentOfflineStorage.isValidAudioFile(file)) {
            return file
        }
        runCatching { file.delete() }
        return null
    }

    fun isAdhanCached(context: Context, muezzinId: String): Boolean {
        return getValidCachedAdhanFileOrNull(context, muezzinId) != null
    }

    fun getAllCachedAdhanIds(context: Context): Set<String> {
        val legacyDir = File(context.applicationContext.filesDir, ADHAN_CACHE_DIR)
        val newDir = getAdhanCacheDir(context)
        if (legacyDir.exists() && legacyDir.isDirectory) {
            legacyDir.listFiles()
                ?.filter {
                    it.isFile &&
                        it.extension.equals("mp3", ignoreCase = true) &&
                        PersistentOfflineStorage.isValidAudioFile(it)
                }
                ?.forEach { legacy ->
                    val baseName = legacy.nameWithoutExtension.removePrefix("adhan_")
                    PersistentOfflineStorage.migrateFileIfNeeded(
                        legacy,
                        File(newDir, "adhan_$baseName.mp3")
                    )
                }
        }
        if (!newDir.exists() || !newDir.isDirectory) return emptySet()
        return newDir.listFiles()
            ?.asSequence()
            ?.filter {
                it.isFile &&
                    it.extension.equals("mp3", ignoreCase = true) &&
                    PersistentOfflineStorage.isValidAudioFile(it)
            }
            ?.map { file ->
                val rawName = file.nameWithoutExtension
                if (rawName.startsWith("adhan_")) rawName.removePrefix("adhan_") else rawName
            }
            ?.toSet()
            .orEmpty()
    }

    fun deleteCachedAdhan(context: Context, muezzinId: String) {
        if (muezzinId.isBlank()) return
        runCatching {
            val safeId = sanitizeId(muezzinId)
            val dir = getAdhanCacheDir(context)
            File(dir, "adhan_$safeId.mp3").takeIf { it.exists() }?.delete()
            File(dir, "$safeId.mp3").takeIf { it.exists() }?.delete()
        }
    }

    /**
     * Loads the cached GitHub JSON catalog from `context.filesDir/muezzins.json`,
     * falling back to bundled `assets/muezzins.json` if absent or invalid.
     */
    suspend fun loadCachedCatalog(context: Context): List<MuezzinItem> = withContext(Dispatchers.IO) {
        val fromFilesDir = runCatching {
            val file = getCatalogCacheFile(context)
            if (file.exists() && file.length() > 2L) {
                parseMuezzinJsonArray(file.readText(Charsets.UTF_8))
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (fromFilesDir.isNotEmpty()) return@withContext fromFilesDir
        loadBundledAssetsCatalog(context)
    }

    suspend fun loadBundledAssetsCatalog(context: Context): List<MuezzinItem> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.applicationContext.assets.open(CATALOG_FILENAME)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            parseMuezzinJsonArray(raw)
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches the JSON array from [repoUrl] bypassing all HTTP/CDN caches,
     * validates & parses it, atomically saves it to `context.filesDir/muezzins.json`,
     * and returns the parsed [MuezzinItem] list.
     */
    suspend fun syncCatalogFromRemote(
        context: Context,
        repoUrl: String = DEFAULT_MUEZZIN_REPO_URL
    ): Result<List<MuezzinItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val separator = if (repoUrl.contains("?")) "&" else "?"
            val cacheBustedUrl = "$repoUrl${separator}v=${System.currentTimeMillis()}"

            val request = Request.Builder()
                .url(cacheBustedUrl)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .header("Pragma", "no-cache")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                .build()

            val bodyString = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}")
                }
                response.body?.string()?.trim()
                    ?: throw IllegalStateException("استجابة فارغة من الخادم")
            }

            val parsed = parseMuezzinJsonArray(bodyString)
            if (parsed.isEmpty()) {
                throw IllegalStateException("القائمة المستلمة فارغة أو غير صالحة")
            }

            // Atomically write to context.filesDir/muezzins.json
            val target = getCatalogCacheFile(context)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "$CATALOG_FILENAME.tmp")
            if (tmp.exists()) runCatching { tmp.delete() }
            tmp.writeText(bodyString, Charsets.UTF_8)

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
                target.writeText(bodyString, Charsets.UTF_8)
                runCatching { tmp.delete() }
            }

            parsed
        }
    }

    /**
     * Atomically downloads a Muezzin's MP3 from [candidateUrls] into `filesDir/offline_adhan/adhan_{id}.mp3`.
     * Writes to a `.tmp` file, flushes & syncs to disk, validates size > 10 KB and non-HTML header,
     * and atomically renames to the final `.mp3` destination.
     */
    suspend fun downloadAdhanMp3(
        context: Context,
        muezzinId: String,
        candidateUrls: List<String>
    ): Result<File> = withContext(Dispatchers.IO) {
        val urls = candidateUrls
            .map { it.trim() }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .distinct()
        if (urls.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("رابط غير صالح"))
        }

        var lastError: Throwable? = null
        for (url in urls) {
            val attempt = downloadSingleAdhanMp3(context, muezzinId, url)
            if (attempt.isSuccess) return@withContext attempt
            lastError = attempt.exceptionOrNull()
        }
        Result.failure(lastError ?: IllegalStateException("فشل تنزيل ملف الصوت"))
    }

    /**
     * Downloads a Muezzin's MP3 from [url] directly into internal storage using atomic `.tmp` -> `.mp3`.
     */
    suspend fun downloadAdhanMp3(
        context: Context,
        muezzinId: String,
        url: String
    ): Result<File> = downloadAdhanMp3(context, muezzinId, listOf(url))

    private fun downloadSingleAdhanMp3(
        context: Context,
        muezzinId: String,
        cleanUrl: String
    ): Result<File> = runCatching {
        val request = Request.Builder()
            .url(cleanUrl)
            .header("Accept", "audio/mpeg, audio/*;q=0.9, application/octet-stream;q=0.8")
            .build()

        val target = getCachedAdhanFile(context, muezzinId)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        if (tmp.exists()) runCatching { tmp.delete() }

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}")
                }
                val contentType = response.header("Content-Type")?.lowercase(Locale.US).orEmpty()
                if (contentType.contains("text/html") ||
                    contentType.contains("text/plain") ||
                    contentType.contains("application/json") ||
                    contentType.contains("application/xml")
                ) {
                    throw IllegalStateException("استجابة غير صوتية ($contentType)")
                }
                val body = response.body ?: throw IllegalStateException("ملف فارغ")
                BufferedInputStream(body.byteStream(), 16 * 1024).use { input ->
                    FileOutputStream(tmp).use { fos ->
                        BufferedOutputStream(fos, 16 * 1024).use { bos ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                bos.write(buffer, 0, read)
                            }
                            bos.flush()
                        }
                        runCatching { fos.fd.sync() }
                    }
                }
            }

            if (!PersistentOfflineStorage.isValidAudioFile(tmp)) {
                runCatching { tmp.delete() }
                throw IllegalStateException("ملف الصوت تالف أو غير مكتمل")
            }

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

            if (!PersistentOfflineStorage.isValidAudioFile(target)) {
                runCatching { target.delete() }
                throw IllegalStateException("تعذر التحقق من ملف الصوت المحفوظ")
            }
            target
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
        }
    }

    /**
     * Parses a JSON array (or wrapped object with `muezzins`/`data`/`items`/`recordings`)
     * supporting both:
     * - New schema: `id`, `muezzin`, `title`, `source`, `url`
     * - Legacy schema: `id`, `name`, `region`, `subtitle`, `isFajr`, `url`
     */
    fun parseMuezzinJsonArray(rawJson: String): List<MuezzinItem> {
        return runCatching {
            val trimmed = rawJson.trim().removePrefix("\uFEFF")
            if (trimmed.isEmpty()) return@runCatching emptyList()
            val jsonArray = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val root = JSONObject(trimmed)
                    root.optJSONArray("muezzins")
                        ?: root.optJSONArray("data")
                        ?: root.optJSONArray("items")
                        ?: root.optJSONArray("recordings")
                        ?: return@runCatching emptyList()
                }
                else -> return@runCatching emptyList()
            }
            val result = mutableListOf<MuezzinItem>()
            val seenIds = mutableSetOf<String>()

            for (i in 0 until jsonArray.length()) {
                runCatching {
                    val obj = jsonArray.optJSONObject(i) ?: return@runCatching
                    val muezzinName = firstNonBlank(obj, "muezzin", "name", "reciter")
                    val title = firstNonBlank(obj, "title", "subtitle", "label", "description")
                    val source = firstNonBlank(obj, "source", "region", "country", "location", "category")
                    val url = firstNonBlank(obj, "url", "audioUrl", "audio_url", "mp3", "link")
                    val rawId = firstNonBlank(obj, "id", "slug")

                    val displayName = muezzinName.ifBlank { title }
                    if (displayName.isEmpty()) return@runCatching

                    val id = rawId.ifBlank {
                        "muezzin_${i}_${abs((displayName + url).hashCode())}"
                    }
                    if (!seenIds.add(id)) return@runCatching

                    val fallbackUrls = mutableListOf<String>()
                    val fallbackArr = obj.optJSONArray("fallbackUrls") ?: obj.optJSONArray("fallback_urls")
                    if (fallbackArr != null) {
                        for (j in 0 until fallbackArr.length()) {
                            val fb = fallbackArr.optString(j, "").trim()
                            if (fb.isNotEmpty() && fb != url) fallbackUrls.add(fb)
                        }
                    }

                    val combinedMeta = "$source $title $muezzinName"
                    val normalizedMeta = OfflineIslamicData.normalizeArabic(combinedMeta)
                    val isFajrFlag = obj.optBoolean("isFajr", false) ||
                        obj.optBoolean("is_fajr", false) ||
                        obj.optBoolean("fajr", false) ||
                        normalizedMeta.contains("فجر") ||
                        combinedMeta.lowercase(Locale.US).contains("fajr")

                    val mappedRegion = mapRegionToEnum(combinedMeta, isFajrFlag)
                    val subtitle = when {
                        title.isNotEmpty() && source.isNotEmpty() -> when {
                            title == source || title.contains(source) -> title
                            source.contains(title) -> source
                            else -> "$title • $source"
                        }
                        title.isNotEmpty() -> title
                        source.isNotEmpty() && source != mappedRegion.name -> {
                            if (isFajrFlag && !OfflineIslamicData.normalizeArabic(source).contains("فجر")) {
                                "أذان الفجر • $source"
                            } else {
                                source
                            }
                        }
                        isFajrFlag -> "أذان الفجر — الصلاة خير من النوم"
                        else -> mappedRegion.label
                    }

                    result.add(
                        MuezzinItem(
                            id = id,
                            name = displayName,
                            subtitle = subtitle,
                            region = mappedRegion.name,
                            primaryUrl = url,
                            fallbackUrls = fallbackUrls,
                            isFajr = isFajrFlag || mappedRegion == MuezzinRegion.FAJR,
                            isCustom = false
                        )
                    )
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun firstNonBlank(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            if (!obj.has(key) || obj.isNull(key)) continue
            val value = obj.optString(key, "").trim()
            if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun mapRegionToEnum(rawRegion: String, isFajr: Boolean): MuezzinRegion {
        if (rawRegion.isBlank()) {
            return if (isFajr) MuezzinRegion.FAJR else MuezzinRegion.HARAMAIN
        }
        // Direct enum name match (case-insensitive)
        MuezzinRegion.entries.find { it.name.equals(rawRegion.trim(), ignoreCase = true) }?.let {
            if (it != MuezzinRegion.ALL && it != MuezzinRegion.FAVORITES) return it
        }

        val lower = rawRegion.lowercase(Locale.US)
        val normAr = OfflineIslamicData.normalizeArabic(rawRegion)

        return when {
            isFajr || lower.contains("fajr") || normAr.contains("فجر") -> MuezzinRegion.FAJR
            lower.contains("haram") || lower.contains("makkah") || lower.contains("mecca") ||
                lower.contains("madin") || lower.contains("medin") ||
                normAr.contains("حرمين") || normAr.contains("حرم") ||
                normAr.contains("مكه") || normAr.contains("مدينه") || normAr.contains("نبوي") ->
                MuezzinRegion.HARAMAIN
            lower.contains("egypt") || lower.contains("misr") || lower.contains("cairo") ||
                normAr.contains("مصر") || normAr.contains("قاهر") || normAr.contains("ازهر") ->
                MuezzinRegion.EGYPT
            lower.contains("gulf") || lower.contains("khaleej") || lower.contains("kuwait") ||
                lower.contains("saudi") || lower.contains("qatar") || lower.contains("uae") ||
                lower.contains("bahrain") || lower.contains("oman") ||
                normAr.contains("خليج") || normAr.contains("كويت") || normAr.contains("سعود") ||
                normAr.contains("قطر") || normAr.contains("امارات") || normAr.contains("بحرين") ||
                normAr.contains("عمان") ->
                MuezzinRegion.GULF
            lower.contains("levant") || lower.contains("aqsa") || lower.contains("sham") ||
                lower.contains("syria") || lower.contains("palestin") || lower.contains("leban") ||
                lower.contains("jordan") || lower.contains("jerusalem") || lower.contains("quds") ||
                normAr.contains("شام") || normAr.contains("اقصي") || normAr.contains("قدس") ||
                normAr.contains("فلسطين") || normAr.contains("اردن") ||
                normAr.contains("سوري") || normAr.contains("لبنان") || normAr.contains("دمشق") ||
                normAr.contains("حلب") ->
                MuezzinRegion.LEVANT_AQSA
            lower.contains("turk") || lower.contains("maghreb") || lower.contains("morocc") ||
                lower.contains("alger") || lower.contains("tunis") || lower.contains("bosn") ||
                lower.contains("indones") || lower.contains("global") || lower.contains("world") ||
                normAr.contains("تركي") || normAr.contains("مغرب") || normAr.contains("جزائر") ||
                normAr.contains("تونس") || normAr.contains("بوسن") || normAr.contains("اندونيس") ||
                normAr.contains("عالم") ->
                MuezzinRegion.TURKEY_MAGHREB
            else -> MuezzinRegion.TURKEY_MAGHREB
        }
    }

    private fun sanitizeId(rawId: String): String {
        val cleaned = rawId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "adhan_default" }
    }
}
