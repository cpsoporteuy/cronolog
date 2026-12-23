package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.example.data.model.CronoFormat
import com.example.data.model.RecordingItem
import com.example.data.repository.RecordingRepository
import java.io.File

object ShareAndExportHelper {

    fun resolveShareUri(
        context: Context,
        item: RecordingItem,
        repository: RecordingRepository
    ): Uri? {
        return try {
            if (item.fileUri.startsWith("content://")) {
                item.fileUri.toUri()
            } else {
                val file = File(item.fileUri)
                if (!file.exists()) return null
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
        } catch (_: Exception) {
            // Fallback: copy to cache/exports/ and share via FileProvider
            try {
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val safeName = "cronolog_${item.createdAt}.m4a"
                val dest = File(exportDir, safeName)
                repository.openInputStreamForItem(item)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                } ?: return null
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    dest
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun shareSystem(context: Context, item: RecordingItem, repository: RecordingRepository): Boolean {
        val uri = resolveShareUri(context, item, repository) ?: return false
        val summary = CronoFormat.buildShareSummary(item)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            putExtra(Intent.EXTRA_TEXT, summary)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(item.title, uri)
        }
        val chooser = Intent.createChooser(intent, "Compartir ${item.title}")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        return true
    }

    fun shareToPackage(
        context: Context,
        item: RecordingItem,
        repository: RecordingRepository,
        packageNames: List<String>
    ): Boolean {
        val uri = resolveShareUri(context, item, repository) ?: return false
        val summary = CronoFormat.buildShareSummary(item)
        val pm = context.packageManager

        for (pkg in packageNames) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType
                setPackage(pkg)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, summary)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri(item.title, uri)
            }
            if (intent.resolveActivity(pm) != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            }
        }
        return false
    }

    fun shareByEmail(context: Context, item: RecordingItem, repository: RecordingRepository): Boolean {
        val uri = resolveShareUri(context, item, repository) ?: return false
        val summary = CronoFormat.buildShareSummary(item)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            putExtra(Intent.EXTRA_TEXT, summary)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(item.title, uri)
        }
        return try {
            val chooser = Intent.createChooser(intent, "Enviar por correo")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            shareSystem(context, item, repository)
        }
    }

    fun copySummaryToClipboard(context: Context, item: RecordingItem) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val summary = CronoFormat.buildShareSummary(item)
        clipboard.setPrimaryClip(ClipData.newPlainText(item.title, summary))
    }

    fun readableFolderName(uriString: String?): String {
        if (uriString.isNullOrBlank()) return ""
        return try {
            val uri = uriString.toUri()
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val afterColon = docId.substringAfter(":", docId)
            afterColon.ifBlank { docId }
        } catch (_: Exception) {
            uriString.substringAfterLast("%2F").substringAfterLast("/").ifBlank { "Carpeta seleccionada" }
        }
    }
}
