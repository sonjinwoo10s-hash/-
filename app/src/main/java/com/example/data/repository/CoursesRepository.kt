package com.example.data.repository

import android.content.Context
import android.os.Build
import com.example.data.model.CourseFilterKeys
import com.example.data.model.IslamicCourse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Repository for "الدورات العلمية والرمضانية" (Islamic & Ramadan Courses):
 * - Fetches `courses.json` from `adhan-repo` with cache-busting (`Cache-Control: no-cache` + `?t=...`).
 * - Atomically saves a local copy to `context.filesDir/courses.json` for offline continuity.
 * - Falls back cleanly to bundled `assets/courses.json` before first online sync.
 */
object CoursesRepository {

    const val REMOTE_COURSES_URL =
        "https://raw.githubusercontent.com/sonjinwoo10s-hash/adhan-repo/main/courses.json"

    private const val LOCAL_COURSES_FILENAME = "courses.json"
    private const val ASSETS_COURSES_FILENAME = "courses.json"
    private const val BROWSER_USER_AGENT = "Mozilla/5.0 (Linux; Android 13)"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun getLocalCoursesFile(context: Context): File =
        File(context.applicationContext.filesDir, LOCAL_COURSES_FILENAME)

    /**
     * Loads courses from `context.filesDir/courses.json` first, falling back to `assets/courses.json`
     * so courses remain available offline at all times.
     */
    suspend fun loadCourses(context: Context): List<IslamicCourse> = withContext(Dispatchers.IO) {
        val localCached = runCatching {
            val file = getLocalCoursesFile(context)
            if (file.exists() && file.length() > 10L) {
                parseCoursesJson(file.readText(Charsets.UTF_8))
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (localCached.isNotEmpty()) return@withContext localCached
        loadBundledCourses(context)
    }

    private fun loadBundledCourses(context: Context): List<IslamicCourse> {
        return runCatching {
            context.applicationContext.assets.open(ASSETS_COURSES_FILENAME)
                .bufferedReader(Charsets.UTF_8)
                .use { parseCoursesJson(it.readText()) }
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches the latest `courses.json` from `adhan-repo` with cache-busting and atomically
     * writes the copy to `context.filesDir/courses.json`.
     */
    suspend fun refreshCoursesFromRemote(
        context: Context,
        remoteUrl: String = REMOTE_COURSES_URL
    ): Result<List<IslamicCourse>> = withContext(Dispatchers.IO) {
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
                    ?: throw IllegalStateException("استجابة فارغة من الخادم")
            }

            val parsed = parseCoursesJson(rawJson)
            if (parsed.isEmpty()) {
                throw IllegalStateException("قائمة الدورات فارغة")
            }

            // Atomically persist fresh copy to context.filesDir/courses.json
            val target = getLocalCoursesFile(context)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "$LOCAL_COURSES_FILENAME.tmp")
            tmp.writeText(rawJson, Charsets.UTF_8)
            atomicMoveFile(tmp, target)

            parsed
        }
    }

    fun parseCoursesJson(rawJson: String): List<IslamicCourse> {
        return runCatching {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList()

            val array = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("courses")
                        ?: obj.optJSONArray("items")
                        ?: obj.optJSONArray("data")
                        ?: return@runCatching emptyList()
                }
                else -> return@runCatching emptyList()
            }

            val result = mutableListOf<IslamicCourse>()
            val seenIds = mutableSetOf<String>()

            for (i in 0 until array.length()) {
                runCatching {
                    val obj = array.optJSONObject(i) ?: return@runCatching
                    val title = obj.firstNonBlank("title", "name")
                    val url = obj.firstNonBlank("url", "link", "courseUrl", "course_url")
                    if (title.isEmpty() || url.isEmpty()) return@runCatching

                    val rawId = obj.firstNonBlank("id", "courseId", "course_id", "slug")
                    val id = sanitizeCourseId(
                        rawId.ifEmpty { "course_${abs((title + "|" + url).hashCode())}" }
                    )
                    if (!seenIds.add(id)) return@runCatching

                    val instructor = obj.firstNonBlank("instructor", "teacher", "sheikh", "lecturer")
                        .ifEmpty { "نخبة من العلماء" }
                    val category = obj.firstNonBlank("category", "track", "subject")
                        .ifEmpty { CourseFilterKeys.DEFAULT_CATEGORY }
                    val season = obj.firstNonBlank("season", "term", "edition")
                    val description = obj.firstNonBlank("description", "summary", "details")
                    val isFeatured = obj.optBooleanCompat("isFeatured", "is_featured", "featured")

                    result.add(
                        IslamicCourse(
                            id = id,
                            title = title,
                            instructor = instructor,
                            category = category,
                            season = season,
                            description = description,
                            url = url,
                            isFeatured = isFeatured
                        )
                    )
                }
            }

            // Place featured courses first while preserving natural ordering inside each group
            result.sortedByDescending { it.isFeatured }
        }.getOrDefault(emptyList())
    }

    private fun JSONObject.firstNonBlank(vararg keys: String): String {
        for (key in keys) {
            if (!has(key) || isNull(key)) continue
            val value = optString(key, "").trim()
            if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun JSONObject.optBooleanCompat(vararg keys: String): Boolean {
        for (key in keys) {
            if (!has(key) || isNull(key)) continue
            val raw = opt(key)
            when (raw) {
                is Boolean -> return raw
                is Number -> return raw.toInt() != 0
                is String -> {
                    val norm = raw.trim().lowercase()
                    if (norm == "true" || norm == "1" || norm == "yes") return true
                    if (norm == "false" || norm == "0" || norm == "no") return false
                }
            }
        }
        return false
    }

    private fun sanitizeCourseId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "course_item" }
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
}
