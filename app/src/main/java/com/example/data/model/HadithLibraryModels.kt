package com.example.data.model

/**
 * Dynamic Hadith book entry loaded from `adhan-repo/hadith/hadith_index.json`
 * (cached locally in `filesDir/hadith/hadith_index.json` with built-in offline fallback).
 */
data class HadithBookItem(
    val slug: String,
    val title: String,
    val author: String,
    val sizeLabel: String = "",
    val url: String = "",
    val subtitle: String = "",
    val expectedCount: Int = 0
) {
    /** Stable normalized identifier matching legacy IDs (e.g., "ara-bukhari" -> "bukhari"). */
    val normalizedId: String
        get() = slug.trim().lowercase().removePrefix("ara-").removeSuffix(".min.json").removeSuffix(".json")

    companion object {
        /**
         * Built-in offline fallback catalog used only if the device has never fetched
         * `hadith_index.json` yet and starts completely offline.
         */
        val DEFAULT_FALLBACK_CATALOG: List<HadithBookItem> = listOf(
            HadithBookItem(
                slug = "ara-bukhari",
                title = "صحيح البخاري",
                author = "الإمام محمد بن إسماعيل البخاري",
                sizeLabel = "8.4 MB",
                subtitle = "أصح الكتب بعد كتاب الله عز وجل",
                expectedCount = 7563
            ),
            HadithBookItem(
                slug = "ara-muslim",
                title = "صحيح مسلم",
                author = "الإمام مسلم بن الحجاج النيسابوري",
                sizeLabel = "7.6 MB",
                subtitle = "الجامع الصحيح المسند من حديث رسول الله ﷺ",
                expectedCount = 7563
            ),
            HadithBookItem(
                slug = "ara-abudawud",
                title = "سنن أبي داود",
                author = "الإمام سليمان بن الأشعث السجستاني",
                sizeLabel = "5.4 MB",
                subtitle = "من أمهات كتب السنن والأحكام الفقهية",
                expectedCount = 5274
            ),
            HadithBookItem(
                slug = "ara-tirmidhi",
                title = "جامع الترمذي",
                author = "الإمام محمد بن عيسى الترمذي",
                sizeLabel = "4.8 MB",
                subtitle = "الجامع الكبير في السنن والعلل والفقه",
                expectedCount = 3956
            ),
            HadithBookItem(
                slug = "ara-nasai",
                title = "سنن النسائي",
                author = "الإمام أحمد بن شعيب النسائي",
                sizeLabel = "5.6 MB",
                subtitle = "المجتبى من السنن الصغرى",
                expectedCount = 5758
            ),
            HadithBookItem(
                slug = "ara-ibnmajah",
                title = "سنن ابن ماجه",
                author = "الإمام محمد بن يزيد بن ماجه القزويني",
                sizeLabel = "4.3 MB",
                subtitle = "سادس الكتب الستة في السنة النبوية",
                expectedCount = 4341
            )
        )
    }
}

/**
 * Legacy enum retained for built-in offline enrichment (narrators & explanations for famous hadiths).
 */
enum class HadithBookCollection(
    val id: String,
    val arabicTitle: String
) {
    NAWAWI("nawawi", "الأربعون النووية"),
    BUKHARI("bukhari", "صحيح البخاري"),
    MUSLIM("muslim", "صحيح مسلم"),
    ABUDAWUD("abudawud", "سنن أبي داود"),
    TIRMIDHI("tirmidhi", "جامع الترمذي"),
    NASAI("nasai", "سنن النسائي"),
    IBNMAJAH("ibnmajah", "سنن ابن ماجه");

    companion object {
        fun fromSlugOrId(raw: String): HadithBookCollection? {
            val clean = raw.trim().lowercase()
                .removePrefix("ara-")
                .removeSuffix(".min.json")
                .removeSuffix(".json")
            return entries.find { it.id == clean }
        }
    }
}

data class HadithSection(
    val number: String,
    val title: String,
    val hadithCount: Int
)

data class ParsedHadithBook(
    val sections: List<HadithSection>,
    val hadiths: List<LibraryHadith>
)

data class OfflineHadithBookMeta(
    val bookSlug: String,
    val isDownloaded: Boolean,
    val actualCount: Int,
    val fileSizeBytes: Long
)

object HadithChapters {
    const val ALL = "الكل"
    const val FAVORITES = "المفضلة"
    const val IMAN = "باب الإيمان"
    const val SALAH = "باب الصلاة"
    const val ZIKR = "باب الذكر والدعاء"
    const val AKHLAQ = "باب الأخلاق والبر"
    const val SIYAM = "باب الصيام"
    const val TAWBAH = "باب التوبة والرحمة"
    const val GENERAL = "أبواب متنوعة"

    fun classifyChapter(arabicText: String, bookSectionName: String = ""): String {
        val combined = "$bookSectionName $arabicText"
        return when {
            combined.contains("الصلاة") || combined.contains("صلى") || combined.contains("المسجد") ||
                combined.contains("الفجر") || combined.contains("الركوع") || combined.contains("السجود") ||
                combined.contains("الوضوء") || combined.contains("الطهور") -> SALAH

            combined.contains("صام") || combined.contains("الصيام") || combined.contains("الصوم") ||
                combined.contains("رمضان") || combined.contains("السحور") || combined.contains("الصائمين") -> SIYAM

            combined.contains("التوبة") || combined.contains("تاب") || combined.contains("الرحمة") ||
                combined.contains("رحمتي") || combined.contains("مغفرة") || combined.contains("غفر") ||
                combined.contains("استغفر") || combined.contains("الذنوب") -> TAWBAH

            combined.contains("الذكر") || combined.contains("ذكرني") || combined.contains("سبحان") ||
                combined.contains("الدعاء") || combined.contains("يدعوني") || combined.contains("الحمد") ||
                combined.contains("لا إله إلا الله") -> ZIKR

            combined.contains("البر") || combined.contains("الخلق") || combined.contains("الوالدين") ||
                combined.contains("الرحم") || combined.contains("الصدق") || combined.contains("أخيه") ||
                combined.contains("جاره") || combined.contains("لا تغضب") || combined.contains("الحياء") ||
                combined.contains("الظلم") || combined.contains("صدقة") -> AKHLAQ

            combined.contains("الإيمان") || combined.contains("يؤمن") || combined.contains("الإسلام") ||
                combined.contains("النية") || combined.contains("النيات") || combined.contains("التوحيد") ||
                combined.contains("الشرك") || combined.contains("القدر") || combined.contains("العلم") -> IMAN

            else -> GENERAL
        }
    }
}

data class LibraryHadith(
    val uid: String, // e.g. "ara-bukhari_1"
    val bookSlug: String,
    val bookTitle: String,
    val number: Int,
    val arabicNumber: Int = number,
    val sectionNumber: String = "",
    val sectionTitle: String = "",
    val referenceBook: Int = 0,
    val referenceHadith: Int = 0,
    val chapter: String = HadithChapters.GENERAL,
    val title: String = "",
    val narrator: String = "",
    val text: String,
    val explanation: String = "",
    val source: String,
    val normalizedSearchText: String = ""
)
