package com.example.data.model

data class SalawatPhrase(
    val id: String,
    val titleArabic: String,
    val textArabic: String,
    val sourceArabic: String
)

data class SalawatReminderHistoryEntry(
    val timestampMs: Long,
    val phraseTitle: String,
    val sourceLabel: String
)

data class SalawatSettings(
    val enabled: Boolean = false,
    val intervalMinutes: Int = 60,
    val selectedPhraseId: String = "ibrahimiyyah",
    val activeDaysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7), // Calendar.SUNDAY=1..SATURDAY=7
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 6,
    val maxPerDay: Int = 12,
    val todaySentCount: Int = 0,
    val todayDateKey: String = "",
    val totalSentCount: Int = 0,
    val userCounter: Int = 0
)

object VerifiedSalawatLibrary {
    val phrases: List<SalawatPhrase> = listOf(
        SalawatPhrase(
            id = "ibrahimiyyah",
            titleArabic = "الصلاة الإبراهيمية",
            textArabic = "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا صَلَّيْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ. اللَّهُمَّ بَارِكْ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا بَارَكْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ.",
            sourceArabic = "متفق عليه (البخاري ومسلم)"
        ),
        SalawatPhrase(
            id = "short_authentic",
            titleArabic = "الصيغة المختصرة المباركة",
            textArabic = "اللَّهُمَّ صَلِّ وَسَلِّمْ وَبَارِكْ عَلَى نَبِيِّنَا مُحَمَّدٍ.",
            sourceArabic = "مأثورة صحيحة"
        ),
        SalawatPhrase(
            id = "salat_ten",
            titleArabic = "فضل الصلاة الواحدة بعشر",
            textArabic = "صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ — قال ﷺ: «مَنْ صَلَّى عَلَيَّ صَلَاةً صَلَّى اللَّهُ عَلَيْهِ بِهَا عَشْرًا».",
            sourceArabic = "رواه مسلم"
        ),
        SalawatPhrase(
            id = "friday_salawat",
            titleArabic = "صلاة يوم الجمعة وليلتها",
            textArabic = "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ عَبْدِكَ وَرَسُولِكَ النَّبِيِّ الْأُمِّيِّ وَعَلَى آلِ مُحَمَّدٍ وَسَلِّمْ تَسْلِيمًا.",
            sourceArabic = "صيغة مأثورة حسنة"
        )
    )

    fun byId(id: String): SalawatPhrase = phrases.firstOrNull { it.id == id } ?: phrases.first()
}
