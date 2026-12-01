package com.example.data.model

enum class LibraryCategory(
    val id: String,
    val arabicLabel: String
) {
    ALL("all", "الكل"),
    QURAN_TAFSIR("quran_tafsir", "القرآن والتفسير"),
    HADITH("hadith", "الحديث وعلومه"),
    AQEEDAH("aqeedah", "العقيدة"),
    FIQH("fiqh", "الفقه والعبادات"),
    SEERAH("seerah", "السيرة النبوية"),
    RAQAIQ("raqaiq", "الرقائق والتزكية"),
    ADHKAR_DUA("adhkar_dua", "الأدعية والأذكار"),
    MY_LIBRARY("my_library", "مكتبتي / المحمّلة");

    companion object {
        fun fromId(id: String): LibraryCategory {
            val clean = id.trim().lowercase()
            return entries.find { it.id == clean } ?: QURAN_TAFSIR
        }
    }
}

data class LibraryBook(
    val id: String,
    val title: String,
    val author: String,
    val category: String,
    val description: String,
    val pdfUrl: String,
    val pagesCount: Int = 0,
    val sizeLabel: String = "",
    val fallbackPdfUrls: List<String> = emptyList()
) {
    fun categoryEnum(): LibraryCategory = LibraryCategory.fromId(category)

    fun allCandidateUrls(): List<String> = buildList {
        if (pdfUrl.isNotBlank()) add(pdfUrl.trim())
        fallbackPdfUrls.map { it.trim() }.filter { it.isNotBlank() }.forEach { add(it) }
    }.distinct()
}

enum class LibraryReaderMode {
    OFFLINE_PDF,
    ONLINE_WEBVIEW
}

enum class PdfReadingTheme(val arabicLabel: String) {
    LIGHT("نهاري"),
    SEPIA("ورقي دافئ"),
    NIGHT("ليلي")
}

data class LibraryReaderSession(
    val book: LibraryBook,
    val mode: LibraryReaderMode,
    val localFilePath: String? = null
)

data class LibraryDownloadProgress(
    val bookId: String,
    val bytesRead: Long = 0L,
    val totalBytes: Long = -1L,
    val progressFraction: Float = 0f
)

data class LibraryBookReadingState(
    val lastPage: Int = 0,
    val bookmarkedPage: Int? = null,
    val totalPages: Int = 0
)

data class LibraryUiState(
    val books: List<LibraryBook> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshingCatalog: Boolean = false,
    val catalogStatusMessage: String? = null,
    val searchQuery: String = "",
    val selectedCategory: LibraryCategory = LibraryCategory.ALL,
    val downloadedBookIds: Set<String> = emptySet(),
    val downloadedBookSizes: Map<String, Long> = emptyMap(),
    val activeDownload: LibraryDownloadProgress? = null,
    val pendingDownloadBook: LibraryBook? = null,
    val pendingDownloadSizeLabel: String? = null,
    val isFetchingHeadSize: Boolean = false,
    val pendingDeleteBook: LibraryBook? = null,
    val readerSession: LibraryReaderSession? = null,
    val readingStates: Map<String, LibraryBookReadingState> = emptyMap(),
    val errorMessage: String? = null
)
