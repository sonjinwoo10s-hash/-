package com.example.ui.vfx

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.SafePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RoyalVfxLevel(
    val arabicLabel: String,
    val description: String
) {
    FULL(
        arabicLabel = "كامل",
        description = "أشعة ذهبية، ذرات ضوئية، إضاءة مواقيت وانتقالات ثلاثية الأبعاد"
    ),
    REDUCED(
        arabicLabel = "مخفف",
        description = "مؤثرات هادئة وموفرة للبطارية مع الحفاظ على الفخامة البصرية"
    ),
    OFF(
        arabicLabel = "إيقاف",
        description = "تعطيل كافة الحركات الزخرفية للأداء الأقصى وتوفير البطارية"
    )
}

data class RoyalVfxSettings(
    val level: RoyalVfxLevel = RoyalVfxLevel.FULL,
    val decorativeAnimationsEnabled: Boolean = true,
    val prayerAtmosphereEnabled: Boolean = true
)

data class RoyalVfxRuntimeState(
    val settings: RoyalVfxSettings = RoyalVfxSettings(),
    val isLifecycleResumed: Boolean = true,
    val atmosphere: PrayerAtmosphere = PrayerAtmosphere.DHUHR
) {
    val isVfxActive: Boolean
        get() = isLifecycleResumed && settings.level != RoyalVfxLevel.OFF

    val enableParticles: Boolean
        get() = isVfxActive && settings.decorativeAnimationsEnabled

    val enableLightRays: Boolean
        get() = isVfxActive && settings.decorativeAnimationsEnabled

    val enableMovingPattern: Boolean
        get() = isVfxActive &&
            settings.decorativeAnimationsEnabled &&
            settings.level == RoyalVfxLevel.FULL

    val enableSweep: Boolean
        get() = isVfxActive && settings.decorativeAnimationsEnabled

    val enableTransitions: Boolean
        get() = settings.level != RoyalVfxLevel.OFF

    val enablePressEffects: Boolean
        get() = settings.level != RoyalVfxLevel.OFF

    val enableAtmosphere: Boolean
        get() = settings.prayerAtmosphereEnabled && settings.level != RoyalVfxLevel.OFF

    val enableAmbientStars: Boolean
        get() = enableAtmosphere &&
            settings.decorativeAnimationsEnabled &&
            atmosphere.hasStarfield

    val particleCount: Int
        get() = when {
            !enableParticles -> 0
            settings.level == RoyalVfxLevel.FULL -> 20
            settings.level == RoyalVfxLevel.REDUCED -> 8
            else -> 0
        }

    val rayAlphaScale: Float
        get() = when {
            !enableLightRays -> 0f
            settings.level == RoyalVfxLevel.FULL -> 1f
            settings.level == RoyalVfxLevel.REDUCED -> 0.55f
            else -> 0f
        }
}

val LocalRoyalVfxState = compositionLocalOf { RoyalVfxRuntimeState() }

object RoyalVfxStore {
    private const val PREFS_NAME = "darb_royal_vfx_prefs"
    private const val KEY_LEVEL = "vfx_level"
    private const val KEY_DECORATIVE = "vfx_decorative_enabled"
    private const val KEY_PRAYER_ATMOSPHERE = "vfx_prayer_atmosphere_enabled"

    private val _settings = MutableStateFlow(RoyalVfxSettings())
    val settingsFlow: StateFlow<RoyalVfxSettings> = _settings.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): RoyalVfxSettings {
        val prefs = SafePrefs.getSharedPreferences(context.applicationContext, PREFS_NAME)
        val rawLevel = prefs.getString(KEY_LEVEL, RoyalVfxLevel.FULL.name)
        val level = RoyalVfxLevel.entries.firstOrNull { it.name == rawLevel } ?: RoyalVfxLevel.FULL
        val decorative = prefs.getBoolean(KEY_DECORATIVE, true)
        val atmosphere = prefs.getBoolean(KEY_PRAYER_ATMOSPHERE, true)
        val result = RoyalVfxSettings(
            level = level,
            decorativeAnimationsEnabled = decorative,
            prayerAtmosphereEnabled = atmosphere
        )
        _settings.value = result
        loaded = true
        return result
    }

    fun ensureLoaded(context: Context): RoyalVfxSettings {
        return if (loaded) _settings.value else load(context)
    }

    fun save(context: Context, settings: RoyalVfxSettings) {
        val prefs = SafePrefs.getSharedPreferences(context.applicationContext, PREFS_NAME)
        prefs.edit()
            .putString(KEY_LEVEL, settings.level.name)
            .putBoolean(KEY_DECORATIVE, settings.decorativeAnimationsEnabled)
            .putBoolean(KEY_PRAYER_ATMOSPHERE, settings.prayerAtmosphereEnabled)
            .apply()
        _settings.value = settings
        loaded = true
    }

    fun setLevel(context: Context, level: RoyalVfxLevel) {
        val current = ensureLoaded(context)
        save(context, current.copy(level = level))
    }

    fun setDecorativeAnimationsEnabled(context: Context, enabled: Boolean) {
        val current = ensureLoaded(context)
        save(context, current.copy(decorativeAnimationsEnabled = enabled))
    }

    fun setPrayerAtmosphereEnabled(context: Context, enabled: Boolean) {
        val current = ensureLoaded(context)
        save(context, current.copy(prayerAtmosphereEnabled = enabled))
    }

    internal fun resetForTest() {
        loaded = false
        _settings.value = RoyalVfxSettings()
    }
}

@Composable
fun rememberRoyalVfxRuntimeState(
    atmosphere: PrayerAtmosphere
): RoyalVfxRuntimeState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember(context) { RoyalVfxStore.ensureLoaded(context) }
    val settings by RoyalVfxStore.settingsFlow.collectAsState()

    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> false
                else -> isResumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return remember(settings, isResumed, atmosphere) {
        RoyalVfxRuntimeState(
            settings = settings,
            isLifecycleResumed = isResumed,
            atmosphere = atmosphere
        )
    }
}
