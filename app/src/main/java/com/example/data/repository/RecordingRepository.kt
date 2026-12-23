package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.net.toUri
import com.example.data.local.RecordingDao
import com.example.data.local.RecordingEntity
import com.example.data.model.LapMarker
import com.example.data.model.RecordingItem
import com.example.data.model.SaveMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.UUID

class RecordingRepository(
    private val context: Context,
    private val recordingDao: RecordingDao
) {
    val recordingsFlow: Flow<List<RecordingItem>> = recordingDao.getAllRecordings()
        .map { entities -> entities.map { it.toModel() } }

    fun internalRecordingsDir(): File =
        File(context.filesDir, "recordings").apply { mkdirs() }

    fun tempRecordingsDir(): File =
        File(internalRecordingsDir(), "temp").apply { mkdirs() }

    /**
     * Moves or copies the completed temp recording file into the user's selected destination
     * (internal app folder, SAF tree URI, or public Music/CronoLog via MediaStore) and inserts
     * the metadata into Room.
     */
    suspend fun saveCompletedRecording(
        tempFile: File,
        createdAt: Long,
        durationMs: Long,
        fileName: String,
        title: String,
        laps: List<LapMarker>,
        saveMode: SaveMode,
        saveFolderUri: String?
    ): RecordingItem? = withContext(Dispatchers.IO) {
        if (!tempFile.exists() || tempFile.length() == 0L) return@withContext null

        val mimeType = "audio/mp4"
        val sizeBytes = tempFile.length()

        val savedLocationUri: String = when (saveMode) {
            SaveMode.APP -> moveToInternalStorage(tempFile, fileName)
            SaveMode.FOLDER -> {
                val treeUri = saveFolderUri?.let { runCatching { it.toUri() }.getOrNull() }
                if (treeUri != null) {
                    copyToSafFolder(tempFile, treeUri, fileName, mimeType)?.also {
                        runCatching { tempFile.delete() }
                    } ?: moveToInternalStorage(tempFile, fileName)
                } else {
                    moveToInternalStorage(tempFile, fileName)
                }
            }
            SaveMode.PUBLIC -> {
                copyToPublicMediaStore(tempFile, fileName, mimeType)?.also {
                    runCatching { tempFile.delete() }
                } ?: moveToInternalStorage(tempFile, fileName)
            }
        }

        val id = "rec_${createdAt}_${UUID.randomUUID().toString().take(6)}"
        val item = RecordingItem(
            id = id,
            title = title,
            createdAt = createdAt,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            mimeType = mimeType,
            fileUri = savedLocationUri,
            laps = laps
        )
        recordingDao.insertRecording(RecordingEntity.fromModel(item))
        item
    }

    suspend fun renameRecording(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        val cleaned = newTitle.trim()
        if (cleaned.isNotEmpty()) {
            recordingDao.renameRecording(id, cleaned)
        }
    }

    suspend fun deleteRecording(item: RecordingItem) = withContext(Dispatchers.IO) {
        recordingDao.deleteById(item.id)
        try {
            if (item.fileUri.startsWith("content://")) {
                val uri = item.fileUri.toUri()
                runCatching { context.contentResolver.delete(uri, null, null) }
            } else {
                val file = File(item.fileUri)
                if (file.exists()) file.delete()
            }
        } catch (_: Exception) {
            // Keep DB deletion consistent even if external file was manually removed
        }
    }

    /**
     * Exports a copy of an existing recording to public Music/CronoLog (MediaStore on API 29+ or
     * app external Music dir on API 24-28) without requiring broad storage permissions.
     */
    suspend fun exportToPublic(item: RecordingItem): String? = withContext(Dispatchers.IO) {
        val safeName = item.title
            .replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_\\- ]"), "")
            .trim()
            .replace(" ", "_")
            .ifEmpty { "cronolog_${item.createdAt}" } + ".m4a"

        val inputStream = openInputStreamForItem(item) ?: return@withContext null
        inputStream.use { input ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Audio.Media.MIME_TYPE, item.mimeType)
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/CronoLog")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext null
                return@withContext try {
                    resolver.openOutputStream(destUri)?.use { out ->
                        input.copyTo(out)
                    } ?: return@withContext null
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(destUri, values, null, null)
                    "Música/CronoLog/$safeName"
                } catch (_: Exception) {
                    runCatching { resolver.delete(destUri, null, null) }
                    null
                }
            } else {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
                    ?: context.filesDir
                val targetDir = File(baseDir, "CronoLog").apply { mkdirs() }
                val destFile = uniqueFile(targetDir, safeName)
                return@withContext try {
                    destFile.outputStream().use { out -> input.copyTo(out) }
                    "CronoLog/${destFile.name}"
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    fun openInputStreamForItem(item: RecordingItem) = try {
        if (item.fileUri.startsWith("content://")) {
            context.contentResolver.openInputStream(item.fileUri.toUri())
        } else {
            val file = File(item.fileUri)
            if (file.exists()) FileInputStream(file) else null
        }
    } catch (_: Exception) {
        null
    }

    private fun moveToInternalStorage(tempFile: File, fileName: String): String {
        val destFile = uniqueFile(internalRecordingsDir(), fileName)
        val moved = tempFile.renameTo(destFile)
        if (!moved) {
            tempFile.copyTo(destFile, overwrite = true)
            runCatching { tempFile.delete() }
        }
        return destFile.absolutePath
    }

    private fun copyToSafFolder(
        tempFile: File,
        treeUri: Uri,
        fileName: String,
        mimeType: String
    ): String? {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val newDocUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                mimeType,
                fileName
            ) ?: return null
            context.contentResolver.openOutputStream(newDocUri)?.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            newDocUri.toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun copyToPublicMediaStore(
        tempFile: File,
        fileName: String,
        mimeType: String
    ): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/CronoLog")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val destUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            resolver.openOutputStream(destUri)?.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out) }
            } ?: run {
                resolver.delete(destUri, null, null)
                return null
            }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(destUri, values, null, null)
            destUri.toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun uniqueFile(dir: File, desiredName: String): File {
        var candidate = File(dir, desiredName)
        if (!candidate.exists()) return candidate
        val base = desiredName.substringBeforeLast(".")
        val ext = desiredName.substringAfterLast(".", "m4a")
        var counter = 2
        while (candidate.exists()) {
            candidate = File(dir, "${base}_$counter.$ext")
            counter++
        }
        return candidate
    }
}
