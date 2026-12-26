package com.example.data.model

enum class MuezzinRequestStatus(val arabicLabel: String) {
    MATCHED_LOCAL("متاح بالفعل في المكتبة"),
    PENDING_REVIEW("قيد المراجعة والتحقق من الترخيص"),
    DUPLICATE_REQUEST("تم تسجيل الطلب مسبقاً"),
    APPROVED_LICENSED("مُعتمد ومضاف"),
    NOW_AVAILABLE("أصبح متاحاً في المكتبة!")
}

data class MuezzinCandidateMetadata(
    val title: String,
    val sourceUrl: String,
    val sourceDomain: String,
    val licenseText: String,
    val format: String = "",
    val isLicenseVerified: Boolean = false,
    val identityMatchNote: String = ""
)

data class MuezzinDiscoveryAiPlan(
    val normalizedArabic: String,
    val normalizedEnglish: String,
    val searchQueries: List<String>
)

data class MuezzinDiscoveryRequest(
    val id: String,
    val muezzinName: String,
    val regionOrMosque: String = "",
    val notes: String = "",
    val referenceUrl: String = "",
    val status: MuezzinRequestStatus = MuezzinRequestStatus.PENDING_REVIEW,
    val matchedMuezzinId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val isLicenseVerified: Boolean = false,
    val normalizedQueries: List<String> = emptyList(),
    val candidatesFound: List<MuezzinCandidateMetadata> = emptyList(),
    val notifiedAvailable: Boolean = false
)
