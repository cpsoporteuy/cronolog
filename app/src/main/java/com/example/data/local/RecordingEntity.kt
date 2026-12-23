package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.LapMarker
import com.example.data.model.RecordingItem

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val fileUri: String,
    val lapsJson: String
) {
    fun toModel(): RecordingItem = RecordingItem(
        id = id,
        title = title,
        createdAt = createdAt,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        fileUri = fileUri,
        laps = LapMarker.fromJson(lapsJson)
    )

    companion object {
        fun fromModel(item: RecordingItem): RecordingEntity = RecordingEntity(
            id = item.id,
            title = item.title,
            createdAt = item.createdAt,
            durationMs = item.durationMs,
            sizeBytes = item.sizeBytes,
            mimeType = item.mimeType,
            fileUri = item.fileUri,
            lapsJson = LapMarker.toJson(item.laps)
        )
    }
}
