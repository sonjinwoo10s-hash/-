package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.SystemClock
import com.example.data.local.LocalSurahAudioCheck
import com.example.data.local.OfflineIslamicData
import com.example.data.local.PersistentOfflineStorage
import com.example.data.model.AyahRepeatMode
import com.example.data.model.ReciterOption
import com.example.data.repository.MushafPageAyah
import com.example.data.repository.QuranTimingRepository
import com.example.data.repository.SurahTimingMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

enum class QuranRepeatMode(val arabicLabel: String) {
    OFF("إيقاف التكرار"),
    ONE("تكرار السورة"),
    ALL("تكرار المصحف");

    fun next(): QuranRepeatMode = when (this) {
        OFF -> ONE
        ONE -> ALL
        ALL -> OFF
    }
}

data class AudioPlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: QuranRepeatMode = QuranRepeatMode.OFF,
    val sleepTimerMinutes: Int? = null,
    val sleepTimerRemainingSeconds: Int = 0,
    val selectedReciter: ReciterOption = OfflineIslamicData.reciters.first(),
    val loadedSurahNumber: Int? = null,
    val loadedSurahName: String = "",
    val activeStreamUrl: String? = null,
    val isPlayingOffline: Boolean = false,
    val usedFallbackStream: Boolean = false,
    val errorMessage: String? = null,
    val activeSurahNumber: Int? = null,
    val activeAyahNumber: Int? = null,
    val activeMushafPage: Int? = null,
    val activeVerseKey: String? = null,
    val syncedAyahNumber: Int? = null,
    val syncedWordIndex: Int? = null,
    val isSingleAyahMode: Boolean = false,
    val hasOfficialTimings: Boolean = false,
    val hasAyahTimings: Boolean = false,
    val hasWordTimings: Boolean = false,
    val wordByWordEnabled: Boolean = true,
    val audioOutputRoute: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val bluetoothOffsetMs: Int = AudioOutputRoute.BLUETOOTH.defaultLatencyMs,
    val speakerOffsetMs: Int = AudioOutputRoute.SPEAKER.defaultLatencyMs
) {
    val activeLatencyOffsetMs: Int
        get() = if (audioOutputRoute.isBluetooth) bluetoothOffsetMs else speakerOffsetMs
}

object QuranPlaybackSpeeds {
    val options: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    fun formatLabel(speed: Float): String {
        return when (speed) {
            0.5f -> "0.5x"
            0.75f -> "0.75x"
            1.0f -> "1.0x"
            1.25f -> "1.25x"
            1.5f -> "1.5x"
            2.0f -> "2.0x"
            else -> "${speed}x"
        }
    }
}

/**
 * Seamless single-MP3 Surah audio player powered by official Quran.com v4 millisecond
 * timestamps & word-level segments, with automatic Bluetooth/Speaker latency compensation,
 * 50ms lightweight highlight sync loop (running ONLY while playing), instant tap-to-seek,
 * and strict smart fallback (disabling highlighting for mp3quran.net reciters without timestamps).
 */
class QuranAudioPlayer(private val scope: CoroutineScope) {

    companion object {
        private const val TAP_DEBOUNCE_MS = 400L
        const val CORRUPTED_FILE_MESSAGE_AR = "ملف السورة تالف، يرجى إعادة التحميل"
    }

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var surahAyahsProvider: ((Int) -> List<MushafPageAyah>)? = null

    private val playerLock = Any()
    private val transportMutex = Mutex()

    @Volatile
    private var lastTransportTapElapsedMs: Long = 0L

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var timeoutJob: Job? = null
    private var prepareFlowJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var activeTimingMap: SurahTimingMap? = null
    private var preparedSurahKey: String? = null
    private var sessionToken: Long = 0L

    // Single-Ayah bounded playback state (for "استماع لهذه الآية فقط" using seamless Surah timestamps)
    private var playSingleAyahOnly: Boolean = false
    private var stopAtMs: Int? = null
    private var singleAyahStartMs: Int? = null
    private var singleAyahRepeatMode: AyahRepeatMode = AyahRepeatMode.ONCE
    private var singleAyahRemainingRepeats: Int = 0
    private var singleAyahSeekGraceUntilMs: Long = 0L
    private var singleAyahFallbackCallback: (() -> Unit)? = null
    private var onSurahCompleteCallback: ((Int) -> Unit)? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private val _activeSurahNumber = MutableStateFlow<Int?>(null)
    val activeSurahNumber: StateFlow<Int?> = _activeSurahNumber.asStateFlow()

    private val _activeAyahNumber = MutableStateFlow<Int?>(null)
    val activeAyahNumber: StateFlow<Int?> = _activeAyahNumber.asStateFlow()

    private val _activeMushafPage = MutableStateFlow<Int?>(null)
    val activeMushafPage: StateFlow<Int?> = _activeMushafPage.asStateFlow()

    private val _activeVerseKey = MutableStateFlow<String?>(null)
    val activeVerseKey: StateFlow<String?> = _activeVerseKey.asStateFlow()

    private val _activeWordIndex = MutableStateFlow<Int?>(null)
    val activeWordIndex: StateFlow<Int?> = _activeWordIndex.asStateFlow()

    private val _userNotices = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val userNotices: SharedFlow<String> = _userNotices.asSharedFlow()

    private val _corruptedFileEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val corruptedFileEvents: SharedFlow<String> = _corruptedFileEvents.asSharedFlow()

    private fun shouldIgnoreRapidTap(): Boolean {
        val now = SystemClock.elapsedRealtime()
        val delta = now - lastTransportTapElapsedMs
        if (delta in 0 until TAP_DEBOUNCE_MS) {
            return true
        }
        lastTransportTapElapsedMs = now
        return false
    }

    fun attachSurahAyahsProvider(provider: (Int) -> List<MushafPageAyah>) {
        surahAyahsProvider = provider
    }

    /**
     * Called once the offline 604-page Mushaf finishes loading so any already-playing Surah
     * immediately receives page numbers and/or proportional Ayah timings.
     */
    fun refreshTimingMapIfPlaying() {
        val cur = _state.value
        val sNum = cur.loadedSurahNumber ?: return
        if (!cur.isPlaying && !cur.isBuffering) return
        val existing = activeTimingMap
        if (existing != null && existing.surahNumber == sNum) {
            activeTimingMap = enrichTimingMapWithPages(existing)
        } else if (cur.durationMs > 0) {
            ensureProportionalTimingMap(sNum, cur.durationMs)
        }
        val mp = synchronized(playerLock) { mediaPlayer }
        if (mp != null && runCatching { mp.isPlaying }.getOrDefault(false)) {
            val posMs = runCatching { mp.currentPosition }.getOrDefault(cur.currentPositionMs)
            applyResolvedHighlightForPosition(posMs)
        }
    }

    private fun resolvePageForAyah(surahNumber: Int?, ayahNumber: Int?): Int? {
        if (surahNumber == null || ayahNumber == null) return null
        val fromTiming = activeTimingMap
            ?.takeIf { it.surahNumber == surahNumber }
            ?.findAyahEntry(ayahNumber)
            ?.pageNumber
        if (fromTiming != null) return fromTiming
        return surahAyahsProvider
            ?.invoke(surahNumber)
            ?.firstOrNull { it.numberInSurah == ayahNumber }
            ?.page
            ?.coerceIn(1, 604)
    }

