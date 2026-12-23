package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CronoLogApp
import com.example.audio.PlaybackState
import com.example.data.model.CronoLogPrefs
import com.example.data.model.DigitFontOption
import com.example.data.model.RecordingItem
import com.example.data.model.SaveMode
import com.example.data.model.ThemeMode
import com.example.data.model.TimerRuntimeState
import com.example.service.FloatingOverlayService
import com.example.util.ShareAndExportHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CronoLogViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CronoLogApp
    private val engine = app.engine
    private val prefsRepo = app.preferencesRepository
    private val recordingRepo = app.recordingRepository
    private val player = app.playerManager

    val timerState: StateFlow<TimerRuntimeState> = engine.state
    val prefs: StateFlow<CronoLogPrefs> = engine.prefs
    val playbackState: StateFlow<PlaybackState> = player.state

    val recordings: StateFlow<List<RecordingItem>> = recordingRepo.recordingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            engine.messages.collect { msg ->
                _toastEvents.tryEmit(msg)
            }
        }
    }

    fun onAppResumed() {
        engine.syncClockNow()
    }

    fun toggleTimer() = engine.toggleTimer()

    fun toggleRecording(context: Context) {
        if (timerState.value.isRecording) {
            engine.stopAndSaveRecording()
        } else {
            // Stop any active playback so mic captures cleanly
            player.stop()
            FloatingOverlayService.startRecordingForeground(context)
        }
    }

    fun toggleRecordingPause() = engine.toggleRecordingPause()

    fun reset() = engine.reset()

    fun addLapMarker() = engine.addLapMarker()

    fun showOverlay(context: Context) {
        FloatingOverlayService.showOverlay(context)
    }

    fun hideOverlay(context: Context) {
        FloatingOverlayService.hideOverlay(context)
    }

    // Playback actions
    fun togglePlayRecording(item: RecordingItem) {
        player.togglePlay(item)
    }

    fun seekAndPlayRecording(item: RecordingItem, targetMs: Long) {
        player.seekAndPlay(item, targetMs)
    }

    fun seekRecording(item: RecordingItem, targetMs: Long) {
        player.seekTo(item, targetMs)
    }

    // Recording management
    fun renameRecording(id: String, newTitle: String) {
        viewModelScope.launch {
            recordingRepo.renameRecording(id, newTitle)
        }
    }

    fun deleteRecording(item: RecordingItem) {
        player.stopIfPlayingId(item.id)
        viewModelScope.launch {
            recordingRepo.deleteRecording(item)
        }
    }

    fun exportRecording(item: RecordingItem) {
        viewModelScope.launch {
            val destLabel = recordingRepo.exportToPublic(item)
            if (destLabel != null) {
                _toastEvents.tryEmit("Copia guardada en $destLabel")
            } else {
                _toastEvents.tryEmit("No se pudo exportar la grabación.")
            }
        }
    }

    fun shareSystem(context: Context, item: RecordingItem) {
        if (!ShareAndExportHelper.shareSystem(context, item, recordingRepo)) {
            _toastEvents.tryEmit("No se pudo compartir la grabación.")
        }
    }

    fun shareWhatsApp(context: Context, item: RecordingItem) {
        val ok = ShareAndExportHelper.shareToPackage(
            context,
            item,
            recordingRepo,
            listOf("com.whatsapp", "com.whatsapp.w4b")
        )
        if (!ok) _toastEvents.tryEmit("WhatsApp no está instalado.")
    }

    fun shareTelegram(context: Context, item: RecordingItem) {
        val ok = ShareAndExportHelper.shareToPackage(
            context,
            item,
            recordingRepo,
            listOf("org.telegram.messenger", "org.telegram.messenger.web")
        )
        if (!ok) _toastEvents.tryEmit("Telegram no está instalado.")
    }

    fun shareEmail(context: Context, item: RecordingItem) {
        ShareAndExportHelper.shareByEmail(context, item, recordingRepo)
    }

    fun copySummary(context: Context, item: RecordingItem) {
        ShareAndExportHelper.copySummaryToClipboard(context, item)
        _toastEvents.tryEmit("Resumen copiado al portapapeles")
    }

    // Preferences mutations
    fun setOpacity(value: Int) {
        viewModelScope.launch { prefsRepo.setOpacity(value) }
    }

    fun setBlurEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBlurEnabled(enabled) }
    }

    fun toggleCompact() {
        viewModelScope.launch { prefsRepo.setCompact(!prefs.value.isCompact) }
    }

    fun setCompact(compact: Boolean) {
        viewModelScope.launch { prefsRepo.setCompact(compact) }
    }

    fun setSyncRecordWithTimer(sync: Boolean) {
        viewModelScope.launch { prefsRepo.setSyncRecordWithTimer(sync) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setSaveMode(mode: SaveMode) {
        viewModelScope.launch { prefsRepo.setSaveMode(mode) }
    }

    fun setSaveFolderUri(uri: String?) {
        viewModelScope.launch { prefsRepo.setSaveFolderUri(uri) }
    }

    fun setDigitFont(font: DigitFontOption) {
        viewModelScope.launch { prefsRepo.setDigitFont(font) }
    }

    fun setDigitWeight(weight: Int) {
        viewModelScope.launch { prefsRepo.setDigitWeight(weight) }
    }

    fun setDigitColor(hexOrAuto: String) {
        viewModelScope.launch { prefsRepo.setDigitColor(hexOrAuto) }
    }

    fun setSurfaceColor(hexOrAuto: String) {
        viewModelScope.launch { prefsRepo.setSurfaceColor(hexOrAuto) }
    }

    fun setShowUnitLabels(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowUnitLabels(show) }
    }

    fun resetStyleDefaults() {
        viewModelScope.launch { prefsRepo.resetStyleDefaults() }
    }
}
