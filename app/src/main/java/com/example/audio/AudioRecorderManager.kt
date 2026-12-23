package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import kotlin.math.log10

class AudioRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentOutputFile: File? = null
    private var audioManager: AudioManager? = context.getSystemService(AudioManager::class.java)
    private var focusRequest: AudioFocusRequest? = null

    var onUnexpectedInterruption: (() -> Unit)? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        ) {
            onUnexpectedInterruption?.invoke()
        }
    }

    val isActive: Boolean get() = recorder != null

    fun start(outputFile: File): Boolean {
        stopAndReleaseInternal()
        outputFile.parentFile?.mkdirs()
        currentOutputFile = outputFile

        requestAudioFocus()

        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        return try {
            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setAudioChannels(1)
                setOutputFile(outputFile.absolutePath)
                setOnErrorListener { _, _, _ ->
                    onUnexpectedInterruption?.invoke()
                }
                prepare()
                start()
            }
            recorder = newRecorder
            true
        } catch (_: Exception) {
            runCatching { newRecorder.release() }
            runCatching { outputFile.delete() }
            abandonAudioFocus()
            currentOutputFile = null
            recorder = null
            false
        }
    }

    fun pause(): Boolean {
        val r = recorder ?: return false
        return try {
            r.pause()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun resume(): Boolean {
        val r = recorder ?: return false
        return try {
            requestAudioFocus()
            r.resume()
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Stops recording and returns the completed file if valid (> 0 bytes), or null on failure.
     */
    fun stop(): File? {
        val r = recorder ?: return null
        val file = currentOutputFile
        recorder = null
        currentOutputFile = null

        val stoppedCleanly = try {
            r.stop()
            true
        } catch (_: RuntimeException) {
            false
        } finally {
            runCatching { r.reset() }
            runCatching { r.release() }
            abandonAudioFocus()
        }

        if (!stoppedCleanly || file == null || !file.exists() || file.length() == 0L) {
            runCatching { file?.delete() }
            return null
        }
        return file
    }

    /**
     * Returns normalized microphone amplitude in [0.0, 1.0] using a logarithmic speech curve
     * so quiet voices and loud sounds both look natural on the 18-bar live meter.
     */
    fun readNormalizedAmplitude(): Float {
        val r = recorder ?: return 0f
        val amp = try {
            r.maxAmplitude
        } catch (_: Exception) {
            0
        }
        if (amp <= 10) return 0.03f
        val db = 20.0 * log10(amp / 32767.0)
        // Map roughly -55 dB .. -4 dB to 0.04 .. 1.0
        val normalized = ((db + 55.0) / 51.0).toFloat()
        return normalized.coerceIn(0.04f, 1f)
    }

    private fun stopAndReleaseInternal() {
        val r = recorder
        recorder = null
        currentOutputFile = null
        if (r != null) {
            runCatching { r.stop() }
            runCatching { r.reset() }
            runCatching { r.release() }
        }
        abandonAudioFocus()
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            focusRequest = req
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req -> runCatching { am.abandonAudioFocusRequest(req) } }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(focusListener) }
        }
    }

    fun release() {
        stopAndReleaseInternal()
    }
}
