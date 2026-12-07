package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.local.safeGetLong
import com.example.data.local.safeGetString
import com.example.security.SecureConfigVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val versionName: String,
    val tagName: String,
    val releaseTitle: String = "",
    val publishedDateLabel: String = "",
    val changelogItems: List<String> = emptyList(),
    val releaseNotes: String,
    val downloadUrl: String,
    val htmlUrl: String,
    val hasDirectApkAsset: Boolean,
    val assetSizeBytes: Long
)

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val progressPercent: Int
)

sealed interface UpdateCheckOutcome {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckOutcome
    data class UpToDate(val currentVersion: String, val latestRemoteTag: String) : UpdateCheckOutcome
    data class Error(
        val statusCode: Int?,
        val arabicMessage: String,
        val technicalDetail: String
    ) : UpdateCheckOutcome
}

/**
 * In-App Direct Auto-Update Manager powered by GitHub Releases API.
 *
 * - Fetches the latest published release with strict cache-busting (`?t=...` + `Cache-Control: no-cache`).
 * - Compares versions semantically segment-by-segment after stripping non-numeric prefixes.
 * - Dynamically resolves `.apk` asset `browser_download_url` with `html_url` fallback.
 * - Surfaces clear Arabic diagnostics with exact HTTP status codes on any failure.
 */
object AppUpdateManager {

    private val latestReleaseApiUrl: String
        get() = SecureConfigVault.latestReleaseApiEndpoint

    private val defaultReleasesPageUrl: String
        get() = SecureConfigVault.releasesPageUrl

    private const val UPDATE_APK_FILE_NAME = "darb-al-muslim-update.apk"
    private const val UPDATE_TMP_FILE_NAME = "darb-al-muslim-update.apk.tmp"
    private const val LEGACY_APK_FILE_NAME = "rafiq-al-muslim-update.apk"
    private const val LEGACY_TMP_FILE_NAME = "rafiq-al-muslim-update.apk.tmp"

    private const val REMOTE_CHANGELOG_URL =
        "https://raw.githubusercontent.com/sonjinwoo10s-hash/adhan-repo/main/changelog.json"
    private const val CHANGELOG_CACHE_FILENAME = "changelog.json"

    private const val PREFS_NAME = "app_update_prefs"
    private const val KEY_LAST_CHECK_MS = "last_update_check_ms"
    private const val KEY_DISMISSED_AT_MS = "update_popup_dismissed_at_ms"
    private const val KEY_DISMISSED_VERSION = "update_popup_dismissed_version"
    private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L // 12 hours
    private const val DISMISS_SUPPRESS_MS = 24L * 60L * 60L * 1000L // 24 hours

    private val LEADING_NON_NUMERIC_REGEX = Regex("^[^0-9]+")
    private val SEMVER_EXTRACT_REGEX = Regex("(\\d+(?:\\.\\d+)+)")
    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val URL_REGEX = Regex("https?://\\S+")
    private val BY_AUTHOR_IN_REGEX = Regex("\\s+by\\s+@\\S+(?:\\s+in\\s+.*)?$", RegexOption.IGNORE_CASE)
    private val PAREN_PR_OR_HASH_REGEX = Regex("\\s*[(\\[](?:#\\d+|[0-9a-fA-F]{7,40})[)\\]]")
    private val LEADING_HASH_REGEX = Regex("^[0-9a-fA-F]{7,40}\\s*[:\\-–—]?\\s*")
    private val TRAILING_HASH_REGEX = Regex("\\s*[-–—]?\\s*[0-9a-fA-F]{7,40}$")
    private val COMMIT_PREFIX_REGEX = Regex("^(?:feat|fix|perf|refactor|ui|style|docs|chore|build|ci)(?:\\([^)]*\\))?:\\s*", RegexOption.IGNORE_CASE)
    private val HTML_COMMENT_REGEX = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private const val DEFAULT_FALLBACK_NOTE = "تحسينات عامة على الأداء واستقرار التطبيق وتحديث البيانات."

