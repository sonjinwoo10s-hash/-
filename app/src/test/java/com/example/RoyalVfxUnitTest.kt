package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.ui.vfx.PrayerAtmosphere
import com.example.ui.vfx.RoyalVfxLevel
import com.example.ui.vfx.RoyalVfxRuntimeState
import com.example.ui.vfx.RoyalVfxSettings
import com.example.ui.vfx.RoyalVfxStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoyalVfxUnitTest {

    @Before
    fun setUp() {
        RoyalVfxStore.resetForTest()
    }

    @Test
    fun prayerAtmosphere_resolvesAllFiveWindowsFromNextPrayerKey() {
        assertEquals(
            PrayerAtmosphere.FAJR,
            PrayerAtmosphere.resolveFromPrayerTimes(nextPrayerKey = "Dhuhr", hourOfDay = 12)
        )
        assertEquals(
            PrayerAtmosphere.DHUHR,
            PrayerAtmosphere.resolveFromPrayerTimes(nextPrayerKey = "Asr", hourOfDay = 14)
        )
        assertEquals(
            PrayerAtmosphere.ASR,
            PrayerAtmosphere.resolveFromPrayerTimes(nextPrayerKey = "Maghrib", hourOfDay = 16)
        )
        assertEquals(
            PrayerAtmosphere.MAGHRIB,
            PrayerAtmosphere.resolveFromPrayerTimes(nextPrayerKey = "Isha", hourOfDay = 18)
        )
        assertEquals(
            PrayerAtmosphere.ISHA,
            PrayerAtmosphere.resolveFromPrayerTimes(nextPrayerKey = "Fajr", hourOfDay = 22)
        )
    }

    @Test
    fun prayerAtmosphere_fromCurrentPrayerKeyMatchesExactPrayer() {
        assertEquals(PrayerAtmosphere.FAJR, PrayerAtmosphere.fromCurrentPrayerKey("Fajr", hourOfDay = 22))
        assertEquals(PrayerAtmosphere.MAGHRIB, PrayerAtmosphere.fromCurrentPrayerKey("Maghrib", hourOfDay = 12))
        assertEquals(PrayerAtmosphere.ISHA, PrayerAtmosphere.fromCurrentPrayerKey("Isha", hourOfDay = 8))
        assertTrue(PrayerAtmosphere.ISHA.hasStarfield)
        assertFalse(PrayerAtmosphere.DHUHR.hasStarfield)
    }

    @Test
    fun prayerAtmosphere_fallsBackToClockHourWhenPrayerKeyMissing() {
        assertEquals(PrayerAtmosphere.FAJR, PrayerAtmosphere.resolveFromPrayerTimes(null, hourOfDay = 5))
        assertEquals(PrayerAtmosphere.DHUHR, PrayerAtmosphere.resolveFromPrayerTimes(null, hourOfDay = 11))
        assertEquals(PrayerAtmosphere.ASR, PrayerAtmosphere.resolveFromPrayerTimes(null, hourOfDay = 15))
        assertEquals(PrayerAtmosphere.MAGHRIB, PrayerAtmosphere.resolveFromPrayerTimes(null, hourOfDay = 18))
        assertEquals(PrayerAtmosphere.ISHA, PrayerAtmosphere.resolveFromPrayerTimes(null, hourOfDay = 23))
    }

    @Test
    fun vfxRuntimeState_respectsLifecyclePauseAndReducedModes() {
        val fullResumed = RoyalVfxRuntimeState(
            settings = RoyalVfxSettings(level = RoyalVfxLevel.FULL),
            isLifecycleResumed = true,
            atmosphere = PrayerAtmosphere.ISHA
        )
        assertTrue(fullResumed.enableParticles)
        assertTrue(fullResumed.enableLightRays)
        assertTrue(fullResumed.enableMovingPattern)
        assertEquals(20, fullResumed.particleCount)

        val fullPaused = fullResumed.copy(isLifecycleResumed = false)
        assertFalse(fullPaused.isVfxActive)
        assertFalse(fullPaused.enableParticles)
        assertFalse(fullPaused.enableLightRays)
        assertEquals(0, fullPaused.particleCount)

        val reduced = RoyalVfxRuntimeState(
            settings = RoyalVfxSettings(level = RoyalVfxLevel.REDUCED),
            isLifecycleResumed = true,
            atmosphere = PrayerAtmosphere.DHUHR
        )
        assertTrue(reduced.enableParticles)
        assertFalse(reduced.enableMovingPattern)
        assertEquals(8, reduced.particleCount)

        val off = RoyalVfxRuntimeState(
            settings = RoyalVfxSettings(level = RoyalVfxLevel.OFF),
            isLifecycleResumed = true,
            atmosphere = PrayerAtmosphere.ISHA
        )
        assertFalse(off.enableParticles)
        assertFalse(off.enableTransitions)
        assertFalse(off.enableAtmosphere)
        assertFalse(off.enableAmbientStars)
        assertEquals(0, off.particleCount)
    }

    @Test
    fun vfxStore_persistsLevelAndTogglesAcrossReload() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        RoyalVfxStore.setLevel(context, RoyalVfxLevel.REDUCED)
        RoyalVfxStore.setDecorativeAnimationsEnabled(context, false)
        RoyalVfxStore.setPrayerAtmosphereEnabled(context, false)

        RoyalVfxStore.resetForTest()
        val reloaded = RoyalVfxStore.load(context)

        assertEquals(RoyalVfxLevel.REDUCED, reloaded.level)
        assertFalse(reloaded.decorativeAnimationsEnabled)
        assertFalse(reloaded.prayerAtmosphereEnabled)
    }
}
