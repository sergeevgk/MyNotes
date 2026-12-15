package com.example.mynotes.data.export

import com.example.mynotes.domain.repository.HistoricalImportPort
import com.example.mynotes.domain.repository.PickedFile
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * Reads a user-picked import document as UTF-8 text (story 5.1) and adapts it
 * to the [HistoricalImportPort] seam (AD-1).
 *
 * The ViewModel never holds a `Context` or a `Uri` (project rule): the Fragment
 * wraps the picked SAF `Uri` in a [PickedFile] at the launcher callback and the
 * `DataPortabilityViewModel` drives this reader on `Dispatchers.IO` (AD-2).
 */
class HistoricalImportFileReader : HistoricalImportPort {

    /**
     * Opens [source] through the SAF resolver, enforces a safety size guard
     * (accidentally picked binary files must not OOM the process), reads UTF-8
     * text and always closes the stream. Throws on any I/O failure — the caller
     * maps it to `HistoricalImportError.IoError`.
     */
    override fun readUtf8(source: PickedFile): String {
        source.open().use { input ->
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
