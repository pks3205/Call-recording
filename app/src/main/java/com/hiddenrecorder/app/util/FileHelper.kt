package com.hiddenrecorder.app.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.hiddenrecorder.app.data.AppSettings
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saves recordings to the user-chosen folder (SAF) or fallback internal folder.
 *
 * Flow: AudioRecorder records to a temp file in cache -> on stop, copy to target.
 * This avoids MediaRecorder + SAF FileDescriptor issues on different OEMs.
 */
object FileHelper {

    data class RecordingInfo(
        val name: String,
        val sizeBytes: Long,
        val lastModified: Long,
        val uri: Uri? = null,      // SAF uri if in custom folder
        val file: File? = null     // File if in internal folder
    )

    fun internalRecordingsDir(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "Recordings")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun tempFile(context: Context, number: String?, direction: String): File {
        val dir = File(context.cacheDir, "recordings")
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeNumber = (number ?: "unknown").filter { it.isDigit() || it == '+' }.ifEmpty { "unknown" }
        return File(dir, "${stamp}_${safeNumber}_${direction}.m4a")
    }

    fun fileNameFor(number: String?, direction: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeNumber = (number ?: "unknown").filter { it.isDigit() || it == '+' }.ifEmpty { "unknown" }
        return "${stamp}_${safeNumber}_${direction}.m4a"
    }

    /**
     * Copy temp recording to user-chosen folder (if set) else internal folder.
     * Returns display name of saved file.
     */
    fun saveToTarget(context: Context, temp: File, number: String?, direction: String): String {
        val settings = AppSettings(context)
        val folderUri = settings.folderUri
        val name = fileNameFor(number, direction)

        if (folderUri != null) {
            try {
                val dir = DocumentFile.fromTreeUri(context, folderUri)
                if (dir != null && dir.isDirectory) {
                    // Delete existing with same name (shouldn't happen due to timestamp)
                    dir.findFile(name)?.delete()
                    val created = dir.createFile("audio/mpeg", name)
                    if (created != null) {
                        context.contentResolver.openOutputStream(created.uri)?.use { out: OutputStream ->
                            FileInputStream(temp).use { input ->
                                input.copyTo(out)
                            }
                        }
                        return name
                    }
                }
            } catch (e: Exception) {
                // Fall through to internal folder
            }
        }

        // Fallback: internal recordings folder
        val dest = File(internalRecordingsDir(context), name)
        try {
            temp.copyTo(dest, overwrite = true)
        } catch (e: Exception) {
            // If copy fails, keep temp file
        }
        return name
    }

    fun listRecordings(context: Context): List<RecordingInfo> {
        val result = mutableListOf<RecordingInfo>()
        val settings = AppSettings(context)

        // Internal folder
        try {
            internalRecordingsDir(context).listFiles()?.forEach { f ->
                if (f.isFile && f.extension.equals("m4a", true)) {
                    result.add(
                        RecordingInfo(
                            name = f.name,
                            sizeBytes = f.length(),
                            lastModified = f.lastModified(),
                            file = f
                        )
                    )
                }
            }
        } catch (e: Exception) {
        }

        // Custom SAF folder
        val folderUri = settings.folderUri
        if (folderUri != null) {
            try {
                val dir = DocumentFile.fromTreeUri(context, folderUri)
                dir?.listFiles()?.forEach { doc ->
                    if (doc.isFile && doc.name?.endsWith(".m4a", true) == true) {
                        result.add(
                            RecordingInfo(
                                name = doc.name ?: "recording.m4a",
                                sizeBytes = doc.length(),
                                lastModified = doc.lastModified(),
                                uri = doc.uri
                            )
                        )
                    }
                }
            } catch (e: Exception) {
            }
        }

        return result.sortedByDescending { it.lastModified }
    }

    fun deleteRecording(context: Context, info: RecordingInfo): Boolean {
        return try {
            when {
                info.uri != null -> DocumentFile.fromSingleUri(context, info.uri)?.delete() == true
                info.file != null -> info.file.delete()
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }

    /** Human-readable folder label for UI. */
    fun folderLabel(context: Context): String {
        val uri = AppSettings(context).folderUri ?: return "App folder (internal)"
        return try {
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val parts = docId.split(":")
            parts.lastOrNull()?.substringAfterLast("/") ?: uri.toString()
        } catch (e: Exception) {
            uri.toString()
        }
    }
}