    private val apiHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val downloadHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun getUpdateDirectory(context: Context): File {
        val extDir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        return (extDir ?: context.applicationContext.filesDir).apply {
            if (!exists()) mkdirs()
        }
    }

    fun getUpdateApkFile(context: Context): File =
        File(getUpdateDirectory(context), UPDATE_APK_FILE_NAME)

    private fun getUpdateTmpFile(context: Context): File =
        File(getUpdateDirectory(context), UPDATE_TMP_FILE_NAME)

    /**
     * Removes any leftover APK or temporary download file from previous sessions to save storage.
     */
    suspend fun cleanupLeftoverUpdateApk(context: Context) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val dirs = listOfNotNull(
            appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            appCtx.filesDir
        ).distinctBy { it.absolutePath }

        dirs.forEach { dir ->
            runCatching {
                File(dir, UPDATE_APK_FILE_NAME).takeIf { it.exists() }?.delete()
                File(dir, UPDATE_TMP_FILE_NAME).takeIf { it.exists() }?.delete()
                File(dir, LEGACY_APK_FILE_NAME).takeIf { it.exists() }?.delete()
                File(dir, LEGACY_TMP_FILE_NAME).takeIf { it.exists() }?.delete()
            }
        }
    }

    fun shouldRunSilentCheck(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastCheck = prefs.safeGetLong(KEY_LAST_CHECK_MS, 0L)
        return (System.currentTimeMillis() - lastCheck) >= CHECK_INTERVAL_MS
    }

    fun recordCheckTimestamp(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_LAST_CHECK_MS, System.currentTimeMillis()).apply()
    }

    fun recordDismissal(context: Context, dismissedVersion: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_DISMISSED_AT_MS, System.currentTimeMillis())
            .putString(KEY_DISMISSED_VERSION, normalizeVersionTag(dismissedVersion))
            .apply()
    }

    fun shouldSuppressPopupForDismissal(context: Context, remoteVersion: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dismissedAt = prefs.safeGetLong(KEY_DISMISSED_AT_MS, 0L)
        if (dismissedAt <= 0L) return false

        val elapsedMs = System.currentTimeMillis() - dismissedAt
        if (elapsedMs < 0L || elapsedMs >= DISMISS_SUPPRESS_MS) return false

        val dismissedVersion = prefs.safeGetString(KEY_DISMISSED_VERSION, "").orEmpty()
        if (dismissedVersion.isNotBlank() && isRemoteVersionNewer(remoteVersion, dismissedVersion)) {
            return false
        }
        return true
    }

    fun clearDismissal(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_DISMISSED_AT_MS)
            .remove(KEY_DISMISSED_VERSION)
            .apply()
    }

    /**
     * Checks the GitHub Releases API for the latest published release using cache-busting
     * query parameters and HTTP headers, and returns a rich [UpdateCheckOutcome] with clear
     * Arabic diagnostics on any HTTP or network failure.
     */
    suspend fun checkForLatestRelease(
        context: Context,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckOutcome = withContext(Dispatchers.IO) {
        val cleanCurrentVersion = normalizeVersionTag(currentVersionName).ifBlank { currentVersionName.trim() }
        try {
            val cacheBuster = System.currentTimeMillis()
            val separator = if (latestReleaseApiUrl.contains("?")) "&" else "?"
            val requestUrl = "${latestReleaseApiUrl}${separator}t=$cacheBuster"

            val request = Request.Builder()
                .url(requestUrl)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("Cache-Control", "no-cache, no-store, must-revalidate")
                .header("Pragma", "no-cache")
                .header("User-Agent", "DarbAlMuslim-Android/$cleanCurrentVersion")
                .build()

            val payload = apiHttpClient.newCall(request).execute().use { response ->
                val code = response.code
                val rawBody = response.body?.string()?.trim().orEmpty()
                if (!response.isSuccessful) {
                    val rateRemaining = response.header("X-RateLimit-Remaining")
                    val apiMessage = runCatching { JSONObject(rawBody).optString("message", "") }.getOrDefault("")
                    return@withContext buildHttpErrorOutcome(
                        statusCode = code,
                        rateRemaining = rateRemaining,
                        apiMessage = apiMessage
                    )
                }
                if (rawBody.isBlank()) {
                    return@withContext UpdateCheckOutcome.Error(
                        statusCode = code,
                        arabicMessage = "استجاب خادم GitHub ببيانات فارغة (HTTP $code). يرجى المحاولة لاحقاً.",
                        technicalDetail = "Empty response body (HTTP $code)"
                    )
                }
                rawBody
            }

            recordCheckTimestamp(context)

            val json = JSONObject(payload)
            if (json.optBoolean("draft", false)) {
                return@withContext UpdateCheckOutcome.Error(
                    statusCode = null,
                    arabicMessage = "الإصدار الأخير على GitHub لا يزال مسودة (Draft) ولم يُنشر للعامة بعد.",
                    technicalDetail = "Latest release marked as draft"
                )
            }

            val rawTag = json.optString("tag_name", "").trim()
            val releaseTitle = json.optString("name", "").trim()

            // Normalize tag_name first; if tag_name is non-numeric (e.g. "latest"), fallback to numeric version in release title
            val tagParts = parseNumericVersionParts(rawTag)
            val resolvedCleanVersion = when {
                tagParts.isNotEmpty() -> normalizeVersionTag(rawTag)
                else -> {
                    val extractedFromTitle = SEMVER_EXTRACT_REGEX.find(releaseTitle)?.groupValues?.getOrNull(1).orEmpty()
                    if (extractedFromTitle.isNotBlank()) extractedFromTitle else ""
                }
            }

            if (resolvedCleanVersion.isBlank() || parseNumericVersionParts(resolvedCleanVersion).isEmpty()) {
                val shownTag = rawTag.ifBlank { "فارغ" }
                return@withContext UpdateCheckOutcome.Error(
                    statusCode = null,
                    arabicMessage = "تعذّر قراءة رقم الإصدار من GitHub (الوسم الحالي: «$shownTag»). تأكد من تسمية الوسم بصيغة رقمية مثل v1.19.",
                    technicalDetail = "Unparseable version tag_name='$rawTag', name='$releaseTitle'"
                )
            }

            if (!isRemoteVersionNewer(remoteVersion = resolvedCleanVersion, currentVersion = cleanCurrentVersion)) {
                return@withContext UpdateCheckOutcome.UpToDate(
                    currentVersion = cleanCurrentVersion,
                    latestRemoteTag = rawTag.ifBlank { "v$resolvedCleanVersion" }
                )
            }

            val rawBody = json.optString("body", "").trim()
            val githubChangelogItems = parseChangelogItemsOrEmpty(rawBody)

            val publishedAtRaw = json.optString("published_at", "").trim()
                .ifBlank { json.optString("created_at", "").trim() }
            val githubDateLabel = formatReleaseDateArabic(publishedAtRaw)

            // Priority 1: Repository changelog.json (fresh remote -> filesDir/changelog.json -> assets/changelog.json)
            val matchedRepoChangelog = fetchOrLoadChangelogEntry(
                context = context,
                targetVersion = resolvedCleanVersion,
                targetTag = rawTag
            )

            val finalChangelogItems = when {
                matchedRepoChangelog != null && matchedRepoChangelog.items.isNotEmpty() ->
                    matchedRepoChangelog.items
                githubChangelogItems.isNotEmpty() ->
                    githubChangelogItems
                else -> listOf(DEFAULT_FALLBACK_NOTE)
            }

            val resolvedTitle = matchedRepoChangelog?.title?.takeIf { it.isNotBlank() }
                ?: cleanReleaseTitle(releaseTitle, resolvedCleanVersion)

            val resolvedDateLabel = matchedRepoChangelog?.dateLabel?.takeIf { it.isNotBlank() }
                ?: githubDateLabel

            val notes = finalChangelogItems.joinToString("\n") { "• $it" }

            val htmlUrl = json.optString("html_url", "").trim()
                .takeIf { it.startsWith("https://") }
                ?: defaultReleasesPageUrl

            var apkDownloadUrl: String? = null
            var apkAssetSize = -1L

            val assets = json.optJSONArray("assets")
            if (assets != null && assets.length() > 0) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "").trim()
                    val browserUrl = asset.optString("browser_download_url", "").trim()
                    val assetSize = asset.optLong("size", -1L)
                    if (assetName.endsWith(".apk", ignoreCase = true) && browserUrl.startsWith("https://")) {
                        apkDownloadUrl = browserUrl
                        apkAssetSize = assetSize
                        break
                    }
                }
            }

            val hasDirectApk = !apkDownloadUrl.isNullOrBlank()
            val finalDownloadUrl = apkDownloadUrl ?: htmlUrl

            UpdateCheckOutcome.UpdateAvailable(
                AppReleaseInfo(
                    versionName = resolvedCleanVersion,
                    tagName = rawTag.ifBlank { "v$resolvedCleanVersion" },
                    releaseTitle = resolvedTitle,
                    publishedDateLabel = resolvedDateLabel,
                    changelogItems = finalChangelogItems,
                    releaseNotes = notes,
                    downloadUrl = finalDownloadUrl,
                    htmlUrl = htmlUrl,
                    hasDirectApkAsset = hasDirectApk,
                    assetSizeBytes = if (hasDirectApk) apkAssetSize else -1L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            UpdateCheckOutcome.Error(
                statusCode = null,
                arabicMessage = "لا يوجد اتصال بالإنترنت أو تعذّر الوصول إلى خادم GitHub (فشل الاتصال بالشبكة).",
                technicalDetail = "UnknownHostException: ${e.message}"
            )
        } catch (e: ConnectException) {
            UpdateCheckOutcome.Error(
                statusCode = null,
                arabicMessage = "تعذّر الاتصال بخادم GitHub (خطأ اتصال بالشبكة). تحقق من الإنترنت وحاول مجدداً.",
                technicalDetail = "ConnectException: ${e.message}"
            )
        } catch (e: NoRouteToHostException) {
            UpdateCheckOutcome.Error(
                statusCode = null,
                arabicMessage = "لا يوجد مسار للاتصال بالشبكة. تأكد من اتصالك بالإنترنت ثم أعد المحاولة.",
                technicalDetail = "NoRouteToHostException: ${e.message}"
            )
        } catch (e: SocketTimeoutException) {
            UpdateCheckOutcome.Error(
                statusCode = null,
                arabicMessage = "انتهت مهلة الاتصال بخادم GitHub (Timeout). يرجى المحاولة مرة أخرى.",
                technicalDetail = "SocketTimeoutException: ${e.message}"
            )
        } catch (e: Exception) {
            UpdateCheckOutcome.Error(
                statusCode = null,
                arabicMessage = "فشل التحقق من التحديثات (${e.javaClass.simpleName}: ${e.message ?: "خطأ غير متوقع"}).",
                technicalDetail = "${e.javaClass.simpleName}: ${e.message}"
            )
        }
    }

    private fun buildHttpErrorOutcome(
        statusCode: Int,
        rateRemaining: String?,
        apiMessage: String
    ): UpdateCheckOutcome.Error {
        val arabicMsg = when (statusCode) {
            404 -> "لم يتم العثور على إصدار منشور على GitHub (رمز الخطأ: 404). تأكد من أن المستودع عام (Public) وأن هناك إصداراً منشوراً (Published Release)."
            403 -> {
                if (rateRemaining == "0" || apiMessage.contains("rate limit", ignoreCase = true)) {
                    "تم تجاوز حد طلبات GitHub API مؤقتاً (رمز الخطأ: 403 - Rate Limit). يرجى المحاولة بعد عدة دقائق."
                } else {
                    "رُفض الوصول إلى خادم GitHub (رمز الخطأ: 403). تأكد من إعدادات المستودع أو أعد المحاولة لاحقاً."
                }
            }
            401 -> "تعذّر التحقق بسبب صلاحيات الوصول (رمز الخطأ: 401). تأكد من أن مستودع GitHub عام (Public)."
            in 500..599 -> "خادم GitHub غير متاح مؤقتاً (رمز الخطأ: HTTP $statusCode). يرجى المحاولة لاحقاً."
            else -> "فشل الاتصال بخادم GitHub (رمز الخطأ: HTTP $statusCode). يرجى المحاولة لاحقاً."
        }
        return UpdateCheckOutcome.Error(
            statusCode = statusCode,
            arabicMessage = arabicMsg,
            technicalDetail = "HTTP $statusCode ($apiMessage)"
        )
    }

    /**
     * Downloads the APK directly to `getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)/darb-al-muslim-update.apk`.
     * Reports throttled progress updates via [onProgress] and cleans up temporary files on failure/cancel.
     */
    suspend fun downloadUpdateApk(
        context: Context,
        downloadUrl: String,
        expectedSizeBytes: Long = -1L,
        onProgress: (DownloadProgress) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val targetFile = getUpdateApkFile(context)
        val tmpFile = getUpdateTmpFile(context)

        try {
            val safeUrl = downloadUrl.trim().takeIf { it.startsWith("https://") }
                ?: throw IOException("رابط تحميل ملف التحديث غير صالح")

            if (tmpFile.exists()) tmpFile.delete()
            if (targetFile.exists()) targetFile.delete()

            val request = Request.Builder()
                .url(safeUrl)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "DarbAlMuslim-Android/${BuildConfig.VERSION_NAME}")
                .build()

            val call = downloadHttpClient.newCall(request)
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("فشل تحميل ملف التحديث (رمز الخطأ: HTTP ${response.code})")
                }
                val body = response.body ?: throw IOException("ملف التحديث فارغ")
                val headerLength = body.contentLength()
                val totalBytes = when {
                    headerLength > 0L -> headerLength
                    expectedSizeBytes > 0L -> expectedSizeBytes
                    else -> -1L
                }

                var downloadedBytes = 0L
                var lastReportTimeMs = 0L
                var lastReportedPercent = -1
                val buffer = ByteArray(16 * 1024)

                onProgress(DownloadProgress(0L, totalBytes, 0))

                body.byteStream().use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read

                            val now = System.currentTimeMillis()
                            val percent = if (totalBytes > 0L) {
                                ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }

                            if (now - lastReportTimeMs >= 120L || (percent >= 0 && percent != lastReportedPercent)) {
                                lastReportTimeMs = now
                                lastReportedPercent = percent
                                onProgress(
                                    DownloadProgress(
                                        downloadedBytes = downloadedBytes,
                                        totalBytes = totalBytes,
                                        progressPercent = percent.coerceAtLeast(0)
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (!tmpFile.exists() || tmpFile.length() < 1024L || !hasApkZipSignature(tmpFile)) {
                    tmpFile.delete()
                    throw IOException("ملف التحديث غير مكتمل أو ليس ملف APK صالحاً")
                }

                if (!tmpFile.renameTo(targetFile)) {
                    tmpFile.copyTo(targetFile, overwrite = true)
                    tmpFile.delete()
                }

                val finalSize = targetFile.length()
                onProgress(DownloadProgress(finalSize, finalSize, 100))
                Result.success(targetFile)
            }
        } catch (e: CancellationException) {
            runCatching { tmpFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Opens the GitHub Release page (`html_url`) in the user's browser as a fallback when no `.apk` asset is attached.
     */
    fun openReleasePageInBrowser(context: Context, url: String): Result<Unit> {
        return runCatching {
            val safeUrl = url.trim().takeIf { it.startsWith("https://") } ?: defaultReleasesPageUrl
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> {
        return runCatching {
            require(apkFile.exists() && apkFile.length() > 0L) {
                "ملف التحديث غير موجود"
            }
            val authority = "${BuildConfig.APPLICATION_ID}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }
    }

    /**
     * Strips any leading `v`/`V` or non-numeric prefixes (e.g., `v1.0.10`, `release-v1.19` -> `1.0.10`, `1.19`).
     */
    fun normalizeVersionTag(rawTag: String): String {
        val trimmed = rawTag.trim()
        val stripped = LEADING_NON_NUMERIC_REGEX.replace(trimmed, "").trim()
        return stripped
    }

    /**
     * Compares two semantic version strings segment-by-segment numerically.
     * Returns > 0 if [remoteVersion] > [currentVersion], 0 if equal, < 0 if older.
     * Example: `1.0.10` > `1.0.9`, `1.19` > `1.2`.
     */
    fun compareSemanticVersions(remoteVersion: String, currentVersion: String): Int {
        val remoteParts = parseNumericVersionParts(remoteVersion)
        val currentParts = parseNumericVersionParts(currentVersion)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return 0

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    fun isRemoteVersionNewer(remoteVersion: String, currentVersion: String): Boolean {
        return compareSemanticVersions(remoteVersion, currentVersion) > 0
    }

    fun formatMegabytes(bytes: Long): String {
        if (bytes <= 0L) return "0.0"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f", mb)
    }

    fun parseNumericVersionParts(version: String): List<Int> {
        val cleaned = normalizeVersionTag(version)
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split('.').mapNotNull { segment ->
            val digits = segment.trim().takeWhile { it.isDigit() }
            digits.toIntOrNull()
        }
    }

    private data class RepoChangelogEntry(
        val version: String,
        val tag: String,
        val title: String,
        val dateLabel: String,
        val items: List<String>
    )

    private fun getChangelogCacheFile(context: Context): File =
        File(context.applicationContext.filesDir, CHANGELOG_CACHE_FILENAME)

    private fun fetchOrLoadChangelogEntry(
        context: Context,
        targetVersion: String,
        targetTag: String
    ): RepoChangelogEntry? {
        val remoteEntries = fetchRemoteChangelogEntries(context)
        val cachedEntries = if (remoteEntries.isEmpty()) loadLocalOrAssetChangelogEntries(context) else emptyList()
        val entries = remoteEntries.ifEmpty { cachedEntries }
        if (entries.isEmpty()) return null

        val cleanTarget = normalizeVersionTag(targetVersion)
        val cleanTag = normalizeVersionTag(targetTag).ifBlank { cleanTarget }

        // 1. Exact version/tag semantic match
        entries.firstOrNull { entry ->
            val entryVer = normalizeVersionTag(entry.version.ifBlank { entry.tag })
            entryVer.isNotBlank() &&
                (entryVer == cleanTarget ||
                    entryVer == cleanTag ||
                    compareSemanticVersions(entryVer, cleanTarget) == 0)
        }?.let { return it }

        // 2. Top entry if it explicitly lacks a version or matches the target tag string directly
        val top = entries.firstOrNull()
        if (top != null &&
            (top.version.isBlank() && top.tag.isBlank() ||
                top.tag.equals(targetTag, ignoreCase = true))
        ) {
            return top
        }

        return null
    }

    private fun fetchRemoteChangelogEntries(context: Context): List<RepoChangelogEntry> {
        return runCatching {
            val sep = if (REMOTE_CHANGELOG_URL.contains("?")) "&" else "?"
            val url = "${REMOTE_CHANGELOG_URL}${sep}v=${System.currentTimeMillis()}"
            val request = Request.Builder()
                .url(url)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .header("Pragma", "no-cache")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                .build()

            val body = apiHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use ""
                response.body?.string()?.trim().orEmpty()
            }
            if (body.isBlank()) return@runCatching emptyList()

            val parsed = parseChangelogJson(body)
            if (parsed.isNotEmpty()) {
                saveChangelogJsonAtomically(context, body)
            }
            parsed
        }.getOrDefault(emptyList())
    }

    private fun loadLocalOrAssetChangelogEntries(context: Context): List<RepoChangelogEntry> {
        val fromFiles = runCatching {
            val file = getChangelogCacheFile(context)
            if (file.exists() && file.length() > 2L) {
                parseChangelogJson(file.readText(Charsets.UTF_8))
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())
        if (fromFiles.isNotEmpty()) return fromFiles

        return runCatching {
            val raw = context.applicationContext.assets.open(CHANGELOG_CACHE_FILENAME)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            parseChangelogJson(raw)
        }.getOrDefault(emptyList())
    }

    private fun saveChangelogJsonAtomically(context: Context, rawJson: String) {
        runCatching {
            val target = getChangelogCacheFile(context)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "$CHANGELOG_CACHE_FILENAME.tmp")
            if (tmp.exists()) runCatching { tmp.delete() }
            tmp.writeText(rawJson, Charsets.UTF_8)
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
                target.writeText(rawJson, Charsets.UTF_8)
                runCatching { tmp.delete() }
            }
        }
    }

    private fun parseChangelogJson(rawJson: String): List<RepoChangelogEntry> {
        return runCatching {
            val trimmed = rawJson.trim().removePrefix("\uFEFF")
            if (trimmed.isBlank()) return@runCatching emptyList()

            val entries = mutableListOf<RepoChangelogEntry>()
            when {
                trimmed.startsWith("[") -> {
                    val arr = JSONArray(trimmed)
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { parseSingleChangelogObject(it) }?.let { entries.add(it) }
                    }
                }
                trimmed.startsWith("{") -> {
                    val root = JSONObject(trimmed)
                    val arr = root.optJSONArray("releases")
                        ?: root.optJSONArray("versions")
                        ?: root.optJSONArray("changelog")
                        ?: root.optJSONArray("items")
                        ?: root.optJSONArray("data")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { parseSingleChangelogObject(it) }?.let { entries.add(it) }
                        }
                    } else if (root.has("version") || root.has("tag") || root.has("notes") || root.has("changes")) {
                        parseSingleChangelogObject(root)?.let { entries.add(it) }
                    } else {
                        // Map keyed by version tag (e.g., { "1.36": { ... }, "1.35": { ... } })
                        val keys = root.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val child = root.optJSONObject(k) ?: continue
                            parseSingleChangelogObject(child, fallbackVersion = k)?.let { entries.add(it) }
                        }
                    }
                }
            }
            entries
        }.getOrDefault(emptyList())
    }

    private fun parseSingleChangelogObject(
        obj: JSONObject,
        fallbackVersion: String = ""
    ): RepoChangelogEntry? {
        val version = firstNonBlank(obj, "version", "versionName", "version_name").ifBlank { fallbackVersion }
        val tag = firstNonBlank(obj, "tag", "tagName", "tag_name")
        val title = firstNonBlank(obj, "title", "name", "heading")
        val rawDate = firstNonBlank(obj, "date", "releaseDate", "release_date", "published_at", "publishedAt")
        val dateLabel = formatReleaseDateArabic(rawDate).ifBlank { rawDate }

        val items = mutableListOf<String>()
        val arrayKeys = listOf("notes", "changes", "items", "bullets", "highlights", "changelog")
        for (key in arrayKeys) {
            val arr = obj.optJSONArray(key)
            if (arr != null && arr.length() > 0) {
                for (i in 0 until arr.length()) {
                    val rawLine = arr.optString(i, "").trim()
                    items.addAll(parseChangelogItemsOrEmpty(rawLine))
                }
                break
            }
        }

        if (items.isEmpty()) {
            val textNotes = firstNonBlank(
                obj,
                "notes",
                "changes",
                "changelog",
                "description",
                "body",
                "summary"
            )
            if (textNotes.isNotBlank()) {
                items.addAll(parseChangelogItemsOrEmpty(textNotes))
            }
        }

        val deduped = items.distinct().take(15)
        if (deduped.isEmpty() && version.isBlank() && tag.isBlank()) return null

        return RepoChangelogEntry(
            version = version,
            tag = tag,
            title = title,
            dateLabel = dateLabel,
            items = deduped
        )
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

    private fun cleanReleaseTitle(rawTitle: String, cleanVersion: String): String {
        val trimmed = rawTitle.trim()
        if (trimmed.isBlank()) return ""
        val withoutAppPrefix = trimmed
            .replace("درب المسلم", "")
            .replace("رفيق المسلم", "")
            .replace("v$cleanVersion", "", ignoreCase = true)
            .replace(cleanVersion, "")
            .trim(' ', '-', '–', '—', ':', '•', '|')
        return withoutAppPrefix
    }

    fun parseChangelogItems(rawBody: String): List<String> {
        return parseChangelogItemsOrEmpty(rawBody).ifEmpty { listOf(DEFAULT_FALLBACK_NOTE) }
    }

    fun parseChangelogItemsOrEmpty(rawBody: String): List<String> {
        if (rawBody.isBlank()) return emptyList()

        val cleanedBody = HTML_COMMENT_REGEX.replace(rawBody, "")
        val items = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        for (rawLine in cleanedBody.lines()) {
            var line = rawLine.trim()
            if (line.isBlank()) continue

            // Skip horizontal rules and markdown boilerplate headers
            if (line.all { it == '-' || it == '*' || it == '_' || it == '=' }) continue
            val lowerLine = line.lowercase(Locale.US)
            if (lowerLine.contains("full changelog") ||
                lowerLine.startsWith("**full changelog") ||
                lowerLine.startsWith("new contributors") ||
                lowerLine.contains("what's changed") ||
                lowerLine.contains("what's new") ||
                lowerLine.startsWith("## changelog") ||
                lowerLine.startsWith("### changelog") ||
                line.contains("ما الجديد في هذا التحديث") ||
                line.contains("ما الجديد في هذا الإصدار")
            ) {
                continue
            }

            // Convert [text](url) -> text and strip raw URLs (such as download links)
            line = MARKDOWN_LINK_REGEX.replace(line) { it.groupValues[1] }
            line = BY_AUTHOR_IN_REGEX.replace(line, "")
            line = URL_REGEX.replace(line, "")
            line = PAREN_PR_OR_HASH_REGEX.replace(line, "")

            // Strip list markers, heading hashes, and inline markdown formatting
            line = line
                .replace(Regex("^#{1,6}\\s*"), "")
                .replace(Regex("^[-*+•▪▫]+\\s*"), "")
                .replace(Regex("^\\d+[.)]\\s+"), "")
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .trim()

            line = COMMIT_PREFIX_REGEX.replace(line, "").trim()
            line = LEADING_HASH_REGEX.replace(line, "").trim()
            line = TRAILING_HASH_REGEX.replace(line, "").trim()
            line = line.replace(Regex("\\s{2,}"), " ").trim(' ', '-', '–', '—', ':')

            if (line.isBlank()) continue
            val normLower = line.lowercase(Locale.US)
            if (normLower == "download" || normLower == "apk" || normLower == "التحميل" || normLower == "رابط التحميل") {
                continue
            }

            if (seen.add(line)) {
                items.add(line)
                if (items.size >= 15) break
            }
        }

        return items
    }

    fun formatReleaseDateArabic(isoDate: String): String {
        val raw = isoDate.trim()
        if (raw.isBlank()) return ""
        val normalized = raw.replace(Regex("\\.\\d+Z$"), "Z")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(normalized)
            }.getOrNull()
            if (parsed != null) {
                return runCatching {
                    SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("ar")).apply {
                        timeZone = TimeZone.getDefault()
                    }.format(parsed)
                }.getOrElse {
                    SimpleDateFormat("yyyy/MM/dd", Locale.US).format(parsed)
                }
            }
        }
        return ""
    }

    private fun hasApkZipSignature(file: File): Boolean {
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(2)
                input.read(header) == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            }
        }.getOrDefault(false)
    }
}
