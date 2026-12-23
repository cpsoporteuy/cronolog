package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.audio.AudioPlayerManager
import com.example.core.CronoLogEngine
import com.example.data.local.CronoLogDatabase
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.RecordingRepository

class CronoLogApp : Application() {

    lateinit var database: CronoLogDatabase
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var recordingRepository: RecordingRepository
        private set
    lateinit var engine: CronoLogEngine
        private set
    lateinit var playerManager: AudioPlayerManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = CronoLogDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        recordingRepository = RecordingRepository(this, database.recordingDao())
        engine = CronoLogEngine(this, preferencesRepository, recordingRepository)
        playerManager = AudioPlayerManager(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "cronolog_session_channel"
    }
}