    private fun enrichTimingMapWithPages(timing: SurahTimingMap): SurahTimingMap {
        val ayahs = surahAyahsProvider?.invoke(timing.surahNumber).orEmpty()
        if (ayahs.isEmpty()) return timing
        val pageByAyah = HashMap<Int, Int>(ayahs.size)
        for (a in ayahs) {
            pageByAyah[a.numberInSurah] = a.page.coerceIn(1, 604)
        }
        return timing.withPageNumbers { _, ayahNum -> pageByAyah[ayahNum] }
    }

    private fun ensureProportionalTimingMap(surahNumber: Int, durationMs: Int): SurahTimingMap? {
        if (durationMs <= 0) return null
        val existing = activeTimingMap
        if (existing != null && existing.surahNumber == surahNumber) {
            return existing
        }
        val ayahs = surahAyahsProvider?.invoke(surahNumber).orEmpty()
        if (ayahs.isEmpty()) return null
        val proportional = QuranTimingRepository.buildProportionalTimings(
            surahNumber = surahNumber,
            durationMs = durationMs,
            ayahs = ayahs
        ) ?: return null
        activeTimingMap = proportional
        return proportional
    }

    private fun updateHighlightFlows(
        surahNumber: Int?,
        ayahNumber: Int?,
        wordIndex: Int?,
        pageNumber: Int? = null
    ) {
        val hasVerse = surahNumber != null && ayahNumber != null
        val nextSurah = if (hasVerse) surahNumber else null
        val nextAyah = if (hasVerse) ayahNumber else null
        val nextPage = if (hasVerse) (pageNumber ?: resolvePageForAyah(surahNumber, ayahNumber)) else null
        val nextKey = if (hasVerse) "$surahNumber:$ayahNumber" else null
        val nextWord = if (hasVerse) wordIndex else null

        if (_activeSurahNumber.value != nextSurah) {
            _activeSurahNumber.value = nextSurah
        }
        if (_activeAyahNumber.value != nextAyah) {
            _activeAyahNumber.value = nextAyah
        }
        if (_activeMushafPage.value != nextPage) {
            _activeMushafPage.value = nextPage
        }
        if (_activeVerseKey.value != nextKey) {
            _activeVerseKey.value = nextKey
        }
        if (_activeWordIndex.value != nextWord) {
            _activeWordIndex.value = nextWord
        }
    }

