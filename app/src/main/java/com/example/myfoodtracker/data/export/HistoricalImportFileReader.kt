package com.example.myfoodtracker.data.export

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * Reads a user-picked import document as UTF-8 text (story 5.1).
 *
 * Lives in the data layer because it needs a [Context]; the ViewModel never
 * holds a `Context` or a `Uri` (project rule) — the Fragment drives this
 * reader on `Dispatchers.IO` (AD-2).
 */
class HistoricalImportFileReader(
    private val context: Context
) {

    /**
     * Opens [uri] through the SAF resolver, enforces a safety size guard
     * (accidentally picked binary files must not OOM the process), reads UTF-8
     * text and always closes the stream. Throws on any I/O failure — the
     * caller catches and maps it to `HistoricalImportError.IoError`.
     */
    fun readUtf8(uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not open the selected document")
        stream.use { input ->
            val output = ByteArrayOutputStream()
            val chunk = ByteArray(READ_CHUNK_BYTES)
            var total = 0
            while (true) {
                val read = input.read(chunk)
                if (read == -1) break
                total += read
                if (total > MAX_IMPORT_BYTES) {
                    throw IllegalArgumentException("Import file exceeds the $MAX_IMPORT_BYTES byte limit")
                }
                output.write(chunk, 0, read)
            }
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            return decoder.decode(ByteBuffer.wrap(output.toByteArray())).toString()
        }
    }

    companion object {
        /** 10 MB guard against OOM on accidentally picked binary files. */
        const val MAX_IMPORT_BYTES = 10 * 1024 * 1024
        private const val READ_CHUNK_BYTES = 8 * 1024
    }
}
