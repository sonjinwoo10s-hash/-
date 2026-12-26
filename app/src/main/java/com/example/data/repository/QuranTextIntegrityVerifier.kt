package com.example.data.repository

import java.security.MessageDigest

data class QuranIntegrityReport(
    val isValid: Boolean,
    val totalSurahs: Int,
    val totalAyahs: Int,
    val totalPages: Int,
    val totalJuz: Int,
    val emptyAyahCount: Int,
    val sha256Hex: String,
    val issues: List<String> = emptyList()
)

/**
 * Verifies verbatim integrity of the Madinah Mushaf (Hafs 'an Asim) dataset without ever mutating
 * or rewriting the original Quran text.
 */
object QuranTextIntegrityVerifier {
    const val EXPECTED_SURAHS = 114
    const val EXPECTED_AYAHS = 6236
    const val EXPECTED_MIN_PAGES = 604
    const val EXPECTED_JUZ = 30

    /**
     * Computes lowercase SHA-256 hex digest of raw UTF-8 JSON bytes for tamper verification.
     */
    fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return buildString(digest.size * 2) {
            for (b in digest) {
                val hex = (b.toInt() and 0xFF).toString(16)
                if (hex.length == 1) append('0')
                append(hex)
            }
        }
    }

    fun verify(book: OfflineMushafBook, rawBytes: ByteArray? = null): QuranIntegrityReport {
        val allAyahs = book.pages.flatMap { page -> page.blocks.flatMap { it.ayahs } }
        val surahNumbers = allAyahs.map { it.surahNumber }.toSet()
        val juzNumbers = allAyahs.map { it.juz }.toSet()
        val pageNumbers = book.pages.map { it.pageNumber }.toSet()
        val emptyCount = allAyahs.count { it.text.isBlank() }

        val issues = mutableListOf<String>()
        if (surahNumbers.size != EXPECTED_SURAHS) {
            issues.add("Surah count mismatch: ${surahNumbers.size} != $EXPECTED_SURAHS")
        }
        if (allAyahs.size != EXPECTED_AYAHS) {
            issues.add("Ayah count mismatch: ${allAyahs.size} != $EXPECTED_AYAHS")
        }
        if (pageNumbers.size < EXPECTED_MIN_PAGES) {
            issues.add("Page count mismatch: ${pageNumbers.size} < $EXPECTED_MIN_PAGES")
        }
        if (juzNumbers.size != EXPECTED_JUZ) {
            issues.add("Juz count mismatch: ${juzNumbers.size} != $EXPECTED_JUZ")
        }
        if (emptyCount > 0) {
            issues.add("Found $emptyCount empty ayahs")
        }
        // Verify Al-Fatihah opening verse preserves authentic diacritics
        val fatihah1 = allAyahs.firstOrNull { it.surahNumber == 1 && it.numberInSurah == 1 }?.text.orEmpty()
        if (!fatihah1.contains('ِ') && !fatihah1.contains('َ') && !fatihah1.contains('ُ')) {
            issues.add("Al-Fatihah diacritics check failed")
        }

        val sha = if (rawBytes != null) computeSha256(rawBytes) else ""
        return QuranIntegrityReport(
            isValid = issues.isEmpty(),
            totalSurahs = surahNumbers.size,
            totalAyahs = allAyahs.size,
            totalPages = pageNumbers.size,
            totalJuz = juzNumbers.size,
            emptyAyahCount = emptyCount,
            sha256Hex = sha,
            issues = issues
        )
    }

    /**
     * Strips ONLY the trailing KFGQPC non-breaking space + Arabic-Indic ayah marker (e.g. "\u00A0١")
     * for display when the UI renders its own ornate ayah medallion, while preserving every letter,
     * diacritic, small alif, sukoon, and Uthmani stop sign untouched.
     */
    fun stripTrailingAyahDigitsOnly(rawKfgqpcText: String): String {
        return rawKfgqpcText
            .replace(Regex("[\\u00A0\\s]*[\\u0660-\\u06690-9]+\\s*$"), "")
            .trim()
    }
}