    private fun seekPrecise(mp: MediaPlayer, targetMs: Int) {
        val safeTarget = targetMs.coerceAtLeast(0)
        if (playSingleAyahOnly) {
            // Brief settle window so stale pre-seek currentPosition never triggers early pause
            singleAyahSeekGraceUntilMs = SystemClock.elapsedRealtime() + 260L
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                mp.seekTo(safeTarget.toLong(), MediaPlayer.SEEK_CLOSEST)
            } else {
                mp.seekTo(safeTarget)
            }
        }
    }

    fun attachContext(context: Context) {
        appContext = context.applicationContext
    }

    fun updateAudioOutputRoute(route: AudioOutputRoute) {
        val current = _state.value
        if (current.audioOutputRoute == route) return
        _state.update { it.copy(audioOutputRoute = route) }
        // Immediately re-evaluate active highlight with the new route's latency offset
        val timing = activeTimingMap
        val mp = mediaPlayer
        if (timing != null && mp != null && current.isPlaying) {
            val posMs = runCatching { mp.currentPosition }.getOrDefault(current.currentPositionMs)
            applyResolvedHighlightForPosition(posMs)
        }
    }

    fun syncLatencyPreferences(
        wordByWordEnabled: Boolean,
        bluetoothOffsetMs: Int,
        speakerOffsetMs: Int
    ) {
        if (!wordByWordEnabled) {
            _activeWordIndex.value = null
        }
        _state.update {
            it.copy(
                wordByWordEnabled = wordByWordEnabled,
                bluetoothOffsetMs = bluetoothOffsetMs.coerceIn(-300, 300),
                speakerOffsetMs = speakerOffsetMs.coerceIn(-300, 300),
                syncedWordIndex = if (wordByWordEnabled) it.syncedWordIndex else null
            )
        }
    }

    fun setWordByWordEnabled(enabled: Boolean) {
        if (!enabled) {
            _activeWordIndex.value = null
        }
        _state.update {
            it.copy(
                wordByWordEnabled = enabled,
                syncedWordIndex = if (enabled) it.syncedWordIndex else null
            )
        }
    }

    fun setLatencyOffsetForActiveRoute(offsetMs: Int): Pair<Boolean, Int> {
        val clamped = offsetMs.coerceIn(-300, 300)
        val isBt = _state.value.audioOutputRoute.isBluetooth
        _state.update {
            if (isBt) it.copy(bluetoothOffsetMs = clamped)
            else it.copy(speakerOffsetMs = clamped)
        }
        val mp = mediaPlayer
        if (activeTimingMap != null && mp != null && _state.value.isPlaying) {
            val posMs = runCatching { mp.currentPosition }.getOrDefault(_state.value.currentPositionMs)
            applyResolvedHighlightForPosition(posMs)
        }
        return isBt to clamped
    }

    fun syncPersistedReciter(reciter: ReciterOption) {
        if (_state.value.selectedReciter.id == reciter.id &&
            _state.value.selectedReciter.serverUrl == reciter.serverUrl
        ) return
        _state.update { it.copy(selectedReciter = reciter) }
    }

    fun syncPersistedSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(playbackSpeed = safeSpeed) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(playbackSpeed = safeSpeed) }
        val mp = mediaPlayer ?: return
        if (runCatching { mp.isPlaying }.getOrDefault(false)) {
            applySpeedToPlayer(mp, safeSpeed)
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        runCatching { mediaPlayer?.setVolume(clamped, clamped) }
    }

    fun cycleRepeatMode() {
        _state.update { it.copy(repeatMode = it.repeatMode.next()) }
    }

    fun setRepeatMode(mode: QuranRepeatMode) {
        _state.update { it.copy(repeatMode = mode) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes == null || minutes <= 0) {
            _state.update { it.copy(sleepTimerMinutes = null, sleepTimerRemainingSeconds = 0) }
            return
        }
        val totalSeconds = minutes * 60
        _state.update { it.copy(sleepTimerMinutes = minutes, sleepTimerRemainingSeconds = totalSeconds) }
        sleepTimerJob = scope.launch(Dispatchers.Main) {
            var remaining = totalSeconds
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSeconds = remaining) }
            }
            if (isActive && remaining <= 0) {
                pauseIfPlaying()
                _state.update { it.copy(sleepTimerMinutes = null, sleepTimerRemainingSeconds = 0) }
                _userNotices.tryEmit("تم إيقاف التلاوة مؤقتاً بعد انتهاء مؤقت النوم")
            }
        }
    }

    fun seekByMs(deltaMs: Int) {
        val duration = _state.value.durationMs
        if (duration <= 0) return
        val currentMs = _state.value.currentPositionMs
        val targetMs = (currentMs + deltaMs).coerceIn(0, duration)
        seekToFraction((targetMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f))
    }

    private fun applySpeedToPlayer(player: MediaPlayer, speed: Float) {
        runCatching {
            val params = player.playbackParams
            params.speed = speed.coerceIn(0.5f, 2.0f)
            params.pitch = 1.0f
            player.playbackParams = params
        }
    }

    fun setReciter(reciter: ReciterOption) {
        val current = _state.value
        val wasActive = current.isPlaying || current.isBuffering
        val surahNum = current.loadedSurahNumber
        val surahName = current.loadedSurahName
        val resumeAyah = current.syncedAyahNumber
        prepareFlowJob?.cancel()
        releasePlayerOnly()
        preparedSurahKey = null
        activeTimingMap = null
        clearSingleAyahBounds()
        updateHighlightFlows(null, null, null)

        _state.update {
            it.copy(
                selectedReciter = reciter,
                isPlaying = false,
                isBuffering = false,
                currentPositionMs = 0,
                durationMs = 0,
                activeStreamUrl = surahNum?.let { n -> reciter.buildPrimaryAudioUrl(n) },
                usedFallbackStream = false,
                errorMessage = null,
                activeVerseKey = null,
                syncedAyahNumber = null,
                syncedWordIndex = null,
                isSingleAyahMode = false,
                hasOfficialTimings = false,
                hasWordTimings = false
            )
        }

        if (wasActive && surahNum != null) {
            if (resumeAyah != null && QuranTimingRepository.resolveQuranComReciterId(reciter) != null) {
                playSurahFromAyah(surahNum, surahName, resumeAyah)
            } else {
                playSurah(surahNum, surahName, forceRestart = true)
            }
        }
    }

    fun prepareSurahMetadata(surahNumber: Int, surahName: String) {
        val current = _state.value
        if (current.loadedSurahNumber == surahNumber) {
            if (current.loadedSurahName.isBlank() && surahName.isNotBlank()) {
                _state.update { it.copy(loadedSurahName = surahName) }
            }
            return
        }
        if (!current.isPlaying && !current.isBuffering) {
            updateHighlightFlows(null, null, null)
            _state.update {
                it.copy(
                    loadedSurahNumber = surahNumber,
                    loadedSurahName = surahName,
                    currentPositionMs = 0,
                    durationMs = 0,
                    activeStreamUrl = it.selectedReciter.buildPrimaryAudioUrl(surahNumber),
                    errorMessage = null,
                    activeVerseKey = null,
                    syncedAyahNumber = null,
                    syncedWordIndex = null,
                    isSingleAyahMode = false,
                    hasOfficialTimings = false,
                    hasWordTimings = false
                )
            }
        }
    }

    fun togglePlayPause(surahNumber: Int, surahName: String, bypassDebounce: Boolean = false) {
        if (!bypassDebounce && shouldIgnoreRapidTap()) return

        val current = _state.value
        val targetKey = "${current.selectedReciter.id}|${current.selectedReciter.serverUrl}|$surahNumber"

        // Ignore redundant taps while the exact same Surah is still preparing
        if (current.isBuffering && current.loadedSurahNumber == surahNumber && preparedSurahKey != targetKey) {
            return
        }

        val mp = synchronized(playerLock) { mediaPlayer }
        if (mp != null && preparedSurahKey == targetKey && !current.isBuffering) {
            try {
                val currentlyPlaying = try {
                    mp.isPlaying
                } catch (_: Exception) {
                    false
                }
                if (currentlyPlaying) {
                    try {
                        mp.pause()
                    } catch (_: Exception) {
                        releasePlayerOnly()
                        preparedSurahKey = null
                    }
                    stopProgressTicker()
                    _state.update { it.copy(isPlaying = false) }
                } else {
                    // Explicitly switch to continuous full-Surah playback when tapping Surah Play
                    clearSingleAyahBounds()
                    mp.start()
                    applySpeedToPlayer(mp, _state.value.playbackSpeed)
                    startProgressTicker()
                    _state.update {
                        it.copy(
                            isPlaying = true,
                            isSingleAyahMode = false,
                            errorMessage = null
                        )
                    }
                }
                return
            } catch (_: Exception) {
                // Player entered invalid state (e.g. after audio focus loss/error) -> cleanly re-prepare below
                releasePlayerOnly()
                preparedSurahKey = null
            }
        }

        playSurah(surahNumber, surahName, forceRestart = true, bypassDebounce = true)
    }

    fun playSurah(
        surahNumber: Int,
        surahName: String,
        forceRestart: Boolean = false,
        onSurahCompleted: ((Int) -> Unit)? = null,
        bypassDebounce: Boolean = false
    ) {
        if (!bypassDebounce && shouldIgnoreRapidTap()) return
        clearSingleAyahBounds()
        onSurahCompleteCallback = onSurahCompleted
        val reciter = _state.value.selectedReciter
        val targetKey = "${reciter.id}|${reciter.serverUrl}|$surahNumber"
        if (!forceRestart && preparedSurahKey == targetKey && _state.value.isPlaying) return
        if (!forceRestart && _state.value.isBuffering && _state.value.loadedSurahNumber == surahNumber) return

        launchSurahPlayback(
            surahNumber = surahNumber,
            surahName = surahName,
            startAyahNumber = null,
            startWordIndex = null,
            singleAyahOnly = false,
            repeatMode = AyahRepeatMode.ONCE,
            onSingleAyahFallbackRequired = null
        )
    }

    /**
     * Plays a Surah starting cleanly at the exact millisecond timestamp (`timestamp_from`) of
     * [startAyahNumber] (or [startWordIndex] within that Ayah when provided).
     *
     * Returns `true` if the current reciter supports official Quran.com v4 timestamps and
     * playback/seek was handled directly by this seamless player; returns `false` if the reciter
     * has no official timestamps (caller can decide whether to play full Surah with highlighting off).
     */
    fun hasOfficialTimestampsSupportForCurrentReciter(): Boolean {
        return QuranTimingRepository.resolveQuranComReciterId(_state.value.selectedReciter) != null
    }

    fun playSurahFromAyah(
        surahNumber: Int,
        surahName: String,
        startAyahNumber: Int,
        startWordIndex: Int? = null,
        singleAyahOnly: Boolean = false,
        repeatMode: AyahRepeatMode = AyahRepeatMode.ONCE,
        onSurahCompleted: ((Int) -> Unit)? = null,
        onSingleAyahFallbackRequired: (() -> Unit)? = null
    ) {
        if (shouldIgnoreRapidTap()) return
        onSurahCompleteCallback = if (singleAyahOnly) null else onSurahCompleted

        val current = _state.value
        val reciter = current.selectedReciter
        val targetKey = "${reciter.id}|${reciter.serverUrl}|$surahNumber"
        val mp = synchronized(playerLock) { mediaPlayer }
        val timing = activeTimingMap

        // Fast path: Surah is already prepared with official timestamps -> instant zero-gap seek!
        if (mp != null &&
            preparedSurahKey == targetKey &&
            timing != null &&
            timing.surahNumber == surahNumber &&
            !current.isBuffering
        ) {
            val ayahEntry = timing.findAyahEntry(startAyahNumber)
            if (ayahEntry != null) {
                val targetMs = if (startWordIndex != null) {
                    ayahEntry.findWordStartMs(startWordIndex) ?: ayahEntry.startMs
                } else {
                    ayahEntry.startMs
                }
                configureSingleAyahBounds(
                    singleAyahOnly = singleAyahOnly,
                    startMs = ayahEntry.startMs,
                    endMs = ayahEntry.endMs,
                    repeatMode = repeatMode,
                    fallbackCallback = onSingleAyahFallbackRequired
                )
                try {
                    seekPrecise(mp, targetMs)
                    if (!mp.isPlaying) {
                        mp.start()
                        applySpeedToPlayer(mp, _state.value.playbackSpeed)
                    }
                    val resolvedWord = if (current.wordByWordEnabled && timing.hasWordSegments) {
                        startWordIndex ?: ayahEntry.resolveWordAt(targetMs)
                    } else null
                    val resolvedPage = ayahEntry.pageNumber ?: resolvePageForAyah(surahNumber, ayahEntry.ayahNumber)
                    updateHighlightFlows(surahNumber, ayahEntry.ayahNumber, resolvedWord, resolvedPage)
                    _state.update {
                        it.copy(
                            isPlaying = true,
                            isSingleAyahMode = singleAyahOnly,
                            currentPositionMs = targetMs,
                            activeSurahNumber = surahNumber,
                            activeAyahNumber = ayahEntry.ayahNumber,
                            activeMushafPage = resolvedPage,
                            activeVerseKey = "$surahNumber:${ayahEntry.ayahNumber}",
                            syncedAyahNumber = ayahEntry.ayahNumber,
                            syncedWordIndex = resolvedWord,
                            errorMessage = null
                        )
                    }
                    startProgressTicker()
                    return
                } catch (_: Exception) {
                    releasePlayerOnly()
                    preparedSurahKey = null
                }
            } else if (singleAyahOnly) {
                // Never play full Surah when single-Ayah timing entry is missing
                onSingleAyahFallbackRequired?.invoke()
                return
            }
        }

        launchSurahPlayback(
            surahNumber = surahNumber,
            surahName = surahName,
            startAyahNumber = startAyahNumber,
            startWordIndex = startWordIndex,
            singleAyahOnly = singleAyahOnly,
            repeatMode = repeatMode,
            onSingleAyahFallbackRequired = onSingleAyahFallbackRequired
        )
    }

    /**
     * Instant tap-to-seek to an exact word or Ayah while the same Surah is actively loaded
     * (works with both official Quran.com timestamps and offline proportional timings).
     */
    fun seekToAyahOrWordIfLoaded(
        surahNumber: Int,
        ayahNumber: Int,
        wordIndexZeroBased: Int? = null
    ): Boolean {
        val current = _state.value
        val timing = activeTimingMap ?: return false
        val mp = synchronized(playerLock) { mediaPlayer } ?: return false
        if (current.loadedSurahNumber != surahNumber || timing.surahNumber != surahNumber || current.isBuffering) {
            return false
        }
        val entry = timing.findAyahEntry(ayahNumber) ?: return false
        val targetMs = if (wordIndexZeroBased != null && timing.hasWordSegments) {
            entry.findWordStartMs(wordIndexZeroBased) ?: entry.startMs
        } else {
            entry.startMs
        }
        clearSingleAyahBounds()
        seekPrecise(mp, targetMs)
        runCatching {
            if (!mp.isPlaying) {
                mp.start()
                applySpeedToPlayer(mp, current.playbackSpeed)
            }
        }
        val resolvedWord = if (current.wordByWordEnabled && timing.hasWordSegments) {
            wordIndexZeroBased ?: entry.resolveWordAt(targetMs)
        } else null
        val resolvedPage = entry.pageNumber ?: resolvePageForAyah(surahNumber, entry.ayahNumber)
        updateHighlightFlows(surahNumber, entry.ayahNumber, resolvedWord, resolvedPage)
        _state.update {
            it.copy(
                isPlaying = true,
                isSingleAyahMode = false,
                currentPositionMs = targetMs,
                activeSurahNumber = surahNumber,
                activeAyahNumber = entry.ayahNumber,
                activeMushafPage = resolvedPage,
                activeVerseKey = "$surahNumber:${entry.ayahNumber}",
                syncedAyahNumber = entry.ayahNumber,
                syncedWordIndex = resolvedWord
            )
        }
        startProgressTicker()
        return true
    }

    private fun launchSurahPlayback(
        surahNumber: Int,
        surahName: String,
        startAyahNumber: Int?,
        startWordIndex: Int?,
        singleAyahOnly: Boolean,
        repeatMode: AyahRepeatMode,
        onSingleAyahFallbackRequired: (() -> Unit)?
    ) {
        val reciter = _state.value.selectedReciter
        val targetKey = "${reciter.id}|${reciter.serverUrl}|$surahNumber"
        val token = ++sessionToken
        prepareFlowJob?.cancel()
        releasePlayerOnly()
        preparedSurahKey = null
        activeTimingMap = null
        clearSingleAyahBounds()
        updateHighlightFlows(null, null, null)

        _state.update {
            it.copy(
                loadedSurahNumber = surahNumber,
                loadedSurahName = surahName,
                isBuffering = true,
                isPlaying = false,
                isSingleAyahMode = singleAyahOnly,
                currentPositionMs = 0,
                durationMs = 0,
                activeStreamUrl = null,
                usedFallbackStream = false,
                errorMessage = null,
                activeSurahNumber = null,
                activeAyahNumber = null,
                activeMushafPage = null,
                activeVerseKey = null,
                syncedAyahNumber = null,
                syncedWordIndex = null,
                hasOfficialTimings = false,
                hasAyahTimings = false,
                hasWordTimings = false
            )
        }

        prepareFlowJob = scope.launch {
            transportMutex.withLock {
                if (token != sessionToken) return@withLock

                // 0. STRICT OFFLINE-FIRST PRIORITY with >10KB & integrity check before any network call
                var corruptedLocalDetected = false
                val localOfflineAudio: String? = appContext?.let { ctx ->
                    when (val check = withContext(Dispatchers.IO) {
                        PersistentOfflineStorage.validateOrDeleteCorruptedSurahAudio(ctx, reciter.id, surahNumber)
                    }) {
                        is LocalSurahAudioCheck.Valid -> check.file.absolutePath
                        LocalSurahAudioCheck.CorruptedDeleted -> {
                            corruptedLocalDetected = true
                            _corruptedFileEvents.tryEmit(PersistentOfflineStorage.surahAudioKey(reciter.id, surahNumber))
                            _userNotices.tryEmit(CORRUPTED_FILE_MESSAGE_AR)
                            null
                        }
                        LocalSurahAudioCheck.Missing -> null
                    }
                }
                if (token != sessionToken) return@withLock

                // If local MP3 exists for full-Surah playback, NEVER block on network timings:
                // read ONLY local disk cached timings (zero latency) and play local file immediately!
                val officialTimings = if (localOfflineAudio != null && !singleAyahOnly && startAyahNumber == null) {
                    QuranTimingRepository.getCachedSurahTimingsLocalOnly(appContext, reciter, surahNumber)
                } else {
                    QuranTimingRepository.getCachedSurahTimingsLocalOnly(appContext, reciter, surahNumber)
                        ?: QuranTimingRepository.fetchSurahTimings(appContext, reciter, surahNumber)
                }
                if (token != sessionToken) return@withLock

                if (officialTimings != null) {
                    val startEntry = startAyahNumber?.let { officialTimings.findAyahEntry(it) }
                    if (singleAyahOnly && startEntry == null) {
                        abortSingleAyahToPerVerseFallback(onSingleAyahFallbackRequired)
                        return@withLock
                    }

                    activeTimingMap = enrichTimingMapWithPages(officialTimings)
                    val initialSeekMs = if (startEntry != null) {
                        if (startWordIndex != null) {
                            startEntry.findWordStartMs(startWordIndex) ?: startEntry.startMs
                        } else {
                            startEntry.startMs
                        }
                    } else 0

                    if (startEntry != null) {
                        configureSingleAyahBounds(
                            singleAyahOnly = singleAyahOnly,
                            startMs = startEntry.startMs,
                            endMs = startEntry.endMs,
                            repeatMode = repeatMode,
                            fallbackCallback = onSingleAyahFallbackRequired
                        )
                    }

                    val initialAyah = startEntry?.ayahNumber
                    val initialPage = resolvePageForAyah(surahNumber, initialAyah)
                    val initialWord = if (_state.value.wordByWordEnabled && officialTimings.hasWordSegments && startEntry != null) {
                        startWordIndex ?: startEntry.resolveWordAt(initialSeekMs)
                    } else null
                    updateHighlightFlows(surahNumber, initialAyah, initialWord, initialPage)

                    _state.update {
                        it.copy(
                            hasOfficialTimings = true,
                            hasAyahTimings = true,
                            hasWordTimings = officialTimings.hasWordSegments,
                            isSingleAyahMode = singleAyahOnly,
                            activeSurahNumber = if (initialAyah != null) surahNumber else null,
                            activeAyahNumber = initialAyah,
                            activeMushafPage = initialPage,
                            activeVerseKey = initialAyah?.let { a -> "$surahNumber:$a" },
                            syncedAyahNumber = initialAyah,
                            syncedWordIndex = initialWord
                        )
                    }

                    // Strict offline-first: local file is ALWAYS index 0 when present!
                    val fallbackUrls = if (singleAyahOnly) emptyList() else reciter.buildCandidateAudioUrls(surahNumber)
                    val allUrls = buildList {
                        if (localOfflineAudio != null) add(localOfflineAudio)
                        add(officialTimings.quranComAudioUrl)
                        fallbackUrls.forEach { if (it != officialTimings.quranComAudioUrl) add(it) }
                    }
                    tryStreamIndex(
                        surahNumber = surahNumber,
                        surahName = surahName,
                        reciterId = reciter.id,
                        targetKey = targetKey,
                        urls = allUrls,
                        index = 0,
                        token = token,
                        isOfficialFirstUrl = true,
                        initialSeekMs = initialSeekMs,
                        startAyahNumber = startAyahNumber,
                        hadCorruptedLocalFile = corruptedLocalDetected
                    )
                } else {
                    if (singleAyahOnly) {
                        abortSingleAyahToPerVerseFallback(onSingleAyahFallbackRequired)
                        return@withLock
                    }

                    // Play local offline MP3 FIRST with zero internet requirement; only fall back to streaming if not downloaded
                    activeTimingMap = null
                    updateHighlightFlows(null, null, null)
                    val urls = buildList {
                        if (localOfflineAudio != null) add(localOfflineAudio)
                        addAll(reciter.buildCandidateAudioUrls(surahNumber))
                    }
                    tryStreamIndex(
                        surahNumber = surahNumber,
                        surahName = surahName,
                        reciterId = reciter.id,
                        targetKey = targetKey,
                        urls = urls,
                        index = 0,
                        token = token,
                        isOfficialFirstUrl = false,
                        initialSeekMs = 0,
                        startAyahNumber = startAyahNumber,
                        hadCorruptedLocalFile = corruptedLocalDetected
                    )
                }
            }
        }
    }

    private fun abortSingleAyahToPerVerseFallback(callback: (() -> Unit)?) {
        releasePlayerOnly()
        activeTimingMap = null
        preparedSurahKey = null
        clearSingleAyahBounds()
        updateHighlightFlows(null, null, null)
        _state.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                isSingleAyahMode = false,
                hasOfficialTimings = false,
                hasWordTimings = false,
                activeVerseKey = null,
                syncedAyahNumber = null,
                syncedWordIndex = null,
                errorMessage = null
            )
        }
        callback?.invoke()
    }

    private fun tryStreamIndex(
        surahNumber: Int,
        surahName: String,
        reciterId: String,
        targetKey: String,
        urls: List<String>,
        index: Int,
        token: Long,
        isOfficialFirstUrl: Boolean,
        initialSeekMs: Int,
        startAyahNumber: Int? = null,
        hadCorruptedLocalFile: Boolean = false
    ) {
        if (token != sessionToken) return
        if (index >= urls.size) {
            val fallbackCb = if (playSingleAyahOnly) singleAyahFallbackCallback else null
            if (fallbackCb != null) {
                abortSingleAyahToPerVerseFallback(fallbackCb)
                return
            }
            releasePlayerOnly()
            activeTimingMap = null
            preparedSurahKey = null
            clearSingleAyahBounds()
            updateHighlightFlows(null, null, null)
            val finalError = if (hadCorruptedLocalFile) {
                CORRUPTED_FILE_MESSAGE_AR
            } else {
                "تعذّر تشغيل التلاوة حالياً، تأكد من الاتصال بالإنترنت أو جرّب قارئاً آخر"
            }
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    isSingleAyahMode = false,
                    hasOfficialTimings = false,
                    hasAyahTimings = false,
                    hasWordTimings = false,
                    activeSurahNumber = null,
                    activeAyahNumber = null,
                    activeMushafPage = null,
                    activeVerseKey = null,
                    syncedAyahNumber = null,
                    syncedWordIndex = null,
                    errorMessage = finalError
                )
            }
            _userNotices.tryEmit(finalError)
            return
        }

        val url = urls[index]
        val isLocalFile = url.startsWith("/")
        val isFallback = index > 0 && !isLocalFile
        val usingOfficialAudio = isOfficialFirstUrl && (
            index == 0 || url == activeTimingMap?.quranComAudioUrl
        )

        // Pre-verify local file integrity immediately before opening FileInputStream
        var verifiedLocalFile: File? = null
        if (isLocalFile) {
            val candidateFile = File(url)
            if (PersistentOfflineStorage.isValidAudioFile(candidateFile)) {
                verifiedLocalFile = candidateFile
            } else {
                runCatching { candidateFile.delete() }
                _corruptedFileEvents.tryEmit(PersistentOfflineStorage.surahAudioKey(reciterId, surahNumber))
                _userNotices.tryEmit(CORRUPTED_FILE_MESSAGE_AR)
                tryStreamIndex(
                    surahNumber = surahNumber,
                    surahName = surahName,
                    reciterId = reciterId,
                    targetKey = targetKey,
                    urls = urls,
                    index = index + 1,
                    token = token,
                    isOfficialFirstUrl = isOfficialFirstUrl,
                    initialSeekMs = initialSeekMs,
                    startAyahNumber = startAyahNumber,
                    hadCorruptedLocalFile = true
                )
                return
            }
        }

        if (!usingOfficialAudio) {
            if (playSingleAyahOnly) {
                val cb = singleAyahFallbackCallback
                abortSingleAyahToPerVerseFallback(cb)
                return
            }
            // Clear mismatched official timings; proportional fallback timings will be built on prepare once duration > 0
            activeTimingMap = null
            clearSingleAyahBounds()
            updateHighlightFlows(null, null, null)
        }

        releasePlayerOnly()
        preparedSurahKey = null

        // Keep isBuffering = true while MediaPlayer is preparing (local OR remote) to prevent tap races
        _state.update {
            it.copy(
                isBuffering = true,
                isPlaying = false,
                activeStreamUrl = url,
                isPlayingOffline = isLocalFile,
                usedFallbackStream = isFallback,
                hasOfficialTimings = usingOfficialAudio && activeTimingMap != null && activeTimingMap?.isProportionalFallback == false,
                hasAyahTimings = activeTimingMap != null,
                hasWordTimings = usingOfficialAudio && (activeTimingMap?.hasWordSegments == true),
                activeSurahNumber = if (usingOfficialAudio) it.activeSurahNumber else null,
                activeAyahNumber = if (usingOfficialAudio) it.activeAyahNumber else null,
                activeMushafPage = if (usingOfficialAudio) it.activeMushafPage else null,
                activeVerseKey = if (usingOfficialAudio) it.activeVerseKey else null,
                syncedAyahNumber = if (usingOfficialAudio) it.syncedAyahNumber else null,
                syncedWordIndex = if (usingOfficialAudio) it.syncedWordIndex else null,
                errorMessage = null
            )
        }

        val prepareTimeoutMs = if (isLocalFile) 6_000L else 10_000L
        timeoutJob = scope.launch(Dispatchers.Main) {
            delay(prepareTimeoutMs)
            if (token == sessionToken && _state.value.isBuffering) {
                if (isLocalFile) {
                    runCatching { verifiedLocalFile?.delete() }
                    _corruptedFileEvents.tryEmit(PersistentOfflineStorage.surahAudioKey(reciterId, surahNumber))
                    _userNotices.tryEmit(CORRUPTED_FILE_MESSAGE_AR)
                }
                tryStreamIndex(
                    surahNumber = surahNumber,
                    surahName = surahName,
                    reciterId = reciterId,
                    targetKey = targetKey,
                    urls = urls,
                    index = index + 1,
                    token = token,
                    isOfficialFirstUrl = isOfficialFirstUrl,
                    initialSeekMs = initialSeekMs,
                    startAyahNumber = startAyahNumber,
                    hadCorruptedLocalFile = hadCorruptedLocalFile || isLocalFile
                )
            }
        }

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                if (verifiedLocalFile != null) {
                    val fileLen = verifiedLocalFile.length()
                    FileInputStream(verifiedLocalFile).use { fis ->
                        setDataSource(fis.fd, 0L, fileLen)
                    }
                } else {
                    setDataSource(url)
                }
                setOnPreparedListener { player ->
                    if (token != sessionToken) {
                        safeReleaseSinglePlayer(player)
                        return@setOnPreparedListener
                    }
                    timeoutJob?.cancel()
                    try {
                        preparedSurahKey = targetKey
                        val dur = try {
                            player.duration.coerceAtLeast(0)
                        } catch (_: Exception) {
                            0
                        }

                        // Ensure timing map exists:
                        // (a) Official timestamps enriched with Mushaf page numbers if active, OR
                        // (b) Guaranteed offline proportional timings weighted by Arabic character length once duration > 0.
                        val timing = if (usingOfficialAudio && activeTimingMap != null) {
                            enrichTimingMapWithPages(activeTimingMap!!).also { activeTimingMap = it }
                        } else if (dur > 0) {
                            ensureProportionalTimingMap(surahNumber, dur)
                        } else {
                            null
                        }

                        val isOfficialMap = timing != null && !timing.isProportionalFallback
                        val desiredSeekMs = when {
                            isOfficialMap && initialSeekMs > 0 -> initialSeekMs
                            timing != null && startAyahNumber != null -> timing.findAyahEntry(startAyahNumber)?.startMs ?: 0
                            else -> 0
                        }
                        val safeSeek = if (desiredSeekMs > 0 && (dur == 0 || desiredSeekMs < dur)) {
                            desiredSeekMs
                        } else 0
                        if (safeSeek > 0) {
                            seekPrecise(player, safeSeek)
                        }
                        player.start()
                        applySpeedToPlayer(player, _state.value.playbackSpeed)

                        val resolved = if (timing != null) {
                            val latency = if (isOfficialMap) _state.value.activeLatencyOffsetMs else 0
                            val eff = (safeSeek - latency).coerceAtLeast(0)
                            timing.resolveEntryAtPosition(eff)
                        } else null

                        val nextEntry = resolved?.first
                        val nextAyah = nextEntry?.ayahNumber
                            ?: if (isOfficialMap) _state.value.syncedAyahNumber else null
                        val nextPage = nextEntry?.pageNumber ?: resolvePageForAyah(surahNumber, nextAyah)
                        val nextWord = if (isOfficialMap && _state.value.wordByWordEnabled && timing?.hasWordSegments == true) {
                            resolved?.second ?: _state.value.syncedWordIndex
                        } else null
                        val nextSurah = if (nextAyah != null) surahNumber else null

                        updateHighlightFlows(nextSurah, nextAyah, nextWord, nextPage)

                        _state.update {
                            it.copy(
                                loadedSurahNumber = surahNumber,
                                loadedSurahName = surahName,
                                isBuffering = false,
                                isPlaying = true,
                                isPlayingOffline = isLocalFile,
                                isSingleAyahMode = playSingleAyahOnly,
                                durationMs = dur,
                                currentPositionMs = safeSeek,
                                activeStreamUrl = url,
                                usedFallbackStream = isFallback,
                                hasOfficialTimings = isOfficialMap,
                                hasAyahTimings = timing != null,
                                hasWordTimings = isOfficialMap && (timing?.hasWordSegments == true),
                                activeSurahNumber = nextSurah,
                                activeAyahNumber = nextAyah,
                                activeMushafPage = nextPage,
                                activeVerseKey = if (nextSurah != null && nextAyah != null) "$nextSurah:$nextAyah" else null,
                                syncedAyahNumber = nextAyah,
                                syncedWordIndex = nextWord,
                                errorMessage = null
                            )
                        }
                        startProgressTicker()
                    } catch (_: Exception) {
                        preparedSurahKey = null
                        if (isLocalFile) {
                            runCatching { verifiedLocalFile?.delete() }
                            _corruptedFileEvents.tryEmit(PersistentOfflineStorage.surahAudioKey(reciterId, surahNumber))
                            _userNotices.tryEmit(CORRUPTED_FILE_MESSAGE_AR)
                        }
                        tryStreamIndex(
                            surahNumber = surahNumber,
                            surahName = surahName,
                            reciterId = reciterId,
                            targetKey = targetKey,
                            urls = urls,
                            index = index + 1,
                            token = token,
                            isOfficialFirstUrl = isOfficialFirstUrl,
                            initialSeekMs = initialSeekMs,
                            startAyahNumber = startAyahNumber,
                            hadCorruptedLocalFile = hadCorruptedLocalFile || isLocalFile
                        )
                    }
                }
                setOnCompletionListener { player ->
                    if (token != sessionToken) return@setOnCompletionListener
                    stopProgressTicker()
                    try {
                        if (playSingleAyahOnly && stopAtMs != null && handleSingleAyahBoundaryReached(player)) {
                            return@setOnCompletionListener
                        }
                    } catch (_: Exception) {
                        // Fall through to clean completion reset
                    }
                    clearSingleAyahBounds()
                    val repeatMode = _state.value.repeatMode
                    if (repeatMode == QuranRepeatMode.ONE) {
                        seekPrecise(player, 0)
                        runCatching {
                            player.start()
                            applySpeedToPlayer(player, _state.value.playbackSpeed)
                        }
                        _state.update { it.copy(currentPositionMs = 0, isPlaying = true, isBuffering = false) }
                        startProgressTicker()
                        return@setOnCompletionListener
                    }
                    updateHighlightFlows(null, null, null)
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            isSingleAyahMode = false,
                            currentPositionMs = 0,
                            activeSurahNumber = null,
                            activeAyahNumber = null,
                            activeMushafPage = null,
                            activeVerseKey = null,
                            syncedAyahNumber = null,
                            syncedWordIndex = null
                        )
                    }
                    if (repeatMode == QuranRepeatMode.ALL) {
                        val nextSurah = if (surahNumber < 114) surahNumber + 1 else 1
                        val nextName = OfflineIslamicData.fallbackSurahs.find { it.number == nextSurah }?.name ?: "سورة رقم $nextSurah"
                        playSurah(nextSurah, nextName, forceRestart = true, bypassDebounce = true)
                    } else {
                        onSurahCompleteCallback?.invoke(surahNumber)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (token != sessionToken) return@setOnErrorListener true
                    timeoutJob?.cancel()
                    preparedSurahKey = null
                    if (isLocalFile) {
                        runCatching { verifiedLocalFile?.delete() }
                        _corruptedFileEvents.tryEmit(PersistentOfflineStorage.surahAudioKey(reciterId, surahNumber))
                        _userNotices.tryEmit(CORRUPTED_FILE_MESSAGE_AR)
                    }
                    tryStreamIndex(
                        surahNumber = surahNumber,
                        surahName = surahName,
                        reciterId = reciterId,
                        targetKey = targetKey,
                        urls = urls,
                        index = index + 1,
                        token = token,
                        isOfficialFirstUrl = isOfficialFirstUrl,
                        initialSeekMs = initialSeekMs,
                        startAyahNumber = startAyahNumber,
                        hadCorruptedLocalFile = hadCorruptedLocalFile || isLocalFile
                    )
                    true
                }
                prepareAsync()
            }
            synchronized(playerLock) {
                mediaPlayer = mp
            }
        } catch (_: Exception) {
            timeoutJob?.cancel()
            preparedSurahKey = null
            if (isLocalFile) {
                runCatching { verifiedLocalFile?.delete() }
                _corruptedFileEvents.tryEmit(PersistentOfflineStorage.surahAudioKey(reciterId, surahNumber))
                _userNotices.tryEmit(CORRUPTED_FILE_MESSAGE_AR)
            }
            tryStreamIndex(
                surahNumber = surahNumber,
                surahName = surahName,
                reciterId = reciterId,
                targetKey = targetKey,
                urls = urls,
                index = index + 1,
                token = token,
                isOfficialFirstUrl = isOfficialFirstUrl,
                initialSeekMs = initialSeekMs,
                startAyahNumber = startAyahNumber,
                hadCorruptedLocalFile = hadCorruptedLocalFile || isLocalFile
            )
        }
    }

    fun seekToFraction(fraction: Float) {
        val mp = synchronized(playerLock) { mediaPlayer } ?: return
        val duration = _state.value.durationMs
        if (duration > 0) {
            clearSingleAyahBounds()
            val targetMs = (fraction.coerceIn(0f, 1f) * duration).toInt()
            seekPrecise(mp, targetMs)
            val current = _state.value
            val sNum = current.loadedSurahNumber
            val timing = activeTimingMap ?: if (sNum != null) ensureProportionalTimingMap(sNum, duration) else null
            val isOfficialMap = timing != null && !timing.isProportionalFallback
            val resolved = if (timing != null) {
                val latency = if (isOfficialMap) current.activeLatencyOffsetMs else 0
                val effectiveMs = (targetMs - latency).coerceAtLeast(0)
                timing.resolveEntryAtPosition(effectiveMs)
            } else null

            val nextEntry = resolved?.first
            val nextAyah = nextEntry?.ayahNumber
            val nextPage = nextEntry?.pageNumber ?: resolvePageForAyah(sNum, nextAyah)
            val nextWord = if (isOfficialMap && current.wordByWordEnabled && timing?.hasWordSegments == true) {
                resolved?.second
            } else null
            val nextSurah = if (sNum != null && nextAyah != null) sNum else null
            updateHighlightFlows(nextSurah, nextAyah, nextWord, nextPage)

            _state.update {
                it.copy(
                    currentPositionMs = targetMs,
                    isSingleAyahMode = false,
                    hasAyahTimings = timing != null,
                    activeSurahNumber = nextSurah,
                    activeAyahNumber = nextAyah,
                    activeMushafPage = nextPage,
                    activeVerseKey = if (nextSurah != null && nextAyah != null) "$nextSurah:$nextAyah" else null,
                    syncedAyahNumber = nextAyah,
                    syncedWordIndex = nextWord
                )
            }
        }
    }

    fun dismissAndStop() {
        sessionToken++
        prepareFlowJob?.cancel()
        prepareFlowJob = null
        activeTimingMap = null
        clearSingleAyahBounds()
        releasePlayerOnly()
        preparedSurahKey = null
        updateHighlightFlows(null, null, null)
        val cur = _state.value
        _state.value = AudioPlayerState(
            selectedReciter = cur.selectedReciter,
            playbackSpeed = cur.playbackSpeed,
            wordByWordEnabled = cur.wordByWordEnabled,
            audioOutputRoute = cur.audioOutputRoute,
            bluetoothOffsetMs = cur.bluetoothOffsetMs,
            speakerOffsetMs = cur.speakerOffsetMs
        )
    }

    fun pauseIfPlaying() {
        val mp = mediaPlayer ?: return
        if (runCatching { mp.isPlaying }.getOrDefault(false)) {
            runCatching { mp.pause() }
            stopProgressTicker()
            _state.update { it.copy(isPlaying = false) }
        }
    }

    fun stopAndRelease(keepReciter: Boolean = true) {
        sessionToken++
        prepareFlowJob?.cancel()
        prepareFlowJob = null
        activeTimingMap = null
        clearSingleAyahBounds()
        releasePlayerOnly()
        preparedSurahKey = null
        updateHighlightFlows(null, null, null)
        val cur = _state.value
        _state.value = AudioPlayerState(
            selectedReciter = if (keepReciter) cur.selectedReciter else OfflineIslamicData.reciters.first(),
            playbackSpeed = cur.playbackSpeed,
            wordByWordEnabled = cur.wordByWordEnabled,
            audioOutputRoute = cur.audioOutputRoute,
            bluetoothOffsetMs = cur.bluetoothOffsetMs,
            speakerOffsetMs = cur.speakerOffsetMs
        )
    }

    private fun configureSingleAyahBounds(
        singleAyahOnly: Boolean,
        startMs: Int,
        endMs: Int,
        repeatMode: AyahRepeatMode,
        fallbackCallback: (() -> Unit)? = null
    ) {
        if (!singleAyahOnly) {
            clearSingleAyahBounds()
            return
        }
        playSingleAyahOnly = true
        singleAyahStartMs = startMs
        stopAtMs = endMs
        singleAyahRepeatMode = repeatMode
        singleAyahFallbackCallback = fallbackCallback
        singleAyahRemainingRepeats = when (repeatMode) {
            AyahRepeatMode.ONCE -> 0
            AyahRepeatMode.THREE -> 2
            AyahRepeatMode.FIVE -> 4
            AyahRepeatMode.CONTINUOUS -> Int.MAX_VALUE
        }
    }

    private fun clearSingleAyahBounds() {
        playSingleAyahOnly = false
        singleAyahStartMs = null
        stopAtMs = null
        singleAyahRepeatMode = AyahRepeatMode.ONCE
        singleAyahRemainingRepeats = 0
        singleAyahSeekGraceUntilMs = 0L
        singleAyahFallbackCallback = null
    }

    private fun handleSingleAyahBoundaryReached(mp: MediaPlayer): Boolean {
        val startMs = singleAyahStartMs ?: return false
        if (singleAyahRepeatMode == AyahRepeatMode.CONTINUOUS) {
            seekPrecise(mp, startMs)
            runCatching { if (!mp.isPlaying) mp.start() }
            return true
        }
        if (singleAyahRemainingRepeats > 0) {
            singleAyahRemainingRepeats--
            seekPrecise(mp, startMs)
            runCatching { if (!mp.isPlaying) mp.start() }
            return true
        }
        // Finished single Ayah cleanly -> immediately pause & clear highlight
        clearSingleAyahBounds()
        runCatching { if (mp.isPlaying) mp.pause() }
        stopProgressTicker()
        updateHighlightFlows(null, null, null)
        _state.update {
            it.copy(
                isPlaying = false,
                isSingleAyahMode = false,
                activeVerseKey = null,
                syncedAyahNumber = null,
                syncedWordIndex = null
            )
        }
        return false
    }

    private fun applyResolvedHighlightForPosition(posMs: Int) {
        val cur = _state.value
        val sNum = cur.loadedSurahNumber ?: return
        val timing = activeTimingMap ?: if (cur.durationMs > 0) {
            ensureProportionalTimingMap(sNum, cur.durationMs)
        } else null
        if (timing == null) return

        val isOfficialMap = !timing.isProportionalFallback
        val effectiveMs = (posMs - if (isOfficialMap) cur.activeLatencyOffsetMs else 0).coerceAtLeast(0)
        val resolved = timing.resolveEntryAtPosition(effectiveMs)
        val nextEntry = resolved?.first
        val nextAyah = nextEntry?.ayahNumber
        val nextPage = nextEntry?.pageNumber ?: resolvePageForAyah(sNum, nextAyah)
        val nextWord = if (isOfficialMap && cur.wordByWordEnabled && timing.hasWordSegments) resolved?.second else null
        val nextSurah = if (nextAyah != null) sNum else null

        if (nextAyah != cur.syncedAyahNumber ||
            nextWord != cur.syncedWordIndex ||
            nextPage != cur.activeMushafPage ||
            nextSurah != cur.activeSurahNumber
        ) {
            updateHighlightFlows(nextSurah, nextAyah, nextWord, nextPage)
            _state.update {
                it.copy(
                    currentPositionMs = posMs,
                    hasAyahTimings = true,
                    activeSurahNumber = nextSurah,
                    activeAyahNumber = nextAyah,
                    activeMushafPage = nextPage,
                    activeVerseKey = if (nextSurah != null && nextAyah != null) "$nextSurah:$nextAyah" else null,
                    syncedAyahNumber = nextAyah,
                    syncedWordIndex = nextWord
                )
            }
        }
    }

    private fun safeReleaseSinglePlayer(player: MediaPlayer) {
        try {
            try { player.setOnPreparedListener(null) } catch (_: Exception) {}
            try { player.setOnCompletionListener(null) } catch (_: Exception) {}
            try { player.setOnErrorListener(null) } catch (_: Exception) {}
            try {
                if (player.isPlaying) {
                    player.stop()
                }
            } catch (_: Exception) {}
            try { player.reset() } catch (_: Exception) {}
        } finally {
            try { player.release() } catch (_: Exception) {}
        }
    }

    private fun releasePlayerOnly() {
        stopProgressTicker()
        timeoutJob?.cancel()
        timeoutJob = null
        val oldPlayer = synchronized(playerLock) {
            val p = mediaPlayer
            mediaPlayer = null
            p
        }
        if (oldPlayer != null) {
            safeReleaseSinglePlayer(oldPlayer)
        }
    }

    /**
     * Real-time audio position tracker running ONLY while audio is actively playing.
     *
     * Polls `player.currentPosition` and `player.duration` every 250ms (or 80ms when official
     * word-by-word segments are active), automatically resolves the active Ayah and Mushaf page
     * from exact official timestamps OR guaranteed offline proportional timings, and updates
     * `activeSurahNumber`, `activeAyahNumber`, and `activeMushafPage` immediately.
     */
    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch(Dispatchers.Main) {
            var tickCount = 0
            while (isActive) {
                val mp = synchronized(playerLock) { mediaPlayer }
                val isMpPlaying = mp != null && runCatching { mp.isPlaying }.getOrDefault(false)
                var pollDelayMs = 250L

                if (mp != null && isMpPlaying) {
                    val cur = _state.value
                    val posMs = runCatching { mp.currentPosition }.getOrDefault(cur.currentPositionMs).coerceAtLeast(0)
                    val durMs = runCatching { mp.duration }.getOrDefault(cur.durationMs).coerceAtLeast(0)
                    val sNum = cur.loadedSurahNumber

                    // Build proportional offline timing map automatically if official timings aren't active
                    val timing = activeTimingMap ?: if (sNum != null && durMs > 0) {
                        ensureProportionalTimingMap(sNum, durMs)
                    } else null

                    val isOfficialMap = timing != null && !timing.isProportionalFallback
                    val useFastWordTick = isOfficialMap && cur.wordByWordEnabled && timing?.hasWordSegments == true
                    pollDelayMs = if (useFastWordTick) 80L else 250L

                    val effectiveMs = (posMs - if (isOfficialMap) cur.activeLatencyOffsetMs else 0).coerceAtLeast(0)

                    // Check exact single-Ayah end boundary when playing a single Ayah only
                    val stopBoundary = stopAtMs
                    if (playSingleAyahOnly &&
                        stopBoundary != null &&
                        SystemClock.elapsedRealtime() >= singleAyahSeekGraceUntilMs &&
                        effectiveMs >= stopBoundary
                    ) {
                        val looped = handleSingleAyahBoundaryReached(mp)
                        if (!looped) break
                        delay(80L)
                        continue
                    }

                    val resolved = timing?.resolveEntryAtPosition(effectiveMs)
                    val nextEntry = resolved?.first
                    val nextAyah = nextEntry?.ayahNumber
                    val nextPage = nextEntry?.pageNumber ?: resolvePageForAyah(sNum, nextAyah)
                    val nextWord = if (useFastWordTick) resolved?.second else null
                    val nextSurah = if (sNum != null && nextAyah != null) sNum else null

                    val highlightChanged = nextAyah != cur.syncedAyahNumber ||
                        nextWord != cur.syncedWordIndex ||
                        nextPage != cur.activeMushafPage ||
                        nextSurah != cur.activeSurahNumber
                    val shouldUpdateSeekBar = !useFastWordTick || (tickCount % 3 == 0)

                    if (highlightChanged) {
                        updateHighlightFlows(nextSurah, nextAyah, nextWord, nextPage)
                    }

                    if (highlightChanged || shouldUpdateSeekBar || durMs != cur.durationMs) {
                        val nextKey = if (nextSurah != null && nextAyah != null) {
                            "$nextSurah:$nextAyah"
                        } else null
                        _state.update {
                            it.copy(
                                currentPositionMs = posMs,
                                durationMs = durMs,
                                hasAyahTimings = timing != null,
                                activeSurahNumber = nextSurah,
                                activeAyahNumber = nextAyah,
                                activeMushafPage = nextPage,
                                activeVerseKey = nextKey,
                                syncedAyahNumber = nextAyah,
                                syncedWordIndex = nextWord
                            )
                        }
                    }
                    tickCount++
                }
                delay(pollDelayMs)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }
}
