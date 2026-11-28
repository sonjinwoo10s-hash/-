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
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val versionName: String,
    val tagName: String,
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

    private const val PREFS_NAME = "app_update_prefs"
    private const val KEY_LAST_CHECK_MS = "last_update_check_ms"
    private const val KEY_DISMISSED_AT_MS = "update_popup_dismissed_at_ms"
    private const val KEY_DISMISSED_VERSION = "update_popup_dismissed_version"
    private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L // 12 hours
    private const val DISMISS_SUPPRESS_MS = 24L * 60L * 60L * 1000L // 24 hours

    private val LEADING_NON_NUMERIC_REGEX = Regex("^[^0-9]+")
    private val SEMVER_EXTRACT_REGEX = Regex("(\\d+(?:\\.\\d+)+)")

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

            val notes = json.optString("body", "").trim()
                .ifBlank { "يتضمن هذا التحديث تحسينات في الأداء وإصلاحات عامة." }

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

    private fun hasApkZipSignature(file: File): Boolean {
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(2)
                input.read(header) == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            }
        }.getOrDefault(false)
    }
}
