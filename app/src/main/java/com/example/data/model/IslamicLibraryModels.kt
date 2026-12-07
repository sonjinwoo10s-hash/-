package com.example.data.model

enum class LibraryTopTab(val id: String, val arabicLabel: String) {
    PDF_BOOKS("pdf_books", "الكتب (PDF)"),
    HADITH_ENCYCLOPEDIA("hadith_encyclopedia", "موسوعة الحديث"),
    COURSES("courses", "الدورات العلمية")
}

object LibraryCategoryKeys {
    const val ALL = "الكل"
    const val MY_LIBRARY = "مكتبتي / المحمّلة"
    const val DEFAULT_CATEGORY = "الثقافة الإسلامية العامة"

    /**
     * Preserves any Arabic category string verbatim while gracefully mapping legacy bundled
     * ASCII category IDs and falling back to [DEFAULT_CATEGORY] when blank.
     */
    fun normalizeCategory(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return DEFAULT_CATEGORY
        return when (trimmed.lowercase()) {
            "quran_tafsir" -> "القرآن والتفسير"
            "hadith" -> "الحديث وعلومه"
            "aqeedah" -> "التوحيد والعقيدة"
            "fiqh" -> "الفقه والعبادات"
            "seerah" -> "السيرة النبوية"
            "raqaiq" -> "الرقائق والتزكية"
            "adhkar_dua" -> "الأدعية والأذكار"
            else -> trimmed
        }
    }
}

data class LibraryCategoryChip(
    val key: String,
    val label: String,
    val count: Int
)

data class LibraryBook(
    val id: String,
    val title: String,
    val author: String,
    val category: String = LibraryCategoryKeys.DEFAULT_CATEGORY,
    val description: String,
    val pdfUrl: String,
    val pagesCount: Int = 0,
    val sizeLabel: String = "",
    val fallbackPdfUrls: List<String> = emptyList()
) {
    fun allCandidateUrls(): List<String> = buildList {
        if (pdfUrl.isNotBlank()) add(pdfUrl.trim())
        fallbackPdfUrls.map { it.trim() }.filter { it.isNotBlank() }.forEach { add(it) }
    }.distinct()
}

enum class LibraryReaderMode {
    OFFLINE_PDF,
    ONLINE_NATIVE_CACHE_PDF,
    ONLINE_ARCHIVE_EMBED
}

enum class PdfReadingTheme(val arabicLabel: String) {
    LIGHT("نهاري"),
    SEPIA("ورقي دافئ"),
    NIGHT("ليلي")
}

data class LibraryReaderSession(
    val book: LibraryBook,
    val mode: LibraryReaderMode,
    val localFilePath: String? = null,
    val archiveEmbedUrl: String? = null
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
    val selectedTopTab: LibraryTopTab = LibraryTopTab.PDF_BOOKS,
    val books: List<LibraryBook> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshingCatalog: Boolean = false,
    val catalogStatusMessage: String? = null,
    val searchQuery: String = "",
    val selectedCategory: String = LibraryCategoryKeys.ALL,
    val downloadedBookIds: Set<String> = emptySet(),
    val downloadedBookSizes: Map<String, Long> = emptyMap(),
    val activeDownload: LibraryDownloadProgress? = null,
    val onlinePreviewBook: LibraryBook? = null,
    val onlinePreviewProgress: LibraryDownloadProgress? = null,
    val pendingDownloadBook: LibraryBook? = null,
    val pendingDownloadSizeLabel: String? = null,
    val isFetchingHeadSize: Boolean = false,
    val pendingDeleteBook: LibraryBook? = null,
    val readerSession: LibraryReaderSession? = null,
    val readingStates: Map<String, LibraryBookReadingState> = emptyMap(),
    val errorMessage: String? = null
)
