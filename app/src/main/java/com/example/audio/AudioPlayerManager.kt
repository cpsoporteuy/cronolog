package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import com.example.data.model.RecordingItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

@Immutable
data class PlaybackState(
    val activeRecordingId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null
)

class AudioPlayerManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun togglePlay(item: RecordingItem) {
        val current = _state.value
        if (current.activeRecordingId == item.id && mediaPlayer != null) {
            if (current.isPlaying) {
                pause()
            } else {
                resume()
            }
            return
        }
        startPlayback(item, startAtMs = 0L)
    }

    fun seekAndPlay(item: RecordingItem, targetMs: Long) {
        val current = _state.value
        val clamped = targetMs.coerceIn(0L, item.durationMs.coerceAtLeast(targetMs))
        if (current.activeRecordingId == item.id && mediaPlayer != null) {
            runCatching { mediaPlayer?.seekTo(clamped.toInt()) }
            _state.value = current.copy(positionMs = clamped, error = null)
            if (!current.isPlaying) {
                resume()
            }
        } else {
            startPlayback(item, startAtMs = clamped)
        }
    }

    fun seekTo(item: RecordingItem, targetMs: Long) {
        val current = _state.value
        if (current.activeRecordingId == item.id && mediaPlayer != null) {
            val dur = current.durationMs.takeIf { it > 0L } ?: item.durationMs
            val clamped = targetMs.coerceIn(0L, dur.coerceAtLeast(0L))
            runCatching { mediaPlayer?.seekTo(clamped.toInt()) }
            _state.value = current.copy(positionMs = clamped)
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        if (mp.isPlaying) {
            runCatching { mp.pause() }
        }
        progressJob?.cancel()
        _state.value = _state.value.copy(
            isPlaying = false,
            positionMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(_state.value.positionMs)
        )
    }

    private fun resume() {
        val mp = mediaPlayer ?: return
        runCatching { mp.start() }
        _state.value = _state.value.copy(isPlaying = true, error = null)
        startProgressPolling()
    }

    private fun startPlayback(item: RecordingItem, startAtMs: Long) {
        stop()
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            if (item.fileUri.startsWith("content://")) {
                mp.setDataSource(context, item.fileUri.toUri())
            } else {
                val file = File(item.fileUri)
                if (!file.exists()) {
                    mp.release()
                    _state.value = PlaybackState(error = "Archivo de audio no encontrado.")
                    return
                }
                mp.setDataSource(file.absolutePath)
            }
            mp.setOnCompletionListener {
                progressJob?.cancel()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    positionMs = _state.value.durationMs
                )
                runCatching { mp.seekTo(0) }
            }
            mp.setOnErrorListener { _, _, _ ->
                stop()
                _state.value = PlaybackState(error = "No se pudo reproducir el audio.")
                true
            }
            mp.prepare()
            val actualDuration = mp.duration.toLong().takeIf { it > 0L } ?: item.durationMs
            val clampedStart = startAtMs.coerceIn(0L, actualDuration.coerceAtLeast(0L))
            if (clampedStart > 0L) {
                mp.seekTo(clampedStart.toInt())
            }
            mp.start()
            mediaPlayer = mp
            _state.value = PlaybackState(
                activeRecordingId = item.id,
                isPlaying = true,
                positionMs = clampedStart,
                durationMs = actualDuration,
                error = null
            )
            startProgressPolling()
        } catch (_: Exception) {
            runCatching { mp.release() }
            _state.value = PlaybackState(error = "No se pudo reproducir el audio.")
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                _state.value = _state.value.copy(
                    isPlaying = playing,
                    positionMs = pos
                )
                if (!playing) break
                delay(100L)
            }
        }
    }

    fun stopIfPlayingId(id: String) {
        if (_state.value.activeRecordingId == id) {
            stop()
        }
    }

    fun stop() {
        progressJob?.cancel()
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        _state.value = PlaybackState()
    }
}
