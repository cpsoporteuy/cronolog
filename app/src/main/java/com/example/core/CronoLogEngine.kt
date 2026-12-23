package com.example.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.audio.AudioRecorderManager
import com.example.data.model.CronoFormat
import com.example.data.model.CronoLogPrefs
import com.example.data.model.LapMarker
import com.example.data.model.SaveMode
import com.example.data.model.TimerRuntimeState
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.RecordingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.abs

class CronoLogEngine(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val recordingRepository: RecordingRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val recorder = AudioRecorderManager(context)

    private val _state = MutableStateFlow(TimerRuntimeState())
    val state: StateFlow<TimerRuntimeState> = _state.asStateFlow()

    private val _prefs = MutableStateFlow(CronoLogPrefs())
    val prefs: StateFlow<CronoLogPrefs> = _prefs.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // Monotonic clock anchors (never drift on screen lock or CPU sleep)
    private var timerAccumulatedMs: Long = 0L
    private var timerStartRealtimeMs: Long = 0L

    private var recAccumulatedMs: Long = 0L
    private var recStartRealtimeMs: Long = 0L
    private var recCreatedAtEpochMs: Long = 0L
    private var recTempFile: File? = null

    private var tickJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val levelsHistory = FloatArray(TimerRuntimeState.AUDIO_BAR_COUNT) { 0f }

    init {
        recorder.onUnexpectedInterruption = {
            scope.launch {
                val s = _state.value
                if (s.isRecording && !s.isRecPaused) {
                    pauseRecordingOnly()
                    _messages.tryEmit("Audio pausado por interrupción del sistema.")
                }
            }
        }

        scope.launch {
            preferencesRepository.prefsFlow.collect { latestPrefs ->
                _prefs.value = latestPrefs
            }
        }

        // Restore running/paused stopwatch anchor after process recreation
        scope.launch {
            val anchor = preferencesRepository.loadTimerAnchor()
            val now = SystemClock.elapsedRealtime()
            if (anchor.isRunning && anchor.startRealtimeMs > 0L && anchor.startRealtimeMs <= now) {
                timerAccumulatedMs = anchor.accumulatedMs.coerceAtLeast(0L)
                timerStartRealtimeMs = anchor.startRealtimeMs
                _state.value = _state.value.copy(
                    isRunning = true,
                    elapsedMs = currentTimerElapsedMs(now)
                )
                ensureTickerRunning()
            } else if (anchor.accumulatedMs > 0L) {
                timerAccumulatedMs = anchor.accumulatedMs
                _state.value = _state.value.copy(
                    isRunning = false,
                    elapsedMs = timerAccumulatedMs
                )
            }
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun currentTimerElapsedMs(now: Long = SystemClock.elapsedRealtime()): Long {
        return if (_state.value.isRunning) {
            timerAccumulatedMs + (now - timerStartRealtimeMs).coerceAtLeast(0L)
        } else {
            timerAccumulatedMs
        }
    }

    private fun currentRecDurationMs(now: Long = SystemClock.elapsedRealtime()): Long {
        val s = _state.value
        return when {
            !s.isRecording -> 0L
            s.isRecPaused -> recAccumulatedMs
            else -> recAccumulatedMs + (now - recStartRealtimeMs).coerceAtLeast(0L)
        }
    }

    fun toggleTimer() {
        if (_state.value.isRunning) {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    fun startTimer() {
        val s = _state.value
        if (s.isRunning) return
        val now = SystemClock.elapsedRealtime()
        timerStartRealtimeMs = now
        _state.value = s.copy(isRunning = true, elapsedMs = currentTimerElapsedMs(now))

        if (s.isRecording && s.isRecPaused && _prefs.value.syncRecordWithTimer) {
            resumeRecordingOnly(now)
        }
        persistTimerAnchorAsync()
        ensureTickerRunning()
    }

    fun pauseTimer() {
        val s = _state.value
        if (!s.isRunning) return
        val now = SystemClock.elapsedRealtime()
        timerAccumulatedMs = currentTimerElapsedMs(now)
        timerStartRealtimeMs = 0L
        _state.value = s.copy(isRunning = false, elapsedMs = timerAccumulatedMs)

        if (s.isRecording && !s.isRecPaused && _prefs.value.syncRecordWithTimer) {
            pauseRecordingOnly(now)
        }
        persistTimerAnchorAsync()
        stopTickerIfIdle()
    }

    fun toggleRecording(): Boolean {
        return if (_state.value.isRecording) {
            stopAndSaveRecording()
            true
        } else {
            startRecording()
        }
    }

    fun startRecording(): Boolean {
        if (_state.value.isRecording) return true
        if (!hasMicPermission()) {
            _messages.tryEmit("Permiso de micrófono denegado. Habilítalo en los ajustes del sistema.")
            return false
        }

        val nowEpoch = System.currentTimeMillis()
        val nowRealtime = SystemClock.elapsedRealtime()
        val fileName = CronoFormat.formatFileNameTimestamp(nowEpoch)
        val tempFile = File(recordingRepository.tempRecordingsDir(), fileName)

        if (!recorder.start(tempFile)) {
            _messages.tryEmit("No se pudo iniciar la grabación de audio.")
            return false
        }

        recTempFile = tempFile
        recCreatedAtEpochMs = nowEpoch
        recAccumulatedMs = 0L
        recStartRealtimeMs = nowRealtime
        levelsHistory.fill(0.05f)

        val currentState = _state.value
        val shouldStartTimer = !currentState.isRunning
        if (shouldStartTimer) {
            timerStartRealtimeMs = nowRealtime
        }

        _state.value = currentState.copy(
            isRunning = true,
            isRecording = true,
            isRecPaused = false,
            elapsedMs = if (shouldStartTimer) timerAccumulatedMs else currentTimerElapsedMs(nowRealtime),
            recDurationMs = 0L,
            audioLevels = levelsHistory.toList()
        )

        acquireWakeLock()
        persistTimerAnchorAsync()
        ensureTickerRunning()
        return true
    }

    fun toggleRecordingPause() {
        val s = _state.value
        if (!s.isRecording) return
        if (s.isRecPaused) {
            resumeRecordingOnly()
        } else {
            pauseRecordingOnly()
        }
    }

    private fun pauseRecordingOnly(now: Long = SystemClock.elapsedRealtime()) {
        val s = _state.value
        if (!s.isRecording || s.isRecPaused) return
        val paused = recorder.pause()
        if (paused) {
            recAccumulatedMs = currentRecDurationMs(now)
            recStartRealtimeMs = 0L
            _state.value = s.copy(
                isRecPaused = true,
                recDurationMs = recAccumulatedMs
            )
            releaseWakeLock()
            stopTickerIfIdle()
        }
    }

    private fun resumeRecordingOnly(now: Long = SystemClock.elapsedRealtime()) {
        val s = _state.value
        if (!s.isRecording || !s.isRecPaused) return
        val resumed = recorder.resume()
        if (resumed) {
            recStartRealtimeMs = now
            _state.value = s.copy(isRecPaused = false)
            acquireWakeLock()
            ensureTickerRunning()
        }
    }

    fun stopAndSaveRecording(clearTimerAfter: Boolean = false) {
        val s = _state.value
        if (!s.isRecording) {
            if (clearTimerAfter) resetTimerStateOnly()
            return
        }

        val finalDurationMs = currentRecDurationMs().coerceAtLeast(1000L)
        val createdAt = recCreatedAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        val lapsSnapshot = s.laps.toList()
        val completedFile = recorder.stop()
        releaseWakeLock()

        recTempFile = null
        recAccumulatedMs = 0L
        recStartRealtimeMs = 0L
        recCreatedAtEpochMs = 0L
        levelsHistory.fill(0f)

        if (clearTimerAfter) {
            timerAccumulatedMs = 0L
            timerStartRealtimeMs = 0L
            _state.value = _state.value.copy(
                elapsedMs = 0L,
                isRunning = false,
                isRecording = false,
                isRecPaused = false,
                recDurationMs = 0L,
                audioLevels = List(TimerRuntimeState.AUDIO_BAR_COUNT) { 0f },
                laps = emptyList()
            )
            persistTimerAnchorAsync()
        } else {
            _state.value = _state.value.copy(
                isRecording = false,
                isRecPaused = false,
                recDurationMs = 0L,
                audioLevels = List(TimerRuntimeState.AUDIO_BAR_COUNT) { 0f }
            )
        }
        stopTickerIfIdle()

        if (completedFile == null) {
            _messages.tryEmit("No se pudo guardar el archivo de audio.")
            return
        }

        scope.launch {
            val currentPrefs = preferencesRepository.prefsFlow.first()
            val fileName = CronoFormat.formatFileNameTimestamp(createdAt)
            val title = "Grabación ${CronoFormat.formatTimeOfDay(createdAt)}"
            val saved = recordingRepository.saveCompletedRecording(
                tempFile = completedFile,
                createdAt = createdAt,
                durationMs = finalDurationMs,
                fileName = fileName,
                title = title,
                laps = lapsSnapshot,
                saveMode = SaveMode.fromKey(currentPrefs.saveMode),
                saveFolderUri = currentPrefs.saveFolderUri
            )
            if (saved == null) {
                _messages.tryEmit("No se pudo guardar el archivo de audio.")
            }
        }
    }

    fun reset() {
        if (_state.value.isRecording) {
            stopAndSaveRecording(clearTimerAfter = true)
        } else {
            resetTimerStateOnly()
        }
    }

    private fun resetTimerStateOnly() {
        timerAccumulatedMs = 0L
        timerStartRealtimeMs = 0L
        levelsHistory.fill(0f)
        _state.value = _state.value.copy(
            elapsedMs = 0L,
            isRunning = false,
            isRecording = false,
            isRecPaused = false,
            recDurationMs = 0L,
            audioLevels = List(TimerRuntimeState.AUDIO_BAR_COUNT) { 0f },
            laps = emptyList()
        )
        persistTimerAnchorAsync()
        stopTickerIfIdle()
    }

    fun addLapMarker(): LapMarker {
        val currentMs = currentTimerElapsedMs()
        val existing = _state.value.laps
        val index = existing.size + 1
        val lap = LapMarker(
            id = "lap_${UUID.randomUUID().toString().take(8)}",
            timeMs = currentMs,
            label = "Marca $index"
        )
        _state.value = _state.value.copy(laps = existing + lap)
        _messages.tryEmit("Marca guardada en ${CronoFormat.formatMmSs(currentMs)}")
        return lap
    }

    fun setOverlayVisible(visible: Boolean) {
        if (_state.value.isOverlayVisible != visible) {
            _state.value = _state.value.copy(isOverlayVisible = visible)
        }
    }

    fun saveOverlayPosition(x: Int, y: Int) {
        scope.launch {
            preferencesRepository.setOverlayPosition(x, y)
        }
    }

    private fun persistTimerAnchorAsync() {
        val isRunning = _state.value.isRunning
        val acc = timerAccumulatedMs
        val start = timerStartRealtimeMs
        scope.launch {
            preferencesRepository.saveTimerAnchor(acc, start, isRunning)
        }
    }

    private fun ensureTickerRunning() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (isActive) {
                val s = _state.value
                val shouldTick = s.isRunning || (s.isRecording && !s.isRecPaused)
                if (!shouldTick) break

                val now = SystemClock.elapsedRealtime()
                val elapsed = currentTimerElapsedMs(now)
                val recDur = currentRecDurationMs(now)

                val updatedLevels = if (s.isRecording && !s.isRecPaused) {
                    val raw = recorder.readNormalizedAmplitude()
                    // Shift waveform softly left-to-right and add slight harmonic variation for smooth 18-bar motion
                    for (i in 0 until levelsHistory.size - 1) {
                        levelsHistory[i] = levelsHistory[i + 1] * 0.96f
                    }
                    val jitter = 0.85f + (abs((now % 37L) - 18L) / 60f)
                    levelsHistory[levelsHistory.lastIndex] = (raw * jitter).coerceIn(0.05f, 1f)
                    levelsHistory.toList()
                } else {
                    s.audioLevels
                }

                _state.value = s.copy(
                    elapsedMs = elapsed,
                    recDurationMs = recDur,
                    audioLevels = updatedLevels
                )
                delay(100L)
            }
        }
    }

    private fun stopTickerIfIdle() {
        val s = _state.value
        if (!s.isRunning && !(s.isRecording && !s.isRecPaused)) {
            tickJob?.cancel()
            tickJob = null
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = context.getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "CronoLog::AudioRecordingLock"
        ).apply {
            setReferenceCounted(false)
            // Safety cap: 4 hours max to protect device battery if forgotten
            runCatching { acquire(4 * 60 * 60 * 1000L) }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { wl ->
            if (wl.isHeld) {
                runCatching { wl.release() }
            }
        }
    }

    /**
     * Refreshes the displayed elapsed time immediately when returning from screen-off or background.
     */
    fun syncClockNow() {
        val s = _state.value
        if (s.isRunning || (s.isRecording && !s.isRecPaused)) {
            val now = SystemClock.elapsedRealtime()
            _state.value = s.copy(
                elapsedMs = currentTimerElapsedMs(now),
                recDurationMs = currentRecDurationMs(now)
            )
            ensureTickerRunning()
        }
    }
}
