package com.example.data.repository

import android.content.Context
import com.example.data.local.OfflineIslamicData
import com.example.data.model.MuezzinCandidateMetadata
import com.example.data.model.MuezzinDiscoveryAiPlan
import com.example.data.model.MuezzinDiscoveryRequest
import com.example.data.model.MuezzinItem
import com.example.data.model.MuezzinRequestStatus
import com.example.data.remote.XKiroAiClient
import com.example.data.remote.XKiroResult
import com.example.data.local.SafePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class MuezzinDiscoveryOutcome(
    val request: MuezzinDiscoveryRequest,
    val matchedExisting: MuezzinItem? = null,
    val aiStatusMessageArabic: String = "",
    val userMessageArabic: String
)

object MuezzinDiscoveryRepository {
    private const val PREF_NAME = "darb_muezzin_discovery_prefs"
    private const val KEY_REQUESTS_JSON = "discovery_requests_json"

    private val searchHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    fun loadRequests(context: Context): List<MuezzinDiscoveryRequest> {
        val raw = SafePrefs.getSharedPreferences(context, PREF_NAME).getString(KEY_REQUESTS_JSON, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val status = runCatching {
                        MuezzinRequestStatus.valueOf(obj.optString("status", MuezzinRequestStatus.PENDING_REVIEW.name))
                    }.getOrDefault(MuezzinRequestStatus.PENDING_REVIEW)
                    val queries = buildList {
                        val qArr = obj.optJSONArray("queries")
                        if (qArr != null) {
                            for (q in 0 until qArr.length()) {
                                qArr.optString(q).takeIf { it.isNotBlank() }?.let(::add)
                            }
                        }
                    }
                    val candidates = buildList {
                        val cArr = obj.optJSONArray("candidates")
                        if (cArr != null) {
                            for (c in 0 until cArr.length()) {
                                val co = cArr.optJSONObject(c) ?: continue
                                add(
                                    MuezzinCandidateMetadata(
                                        title = co.optString("title"),
                                        sourceUrl = co.optString("url"),
                                        sourceDomain = co.optString("domain"),
                                        licenseText = co.optString("license"),
                                        format = co.optString("format"),
                                        isLicenseVerified = co.optBoolean("verified", false),
                                        identityMatchNote = co.optString("note")
                                    )
                                )
                            }
                        }
                    }
                    add(
                        MuezzinDiscoveryRequest(
                            id = obj.optString("id"),
                            muezzinName = obj.optString("name"),
                            regionOrMosque = obj.optString("region"),
                            notes = obj.optString("notes"),
                            referenceUrl = obj.optString("url"),
                            status = status,
                            matchedMuezzinId = obj.optString("matchedId").takeIf { it.isNotBlank() },
                            createdAtMs = obj.optLong("createdAt"),
                            isLicenseVerified = obj.optBoolean("licensed", false),
                            normalizedQueries = queries,
                            candidatesFound = candidates,
                            notifiedAvailable = obj.optBoolean("notified", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveRequests(context: Context, list: List<MuezzinDiscoveryRequest>) {
        val arr = JSONArray()
        list.take(50).forEach { req ->
            val qArr = JSONArray().apply { req.normalizedQueries.forEach(::put) }
            val cArr = JSONArray().apply {
                req.candidatesFound.forEach { c ->
                    put(
                        JSONObject()
                            .put("title", c.title)
                            .put("url", c.sourceUrl)
                            .put("domain", c.sourceDomain)
                            .put("license", c.licenseText)
                            .put("format", c.format)
                            .put("verified", c.isLicenseVerified)
                            .put("note", c.identityMatchNote)
                    )
                }
            }
            arr.put(
                JSONObject()
                    .put("id", req.id)
                    .put("name", req.muezzinName)
                    .put("region", req.regionOrMosque)
                    .put("notes", req.notes)
                    .put("url", req.referenceUrl)
                    .put("status", req.status.name)
                    .put("matchedId", req.matchedMuezzinId.orEmpty())
                    .put("createdAt", req.createdAtMs)
                    .put("licensed", req.isLicenseVerified)
                    .put("queries", qArr)
                    .put("candidates", cArr)
                    .put("notified", req.notifiedAvailable)
            )
        }
        SafePrefs.getSharedPreferences(context, PREF_NAME)
            .edit()
            .putString(KEY_REQUESTS_JSON, arr.toString())
            .apply()
    }

    fun findExistingMatch(queryName: String, catalog: List<MuezzinItem>): MuezzinItem? {
        val normQuery = OfflineIslamicData.normalizeArabic(queryName).replace(Regex("\\s+"), " ").trim()
        if (normQuery.length < 3) return null
        return catalog.firstOrNull { item ->
            val normName = OfflineIslamicData.normalizeArabic(item.name).replace(Regex("\\s+"), " ").trim()
            normName.contains(normQuery) || normQuery.contains(normName)
        }
    }

    fun isDuplicateRequest(queryName: String, existing: List<MuezzinDiscoveryRequest>): Boolean {
        val normQuery = OfflineIslamicData.normalizeArabic(queryName).replace(Regex("\\s+"), " ").trim()
        return existing.any {
            OfflineIslamicData.normalizeArabic(it.muezzinName).replace(Regex("\\s+"), " ").trim() == normQuery &&
                it.status == MuezzinRequestStatus.PENDING_REVIEW
        }
    }

    /**
     * Pure helper to parse structured AI query normalization JSON safely.
     * Never trusts or accepts invented audio URLs from AI.
     */
    internal fun parseAiNormalizationPlan(rawAiResponse: String, fallbackName: String): MuezzinDiscoveryAiPlan? {
        val jsonStart = rawAiResponse.indexOf('{')
        val jsonEnd = rawAiResponse.lastIndexOf('}')
        if (jsonStart < 0 || jsonEnd <= jsonStart) return null
        return runCatching {
            val obj = JSONObject(rawAiResponse.substring(jsonStart, jsonEnd + 1))
            val ar = obj.optString("normalized_arabic").trim().ifBlank { fallbackName.trim() }
            val en = obj.optString("normalized_english").trim()
            val qArr = obj.optJSONArray("search_queries")
            val queries = buildList {
                if (qArr != null) {
                    for (i in 0 until qArr.length().coerceAtMost(6)) {
                        val q = qArr.optString(i).trim()
                        if (q.isNotBlank() && !q.contains("http://", true) && !q.contains("https://", true)) {
                            add(q)
                        }
                    }
                }
            }.distinct()
            MuezzinDiscoveryAiPlan(
                normalizedArabic = ar,
                normalizedEnglish = en,
                searchQueries = queries.ifEmpty { listOf(ar) }
            )
        }.getOrNull()
    }

    internal fun isPermissiveLicense(licenseText: String): Boolean {
        val lower = licenseText.lowercase()
        return lower.contains("creativecommons.org/licenses/by") ||
            lower.contains("creativecommons.org/publicdomain") ||
            lower.contains("cc0") ||
            lower.contains("public domain") ||
            lower.contains("publicdomain")
    }

    /**
     * Searches permitted Archive.org public metadata API strictly for attribution/license review.
     * Never auto-publishes recordings; uncertain items always go to review queue.
     */
    suspend fun searchPermittedArchiveMetadata(queries: List<String>): List<MuezzinCandidateMetadata> =
        withContext(Dispatchers.IO) {
            val seenUrls = HashSet<String>()
            val results = mutableListOf<MuezzinCandidateMetadata>()
            for (rawQuery in queries.take(2)) {
                val safeQuery = URLEncoder.encode("mediatype:audio AND (adhan OR azan OR أذان) AND ($rawQuery)", "UTF-8")
                val url = "https://archive.org/advancedsearch.php?q=$safeQuery&fl[]=identifier&fl[]=title&fl[]=licenseurl&fl[]=format&rows=5&output=json"
                val jsonBody = runCatching {
                    searchHttpClient.newCall(Request.Builder().url(url).header("Accept", "application/json").build())
                        .execute()
                        .use { resp -> if (resp.isSuccessful) resp.body?.string().orEmpty() else "" }
                }.getOrDefault("")
                if (jsonBody.isBlank()) continue
                runCatching {
                    val docs = JSONObject(jsonBody).optJSONObject("response")?.optJSONArray("docs") ?: return@runCatching
                    for (i in 0 until docs.length()) {
                        val doc = docs.optJSONObject(i) ?: continue
                        val id = doc.optString("identifier").trim()
                        if (id.isBlank()) continue
                        val itemUrl = "https://archive.org/details/$id"
                        if (!seenUrls.add(itemUrl)) continue
                        val title = doc.optString("title", id)
                        val license = doc.optString("licenseurl", "").trim()
                        val formats = buildString {
                            val fmtArr = doc.optJSONArray("format")
                            if (fmtArr != null) {
                                for (f in 0 until fmtArr.length().coerceAtMost(3)) {
                                    if (isNotEmpty()) append(", ")
                                    append(fmtArr.optString(f))
                                }
                            } else {
                                append(doc.optString("format", ""))
                            }
                        }
                        val licensed = license.isNotBlank() && isPermissiveLicense(license)
                        results.add(
                            MuezzinCandidateMetadata(
                                title = title,
                                sourceUrl = itemUrl,
                                sourceDomain = "archive.org",
                                licenseText = license.ifBlank { "غير محدد — يحتاج مراجعة يدوية" },
                                format = formats,
                                isLicenseVerified = licensed,
                                identityMatchNote = if (licensed) "رخصة عامة واضحة — بانتظار تأكيد هوية المؤذن" else "يتطلب التحقق من الحقوق والهوية"
                            )
                        )
                    }
                }
            }
            results.take(6)
        }

    /**
     * Full AI-assisted discovery pipeline (strictly XKiro API `qwen/qwen3.8-max:free`, zero Gemini,
     * zero fabricated identities/URLs, uncertain recordings strictly queued for review).
     */
    suspend fun discoverMuezzinWithAi(
        context: Context,
        rawName: String,
        regionOrMosque: String = "",
        notes: String = "",
        currentCatalog: List<MuezzinItem>,
        aiClient: XKiroAiClient = XKiroAiClient()
    ): MuezzinDiscoveryOutcome {
        val cleanName = rawName.trim()
        val existingRequests = loadRequests(context)

        // 1. Check existing catalog first (avoid unnecessary network/AI calls & duplicates)
        val matched = findExistingMatch(cleanName, currentCatalog)
        if (matched != null) {
            return submitMissingMuezzinRequest(context, cleanName, regionOrMosque, notes, "", currentCatalog)
        }

        // 2. Duplicate pending request check
        if (isDuplicateRequest(cleanName, existingRequests)) {
            return submitMissingMuezzinRequest(context, cleanName, regionOrMosque, notes, "", currentCatalog)
        }

        // 3. AI normalization & search query generation via XKiro API ONLY
        var aiStatusMessage = ""
        val queries = mutableListOf(cleanName)
        if (aiClient.isConfigured()) {
            val aiResult = aiClient.chatCompletion(
                systemPrompt = """
                    You normalize Arabic/English muezzin names and generate safe search queries ONLY.
                    Return STRICT JSON with keys: normalized_arabic (string), normalized_english (string), search_queries (array of max 4 short strings).
                    Never invent identities, audio URLs, download links, or licenses.
                """.trimIndent(),
                userPrompt = "Muezzin name: $cleanName\nRegion/Mosque: $regionOrMosque\nNotes: $notes",
                temperature = 0.0,
                maxTokens = 250
            )
            when (aiResult) {
                is XKiroResult.Success -> {
                    val plan = parseAiNormalizationPlan(aiResult.data, cleanName)
                    if (plan != null) {
                        queries.clear()
                        queries.add(plan.normalizedArabic)
                        if (plan.normalizedEnglish.isNotBlank()) queries.add(plan.normalizedEnglish)
                        queries.addAll(plan.searchQueries)
                        aiStatusMessage = "تم توحيد الاسم وتوليد استعلامات البحث عبر XKiro (${aiResult.modelUsed})."
                    } else {
                        aiStatusMessage = "وصل رد غير منسق من XKiro؛ تم المتابعة بالبحث المباشر باسم المؤذن."
                    }
                }
                is XKiroResult.Failure -> {
                    aiStatusMessage = aiResult.userMessageArabic
                }
            }
        } else {
            aiStatusMessage = "مفتاح XKiro API غير مُعدّ (AI_API_KEY)؛ تم إجراء البحث المباشر في المصادر العامة فقط."
        }

        val distinctQueries = queries.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(4)

        // 4. Search permitted public metadata (never auto-publishes; checks licenses strictly)
        val candidates = searchPermittedArchiveMetadata(distinctQueries)

        val newReq = MuezzinDiscoveryRequest(
            id = "req_${System.currentTimeMillis()}",
            muezzinName = cleanName,
            regionOrMosque = regionOrMosque.trim(),
            notes = notes.trim(),
            status = MuezzinRequestStatus.PENDING_REVIEW,
            isLicenseVerified = false,
            normalizedQueries = distinctQueries,
            candidatesFound = candidates
        )
        saveRequests(context, listOf(newReq) + existingRequests)

        val summaryMsg = if (candidates.isNotEmpty()) {
            "تم العثور على ${candidates.size} نتيجة عامة محتملة وأُرسلت لقائمة المراجعة للتحقق من الهوية والترخيص قبل أي إضافة."
        } else {
            "تم حفظ طلب «$cleanName» في قائمة المراجعة للتحقق من المصدر والترخيص."
        }
        return MuezzinDiscoveryOutcome(
            request = newReq,
            aiStatusMessageArabic = aiStatusMessage,
            userMessageArabic = summaryMsg
        )
    }

    /**
     * Synchronous local-only request submission (kept for backwards compatibility & unit tests).
     */
    fun submitMissingMuezzinRequest(
        context: Context,
        rawName: String,
        regionOrMosque: String = "",
        notes: String = "",
        referenceUrl: String = "",
        currentCatalog: List<MuezzinItem>
    ): MuezzinDiscoveryOutcome {
        val cleanName = rawName.trim()
        val existingRequests = loadRequests(context)

        val matched = findExistingMatch(cleanName, currentCatalog)
        if (matched != null) {
            val req = MuezzinDiscoveryRequest(
                id = "req_${System.currentTimeMillis()}",
                muezzinName = cleanName,
                regionOrMosque = regionOrMosque.trim(),
                notes = notes.trim(),
                referenceUrl = referenceUrl.trim(),
                status = MuezzinRequestStatus.MATCHED_LOCAL,
                matchedMuezzinId = matched.id
            )
            saveRequests(context, listOf(req) + existingRequests)
            return MuezzinDiscoveryOutcome(
                request = req,
                matchedExisting = matched,
                userMessageArabic = "المؤذن «${matched.name}» متوفر بالفعل في المكتبة!"
            )
        }

        if (isDuplicateRequest(cleanName, existingRequests)) {
            val dup = existingRequests.first {
                OfflineIslamicData.normalizeArabic(it.muezzinName).trim() ==
                    OfflineIslamicData.normalizeArabic(cleanName).trim()
            }
            return MuezzinDiscoveryOutcome(
                request = dup.copy(status = MuezzinRequestStatus.DUPLICATE_REQUEST),
                userMessageArabic = "تم تسجيل طلب المؤذن «$cleanName» مسبقاً وهو قيد المراجعة."
            )
        }

        val safeRefUrl = referenceUrl.trim().takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty()
        val newReq = MuezzinDiscoveryRequest(
            id = "req_${System.currentTimeMillis()}",
            muezzinName = cleanName,
            regionOrMosque = regionOrMosque.trim(),
            notes = notes.trim(),
            referenceUrl = safeRefUrl,
            status = MuezzinRequestStatus.PENDING_REVIEW,
            isLicenseVerified = false
        )
        saveRequests(context, listOf(newReq) + existingRequests)
        return MuezzinDiscoveryOutcome(
            request = newReq,
            userMessageArabic = "تم حفظ طلب إضافة «$cleanName» في قائمة المراجعة للتحقق من المصدر والترخيص."
        )
    }

    /**
     * Checks whether any previously requested pending muezzin is now present in [syncedCatalog]
     * and marks them ready so the user can be notified.
     */
    fun checkNewlyAvailableMatches(context: Context, syncedCatalog: List<MuezzinItem>): List<MuezzinItem> {
        val current = loadRequests(context)
        val newlyMatched = mutableListOf<MuezzinItem>()
        val updated = current.map { req ->
            if (req.status == MuezzinRequestStatus.PENDING_REVIEW && !req.notifiedAvailable) {
                val hit = findExistingMatch(req.muezzinName, syncedCatalog)
                if (hit != null) {
                    newlyMatched.add(hit)
                    req.copy(
                        status = MuezzinRequestStatus.NOW_AVAILABLE,
                        matchedMuezzinId = hit.id,
                        notifiedAvailable = true
                    )
                } else {
                    req
                }
            } else {
                req
            }
        }
        if (newlyMatched.isNotEmpty()) {
            saveRequests(context, updated)
        }
        return newlyMatched
    }
}
