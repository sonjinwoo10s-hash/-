package com.example.data.model

enum class SalawatPlaybackMode(val arabicLabel: String) {
    FIXED("ثابت (تسجيل واحد مختار)"),
    SEQUENTIAL("تتابع تلقائي"),
    RANDOM("تدوير عشوائي")
}

data class SalawatAudioTrack(
    val id: String,
    val displayName: String,
    val storagePath: String,
    val isAsset: Boolean = false,
    val sha256Hash: String,
    val durationMs: Long = 0L,
    val mimeType: String = "audio/mpeg",
    val isFavorite: Boolean = false,
    val isEnabled: Boolean = true,
    val addedAtMs: Long = System.currentTimeMillis()
) {
    fun formattedDuration(): String {
        if (durationMs <= 0L) return "غير محدد"
        val totalSec = durationMs / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%d:%02d".format(mins, secs)
    }
}

enum class SalawatImportStatus(val arabicLabel: String) {
    IMPORTED("تم الاستيراد بنجاح"),
    DUPLICATE("مكرر (نفس البصمة SHA-256)"),
    INVALID_OR_UNSUPPORTED("ملف غير صالح أو صيغة غير مدعومة")
}

data class SalawatImportReportEntry(
    val fileName: String,
    val status: SalawatImportStatus,
    val durationMs: Long = 0L,
    val storageLocation: String = "",
    val detail: String = ""
)

data class SalawatImportReport(
    val discoveredCount: Int = 0,
    val importedCount: Int = 0,
    val duplicateCount: Int = 0,
    val invalidCount: Int = 0,
    val scannedAtMs: Long = System.currentTimeMillis(),
    val entries: List<SalawatImportReportEntry> = emptyList()
)
