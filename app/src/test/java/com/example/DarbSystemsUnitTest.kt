package com.example

import com.example.data.local.OfflineIslamicData
import com.example.data.local.SalawatAudioLibrary
import com.example.data.local.SalawatStore
import com.example.data.model.KhatmaPlan
import com.example.data.model.KhatmaUnit
import com.example.data.model.MuezzinDiscoveryRequest
import com.example.data.model.MuezzinItem
import com.example.data.model.MuezzinRequestStatus
import com.example.data.model.ReciterOption
import com.example.data.remote.XKiroAiClient
import com.example.data.remote.XKiroConfig
import com.example.data.remote.XKiroErrorKind
import com.example.data.repository.MuezzinDiscoveryRepository
import com.example.data.repository.OfflineQuranRepository
import com.example.data.repository.QuranTextIntegrityVerifier
import com.example.data.repository.ReciterRepository
import com.example.sensor.QiblaMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DarbSystemsUnitTest {

    @Test
    fun xkiroConfigAndErrorHandlingWorkExplicitly() {
        val placeholder = XKiroConfig(
            baseUrl = "https://api.xkiro.com/v1",
            modelId = "qwen/qwen3.8-max:free",
            apiKey = "USER_PROVIDED_SECRET"
        )
        assertFalse(placeholder.isConfigured)
        assertEquals(
            "https://api.xkiro.com/v1/chat/completions",
            placeholder.chatCompletionsEndpoint()
        )

        val err401 = XKiroAiClient.mapHttpError(401, """{"error":{"message":"Missing ClientApiKey"}}""")
        assertEquals(XKiroErrorKind.AUTHENTICATION_FAILED, err401.kind)

        val err429Rate = XKiroAiClient.mapHttpError(429, """{"error":{"message":"Too many requests"}}""")
        assertEquals(XKiroErrorKind.RATE_LIMITED, err429Rate.kind)

        val err429Quota = XKiroAiClient.mapHttpError(429, """{"error":{"message":"Daily quota exceeded"}}""")
        assertEquals(XKiroErrorKind.QUOTA_EXCEEDED, err429Quota.kind)

        val err402 = XKiroAiClient.mapHttpError(402, """{"error":{"message":"Insufficient credits"}}""")
        assertEquals(XKiroErrorKind.QUOTA_EXCEEDED, err402.kind)

        val parsed = XKiroAiClient.extractAssistantContent(
            """{"choices":[{"message":{"role":"assistant","content":"OK"}}]}"""
        )
        assertEquals("OK", parsed)
        assertNull(XKiroAiClient.extractAssistantContent("""{"unexpected":true}"""))
    }

    @Test
    fun officialKfgqpcMushafPassesFullIntegrityVerification() {
        val candidates = listOf(
            File("src/main/assets/${OfflineQuranRepository.KFGQPC_ASSET_FILE}"),
            File("app/src/main/assets/${OfflineQuranRepository.KFGQPC_ASSET_FILE}")
        )
        val assetFile = candidates.firstOrNull { it.exists() }
        assertNotNull("KFGQPC asset file must exist in app/src/main/assets", assetFile)

        val rawBytes = assetFile!!.readBytes()
        val jsonText = rawBytes.toString(Charsets.UTF_8)
        val book = OfflineQuranRepository.parseAnyQuranJson(jsonText, loadedFromLocalCache = true)
        val report = QuranTextIntegrityVerifier.verify(book, rawBytes)

        assertTrue("KFGQPC integrity issues: ${report.issues}", report.isValid)
        assertEquals(114, report.totalSurahs)
        assertEquals(6236, report.totalAyahs)
        assertEquals(604, report.totalPages)
        assertEquals(30, report.totalJuz)
        assertEquals(0, report.emptyAyahCount)
        assertEquals(OfflineQuranRepository.KFGQPC_EXPECTED_SHA256, report.sha256Hex)
        assertTrue(book.isOfficialKfgqpcEdition)
    }

    @Test
    fun muezzinDiscoveryRejectsFabricatedUrlsAndChecksLicenses() {
        val plan = MuezzinDiscoveryRepository.parseAiNormalizationPlan(
            """{"normalized_arabic":"علي ملا","normalized_english":"Ali Mulla","search_queries":["Ali Mulla adhan","https://evil.example/fake.mp3","علي ملا أذان"]}""",
            fallbackName = "علي ملا"
        )
        assertNotNull(plan)
        assertEquals("علي ملا", plan!!.normalizedArabic)
        assertEquals("Ali Mulla", plan.normalizedEnglish)
        assertFalse(plan.searchQueries.any { it.contains("http") })

        assertTrue(MuezzinDiscoveryRepository.isPermissiveLicense("https://creativecommons.org/licenses/by/4.0/"))
        assertTrue(MuezzinDiscoveryRepository.isPermissiveLicense("https://creativecommons.org/publicdomain/zero/1.0/"))
        assertFalse(MuezzinDiscoveryRepository.isPermissiveLicense("All rights reserved"))
        assertFalse(MuezzinDiscoveryRepository.isPermissiveLicense(""))

        val catalog = listOf(
            MuezzinItem(id = "makkah_1", name = "علي أحمد ملا", subtitle = "المسجد الحرام")
        )
        assertNotNull(MuezzinDiscoveryRepository.findExistingMatch("علي احمد ملا", catalog))
        assertTrue(
            MuezzinDiscoveryRepository.isDuplicateRequest(
                "مصطفى إسماعيل",
                listOf(MuezzinDiscoveryRequest(id = "1", muezzinName = "مصطفى اسماعيل", status = MuezzinRequestStatus.PENDING_REVIEW))
            )
        )
    }

    @Test
    fun salawatAudioHelpersAndQuietHoursWork() {
        assertTrue(SalawatAudioLibrary.isSupportedFileName("salawat_1.mp3"))
        assertTrue(SalawatAudioLibrary.isSupportedFileName("dhikr.m4a"))
        assertFalse(SalawatAudioLibrary.isSupportedFileName("notes.txt"))

        val h1 = SalawatAudioLibrary.computeSha256("abc".toByteArray())
        val h2 = SalawatAudioLibrary.computeSha256("abc".toByteArray())
        val h3 = SalawatAudioLibrary.computeSha256("xyz".toByteArray())
        assertEquals(h1, h2)
        assertTrue(h1 != h3)

        assertTrue(SalawatStore.isWithinQuietHours(23, 23, 6))
        assertTrue(SalawatStore.isWithinQuietHours(2, 23, 6))
        assertFalse(SalawatStore.isWithinQuietHours(12, 23, 6))
        assertFalse(SalawatStore.isWithinQuietHours(2, 0, 0))
    }

    @Test
    fun khatmaPlannerSupportsAllFiveUnitsAndCatchUp() {
        val now = 1_700_000_000_000L
        val plan = KhatmaPlan(
            id = "k1",
            title = "ختمة رمضان",
            totalDays = 30,
            unit = KhatmaUnit.JUZ,
            startDateMillis = now - 5L * 86_400_000L,
            restDaysOfWeek = setOf(Calendar.FRIDAY),
            completedPages = 60
        )
        assertEquals(5, KhatmaUnit.entries.size)
        assertEquals(544, plan.remainingPages)
        assertEquals(4, plan.currentJuz)
        assertTrue(plan.effectiveReadingDays() < 30)
        assertTrue(plan.calculateCatchUpPagesPerDay(now) > plan.recommendedPagesPerDay)
        assertTrue(plan.isBehindSchedule(now))
    }

    @Test
    fun qiblaMathHandlesWrapAroundAndDeclination() {
        assertEquals(2f, QiblaMath.shortestAngleDelta(359f, 1f), 0.01f)
        assertEquals(-2f, QiblaMath.shortestAngleDelta(1f, 359f), 0.01f)
        val smoothed = QiblaMath.smoothAzimuth(359f, 1f, 0.5f)
        assertEquals(0f, smoothed, 0.01f)
        assertTrue(QiblaMath.isAlignedToQibla(136f, 134f))
        assertFalse(QiblaMath.isAlignedToQibla(200f, 134f))
        val makkahBearing = QiblaMath.calculateQiblaBearing(30.0444, 31.2357)
        assertTrue(makkahBearing in 130f..145f)
    }

    @Test
    fun voiceIntegrityPreventsCrossReciterFallbackAndDeduplicates() {
        val nonAlafasy = ReciterOption(
            id = "test_shuraym",
            arabicName = "سعود الشريم",
            riwayahName = "حفص عن عاصم - مرتل",
            serverUrl = "https://server7.mp3quran.net/shur"
        )
        val urls = nonAlafasy.buildCandidateAudioUrls(1)
        assertFalse("Must never fall back to ar.alafasy", urls.any { it.contains("alafasy", true) })

        val badFallbacks = OfflineIslamicData.reciters.filter {
            val f = it.fallbackUrlTemplate.orEmpty()
            !it.id.contains("alafasy") && f.contains("alafasy", true)
        }
        assertTrue("Unexpected Alafasy cross-fallback: $badFallbacks", badFallbacks.isEmpty())

        val deduped = ReciterRepository.deduplicateReciters(
            listOf(
                ReciterOption("1", "مشاري راشد العفاسي", "حفص عن عاصم - مرتل", "https://a.example"),
                ReciterOption("2", "مشاري راشد العفاسي", "حفص عن عاصم - مرتل", "https://b.example"),
                ReciterOption("3", "مشاري راشد العفاسي", "حفص عن عاصم - مجود", "https://c.example")
            )
        )
        assertEquals(2, deduped.size)
    }
}
