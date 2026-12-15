package com.example.mynotes.data.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.mynotes.domain.repository.LogExportPort
import com.example.mynotes.domain.repository.OutputFile
import java.io.File

/**
 * Writes an export file to disk and adapts it to the [LogExportPort] seam
 * (AD-1).
 *
 * Lives in the data layer because it needs a [Context]; the ViewModel never
 * holds one — the `DataPortabilityViewModel` drives this writer (AD-1, project
 * rule). Building the `content://` share `Uri` stays off the port: the Fragment
 * calls [contentUriFor] (or `FileProvider` with
 * [LogExportPort.FILE_PROVIDER_AUTHORITY]) directly.
 *
 * The exported file lives in the app cache directory, so it is excluded from
 * cloud backup by default. No storage permission is required for either the
 * Sharesheet (FileProvider grant) or the document picker (SAF grant).
 */
class LogExportFileWriter(
    private val context: Context
) : LogExportPort {

    /**
     * Writes [content] as UTF-8 into `cacheDir/exports/` and returns the file.
     * The directory is created when it does not exist yet.
     */
    override fun writeToCache(fileName: String, content: String): File {
        val directory = File(context.cacheDir, EXPORTS_DIR)
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Could not create export directory")
        }
        val file = File(directory, fileName)
        file.writeBytes(content.toByteArray(Charsets.UTF_8))
        return file
    }

    /**
     * Exposes [file] as a `content://` URI through the app's [FileProvider].
     * Never returns a `file://` URI — that would throw `FileUriExposedException`
     * on API 24+. Deliberately not part of [LogExportPort]: `Uri` is an Android
     * type and must not cross into `domain/`.
     */
    fun contentUriFor(file: File): Uri =
        FileProvider.getUriForFile(context, LogExportPort.FILE_PROVIDER_AUTHORITY, file)

    /**
     * Writes [content] as UTF-8 into a user-picked destination document.
     * The [OutputFile] is opened here — exactly where the old
     * `contentResolver.openOutputStream(uri, "wt")` call used to be — with mode
     * `"wt"` semantics (existing file content is truncated when overwriting).
     * Throws on failure — the caller reports it.
     */
    override fun writeToUri(destination: OutputFile, content: String) {
        destination.open().use { output ->
            output.write(content.toByteArray(Charsets.UTF_8))
            output.flush()
        }
    }

    companion object {
        private const val EXPORTS_DIR = "exports"
    }
}
