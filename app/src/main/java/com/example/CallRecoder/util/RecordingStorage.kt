package com.example.CallRecoder.util

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File

/**
 * Saves call recordings to phone-visible storage: Music/CallRecoder/
 * so file managers, music apps, and backup tools can access them.
 */
object RecordingStorage {
    private const val TAG = "RecordingStorage"
    const val FOLDER_NAME = "CallRecoder"

    /** Writable while recording (app external — no extra permission on modern Android). */
    fun getRecordingWorkDir(context: Context): File {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), FOLDER_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun publicFolderHint(): String = "Music/$FOLDER_NAME"

    fun publicFolderAbsolute(): String {
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        return File(base, FOLDER_NAME).absolutePath
    }

    /**
     * Copy finished recording into shared Music/CallRecoder and return public file path.
     */
    fun publishToSharedStorage(context: Context, source: File): File? {
        if (!source.exists() || source.length() == 0L) return null

        val mime = mimeTypeFor(source)
        val displayName = source.name

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                publishViaMediaStore(context, source, displayName, mime)
            } else {
                publishLegacy(context, source, displayName, mime)
            }
        } catch (e: Exception) {
            Log.e(TAG, "publish failed: ${e.message}", e)
            null
        }
    }

    private fun publishViaMediaStore(
        context: Context,
        source: File,
        displayName: String,
        mime: String
    ): File? {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, mime)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$FOLDER_NAME")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) return null

        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            } ?: return null

            val done = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            context.contentResolver.update(uri, done, null, null)
        } catch (e: Exception) {
            context.contentResolver.delete(uri, null, null)
            throw e
        }

        val publicFile = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "$FOLDER_NAME/$displayName"
        )
        if (publicFile.exists()) return publicFile

        // Fallback: keep work copy path if public path not visible yet
        return source
    }

    private fun publishLegacy(
        context: Context,
        source: File,
        displayName: String,
        mime: String
    ): File {
        val publicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            FOLDER_NAME
        )
        if (!publicDir.exists()) publicDir.mkdirs()
        val dest = File(publicDir, displayName)
        source.copyTo(dest, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mime), null)
        return dest
    }

    fun finalizeRecording(context: Context, sourcePath: String): String {
        val source = File(sourcePath)
        if (!source.exists()) return sourcePath

        val published = publishToSharedStorage(context, source)
        if (published == null) return sourcePath

        if (published.absolutePath != source.absolutePath && source.exists()) {
            source.delete()
        }
        return published.absolutePath
    }

    private fun mimeTypeFor(file: File): String = mimeTypeForExtension(file.extension)

    fun mimeTypeForExtension(extension: String): String {
        return when (extension.lowercase()) {
            "wav" -> "audio/wav"
            "m4a", "mp4" -> "audio/mp4"
            "3gp" -> "audio/3gpp"
            "amr" -> "audio/amr"
            else -> "audio/*"
        }
    }
}
