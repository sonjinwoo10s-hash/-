package com.example.data.local

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.data.model.SalawatAudioTrack
import com.example.data.model.SalawatImportReport
import com.example.data.model.SalawatImportReportEntry
import com.example.data.model.SalawatImportStatus
import com.example.data.model.SalawatPlaybackMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlin.random.Random

object SalawatAudioLibrary {
    private const val PREF_NAME = "darb_salawat_audio_prefs"
    private const val KEY_TRACKS_JSON = "tracks_json"
    private const val KEY_MODE = "playback_mode"
    private const val KEY_SELECTED_TRACK_ID = "selected_track_id"
    private const val KEY_LAST_SEQ_INDEX = "last_seq_index"
    private const val KEY_LAST_REPORT_JSON = "last_import_report_json"
    private const val ASSETS_SALAWAT_DIR = "salawat"
    private const val STORAGE_SUBDIR = "salawat_audio"

    private val supportedExtensions = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")

    private val _playingTrackId = MutableStateFlow<String?>(null)
    val playingTrackId: StateFlow<String?> = _playingTrackId.asStateFlow()

    private var activePlayer: MediaPlayer? = null
    private var activeFocusRequest: AudioFocusRequest? = null

    fun audioDir(context: Context): File {
        return File(context.applicationContext.filesDir, STORAGE_SUBDIR).apply { mkdirs() }
    }

    fun isSupportedFileName(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in supportedExtensions
    }

    fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return buildString(digest.size * 2) {
            for (b in digest) {
                val h = (b.toInt() and 0xFF).toString(16)
                if (h.length == 1) append('0')
                append(h)
            }
        }
    }

    fun loadTracks(context: Context): List<SalawatAudioTrack> {
        val raw = SafePrefs.getSharedPreferences(context, PREF_NAME).getString(KEY_TRACKS_JSON, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("path")
                    val isAsset = obj.optBoolean("isAsset", false)
                    // Keep only tracks whose real audio file still exists (except assets verified at scan)
                    if (!isAsset && (path.isBlank() || !File(path).exists())) continue
                    add(
                        SalawatAudioTrack(
                            id = obj.optString("id"),
                            displayName = obj.optString("name"),
                            storagePath = path,
                            isAsset = isAsset,
                            sha256Hash = obj.optString("hash"),
                            durationMs = obj.optLong("durationMs", 0L),
                            mimeType = obj.optString("mime", "audio/mpeg"),
                            isFavorite = obj.optBoolean("fav", false),
                            isEnabled = obj.optBoolean("enabled", true),
                            addedAtMs = obj.optLong("addedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveTracks(context: Context, tracks: List<SalawatAudioTrack>) {
        val arr = JSONArray()
        tracks.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("name", t.displayName)
                    .put("path", t.storagePath)
                    .put("isAsset", t.isAsset)
                    .put("hash", t.sha256Hash)
                    .put("durationMs", t.durationMs)
                    .put("mime", t.mimeType)
                    .put("fav", t.isFavorite)
                    .put("enabled", t.isEnabled)
                    .put("addedAt", t.addedAtMs)
            )
        }
        SafePrefs.getSharedPreferences(context, PREF_NAME)
            .edit()
            .putString(KEY_TRACKS_JSON, arr.toString())
            .apply()
    }

    fun getPlaybackMode(context: Context): SalawatPlaybackMode {
        val raw = SafePrefs.getSharedPreferences(context, PREF_NAME).getString(KEY_MODE, SalawatPlaybackMode.FIXED.name)
        return runCatching { SalawatPlaybackMode.valueOf(raw ?: SalawatPlaybackMode.FIXED.name) }
            .getOrDefault(SalawatPlaybackMode.FIXED)
    }

    fun setPlaybackMode(context: Context, mode: SalawatPlaybackMode) {
        SafePrefs.getSharedPreferences(context, PREF_NAME).edit().putString(KEY_MODE, mode.name).apply()
    }

    fun getSelectedTrackId(context: Context): String? {
        return SafePrefs.getSharedPreferences(context, PREF_NAME).getString(KEY_SELECTED_TRACK_ID, null)
    }

    fun setSelectedTrackId(context: Context, trackId: String?) {
        SafePrefs.getSharedPreferences(context, PREF_NAME).edit().putString(KEY_SELECTED_TRACK_ID, trackId).apply()
    }

    fun toggleFavorite(context: Context, trackId: String): List<SalawatAudioTrack> {
        val updated = loadTracks(context).map { if (it.id == trackId) it.copy(isFavorite = !it.isFavorite) else it }
        saveTracks(context, updated)
        return updated
    }

    fun toggleEnabled(context: Context, trackId: String): List<SalawatAudioTrack> {
        val updated = loadTracks(context).map { if (it.id == trackId) it.copy(isEnabled = !it.isEnabled) else it }
        saveTracks(context, updated)
        return updated
    }

    fun deleteTrack(context: Context, trackId: String): List<SalawatAudioTrack> {
        val all = loadTracks(context)
        val target = all.firstOrNull { it.id == trackId }
        if (target != null && !target.isAsset) {
            runCatching { File(target.storagePath).delete() }
        }
        val remaining = all.filterNot { it.id == trackId }
        saveTracks(context, remaining)
        if (getSelectedTrackId(context) == trackId) {
            setSelectedTrackId(context, remaining.firstOrNull()?.id)
        }
        return remaining
    }

    /**
     * Scans bundled `assets/salawat/` and persistent `filesDir/salawat_audio/` automatically,
     * registering any real audio files with SHA-256 deduplication and duration metadata.
     * Never fabricates or adds placeholder audio files.
     */
    fun scanBundledAndStoredFiles(context: Context): SalawatImportReport {
        val existing = loadTracks(context).toMutableList()
        val existingHashes = existing.map { it.sha256Hash }.toMutableSet()
        val entries = mutableListOf<SalawatImportReportEntry>()
        var discovered = 0
        var imported = 0
        var duplicates = 0
        var invalid = 0

        // 1. Check bundled assets/salawat/
        val assetFiles = runCatching { context.assets.list(ASSETS_SALAWAT_DIR)?.toList().orEmpty() }.getOrDefault(emptyList())
        for (fileName in assetFiles) {
            discovered++
            if (!isSupportedFileName(fileName)) {
                invalid++
                entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.INVALID_OR_UNSUPPORTED, detail = "صيغة غير مدعومة"))
                continue
            }
            val bytes = runCatching { context.assets.open("$ASSETS_SALAWAT_DIR/$fileName").use { it.readBytes() } }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                invalid++
                entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.INVALID_OR_UNSUPPORTED, detail = "ملف فارغ"))
                continue
            }
            val hash = computeSha256(bytes)
            if (hash in existingHashes) {
                duplicates++
                entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.DUPLICATE, storageLocation = "assets/$ASSETS_SALAWAT_DIR/$fileName"))
                continue
            }
            val destFile = File(audioDir(context), "asset_${hash.take(12)}_${sanitizeFileName(fileName)}")
            runCatching { if (!destFile.exists()) destFile.writeBytes(bytes) }
            val durationMs = extractDurationMs(destFile)
            val track = SalawatAudioTrack(
                id = "salawat_${hash.take(16)}",
                displayName = prettifyTitle(fileName),
                storagePath = destFile.absolutePath,
                isAsset = false,
                sha256Hash = hash,
                durationMs = durationMs
            )
            existing.add(track)
            existingHashes.add(hash)
            imported++
            entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.IMPORTED, durationMs, destFile.absolutePath))
        }

        // 2. Check existing files directly placed in filesDir/salawat_audio/
        val dirFiles = audioDir(context).listFiles()?.toList().orEmpty()
        for (f in dirFiles) {
            if (!f.isFile) continue
            if (existing.any { it.storagePath == f.absolutePath }) continue
            discovered++
            if (!isSupportedFileName(f.name)) {
                invalid++
                entries.add(SalawatImportReportEntry(f.name, SalawatImportStatus.INVALID_OR_UNSUPPORTED))
                continue
            }
            val bytes = runCatching { f.readBytes() }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                invalid++
                entries.add(SalawatImportReportEntry(f.name, SalawatImportStatus.INVALID_OR_UNSUPPORTED, detail = "ملف فارغ"))
                continue
            }
            val hash = computeSha256(bytes)
            if (hash in existingHashes) {
                duplicates++
                entries.add(SalawatImportReportEntry(f.name, SalawatImportStatus.DUPLICATE, storageLocation = f.absolutePath))
                continue
            }
            val durationMs = extractDurationMs(f)
            existing.add(
                SalawatAudioTrack(
                    id = "salawat_${hash.take(16)}",
                    displayName = prettifyTitle(f.name),
                    storagePath = f.absolutePath,
                    isAsset = false,
                    sha256Hash = hash,
                    durationMs = durationMs
                )
            )
            existingHashes.add(hash)
            imported++
            entries.add(SalawatImportReportEntry(f.name, SalawatImportStatus.IMPORTED, durationMs, f.absolutePath))
        }

        if (imported > 0) {
            saveTracks(context, existing)
            if (getSelectedTrackId(context) == null) {
                setSelectedTrackId(context, existing.firstOrNull()?.id)
            }
        }
        val report = SalawatImportReport(
            discoveredCount = discovered,
            importedCount = imported,
            duplicateCount = duplicates,
            invalidCount = invalid,
            entries = entries
        )
        saveImportReport(context, report)
        return report
    }

    /**
     * Imports user-selected audio URIs from Android's zero-permission picker into persistent storage
     * with SHA-256 hash deduplication, duration extraction, and compatibility check.
     */
    fun importFromUris(context: Context, uris: List<Uri>): SalawatImportReport {
        val existing = loadTracks(context).toMutableList()
        val existingHashes = existing.map { it.sha256Hash }.toMutableSet()
        val entries = mutableListOf<SalawatImportReportEntry>()
        var imported = 0
        var duplicates = 0
        var invalid = 0

        for (uri in uris) {
            val fileName = queryDisplayName(context, uri) ?: "salawat_${UUID.randomUUID().toString().take(6)}.mp3"
            val mime = context.contentResolver.getType(uri).orEmpty()
            val extOk = isSupportedFileName(fileName) || mime.startsWith("audio/")
            if (!extOk) {
                invalid++
                entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.INVALID_OR_UNSUPPORTED, detail = "ليست صيغة صوت مدعومة"))
                continue
            }
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                invalid++
                entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.INVALID_OR_UNSUPPORTED, detail = "تعذرت قراءة الملف"))
                continue
            }
            val hash = computeSha256(bytes)
            if (hash in existingHashes) {
                duplicates++
                entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.DUPLICATE, detail = "التسجيل موجود مسبقاً"))
                continue
            }
            val safeName = sanitizeFileName(fileName).let { if (it.contains('.')) it else "$it.mp3" }
            val destFile = File(audioDir(context), "imp_${hash.take(12)}_$safeName")
            destFile.writeBytes(bytes)
            val durationMs = extractDurationMs(destFile)
            if (durationMs <= 0L) {
                // Reject unreadable/corrupt audio files cleanly
                runCatching { destFile.delete() }
                invalid++
                entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.INVALID_OR_UNSUPPORTED, detail = "تعذر فك ترميز الملف الصوتي"))
                continue
            }
            val track = SalawatAudioTrack(
                id = "salawat_${hash.take(16)}",
                displayName = prettifyTitle(fileName),
                storagePath = destFile.absolutePath,
                isAsset = false,
                sha256Hash = hash,
                durationMs = durationMs,
                mimeType = mime.ifBlank { "audio/mpeg" }
            )
            existing.add(0, track)
            existingHashes.add(hash)
            imported++
            entries.add(SalawatImportReportEntry(fileName, SalawatImportStatus.IMPORTED, durationMs, destFile.absolutePath))
        }

        if (imported > 0) {
            saveTracks(context, existing)
            if (getSelectedTrackId(context) == null) {
                setSelectedTrackId(context, existing.firstOrNull()?.id)
            }
        }
        val report = SalawatImportReport(
            discoveredCount = uris.size,
            importedCount = imported,
            duplicateCount = duplicates,
            invalidCount = invalid,
            entries = entries
        )
        saveImportReport(context, report)
        return report
    }

    /**
     * Selects the next enabled track according to FIXED, SEQUENTIAL, or RANDOM playback mode.
     */
    fun pickNextTrack(
        context: Context,
        tracks: List<SalawatAudioTrack> = loadTracks(context),
        mode: SalawatPlaybackMode = getPlaybackMode(context),
        selectedTrackId: String? = getSelectedTrackId(context)
    ): SalawatAudioTrack? {
        val enabled = tracks.filter { it.isEnabled }
        if (enabled.isEmpty()) return null
        return when (mode) {
            SalawatPlaybackMode.FIXED -> enabled.firstOrNull { it.id == selectedTrackId } ?: enabled.first()
            SalawatPlaybackMode.SEQUENTIAL -> {
                val prefs = SafePrefs.getSharedPreferences(context, PREF_NAME)
                val lastIdx = prefs.getInt(KEY_LAST_SEQ_INDEX, -1)
                val nextIdx = (lastIdx + 1) % enabled.size
                prefs.edit().putInt(KEY_LAST_SEQ_INDEX, nextIdx).apply()
                enabled[nextIdx]
            }
            SalawatPlaybackMode.RANDOM -> enabled[Random.nextInt(enabled.size)]
        }
    }

    /**
     * Non-overlapping playback helper (stops any prior Salawat preview & requests transient AudioFocus).
     */
    fun playTrack(context: Context, track: SalawatAudioTrack, onError: (String) -> Unit = {}) {
        stopPlayback(context)
        val file = File(track.storagePath)
        if (!file.exists()) {
            onError("ملف التسجيل الصوتي غير موجود")
            return
        }
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && am != null) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .build()
                am.requestAudioFocus(req)
                activeFocusRequest = req
            }
            val mp = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(file.absolutePath)
                setOnCompletionListener { stopPlayback(context) }
                setOnErrorListener { _, _, _ ->
                    stopPlayback(context)
                    onError("تعذر تشغيل هذا التسجيل الصوتي")
                    true
                }
                prepare()
                start()
            }
            activePlayer = mp
            _playingTrackId.value = track.id
        }.onFailure {
            stopPlayback(context)
            onError("تعذر تشغيل هذا التسجيل الصوتي")
        }
    }

    fun stopPlayback(context: Context? = null) {
        runCatching {
            activePlayer?.stop()
        }
        runCatching {
            activePlayer?.release()
        }
        activePlayer = null
        _playingTrackId.value = null
        if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            activeFocusRequest?.let { req -> runCatching { am?.abandonAudioFocusRequest(req) } }
        }
        activeFocusRequest = null
    }

    fun loadLastImportReport(context: Context): SalawatImportReport? {
        val raw = SafePrefs.getSharedPreferences(context, PREF_NAME).getString(KEY_LAST_REPORT_JSON, "").orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("entries") ?: JSONArray()
            val entries = buildList {
                for (i in 0 until arr.length()) {
                    val e = arr.optJSONObject(i) ?: continue
                    val st = runCatching { SalawatImportStatus.valueOf(e.optString("status")) }
                        .getOrDefault(SalawatImportStatus.INVALID_OR_UNSUPPORTED)
                    add(
                        SalawatImportReportEntry(
                            fileName = e.optString("name"),
                            status = st,
                            durationMs = e.optLong("durationMs", 0L),
                            storageLocation = e.optString("loc"),
                            detail = e.optString("detail")
                        )
                    )
                }
            }
            SalawatImportReport(
                discoveredCount = obj.optInt("discovered", 0),
                importedCount = obj.optInt("imported", 0),
                duplicateCount = obj.optInt("duplicate", 0),
                invalidCount = obj.optInt("invalid", 0),
                scannedAtMs = obj.optLong("scannedAt", 0L),
                entries = entries
            )
        }.getOrNull()
    }

    private fun saveImportReport(context: Context, report: SalawatImportReport) {
        val arr = JSONArray()
        report.entries.take(50).forEach { e ->
            arr.put(
                JSONObject()
                    .put("name", e.fileName)
                    .put("status", e.status.name)
                    .put("durationMs", e.durationMs)
                    .put("loc", e.storageLocation)
                    .put("detail", e.detail)
            )
        }
        val obj = JSONObject()
            .put("discovered", report.discoveredCount)
            .put("imported", report.importedCount)
            .put("duplicate", report.duplicateCount)
            .put("invalid", report.invalidCount)
            .put("scannedAt", report.scannedAtMs)
            .put("entries", arr)
        SafePrefs.getSharedPreferences(context, PREF_NAME)
            .edit()
            .putString(KEY_LAST_REPORT_JSON, obj.toString())
            .apply()
    }

    private fun extractDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF]"), "_").take(64)

    private fun prettifyTitle(rawFileName: String): String =
        rawFileName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim().ifBlank { "صلاة على النبي ﷺ" }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
