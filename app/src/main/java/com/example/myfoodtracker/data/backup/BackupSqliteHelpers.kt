package com.example.myfoodtracker.data.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

internal object BackupSqliteHelpers {

    fun isIntegrityOk(database: SQLiteDatabase): Boolean =
        try {
            database.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)
            }
        } catch (_: SQLiteException) {
            false
        }

    fun deleteSidecars(databaseFile: File) {
        File(databaseFile.path + "-wal").delete()
        File(databaseFile.path + "-shm").delete()
    }

    fun stagingDirectory(context: Context): File =
        File(context.filesDir, PendingRestoreApplier.STAGING_DIRECTORY_NAME)

    fun discardStagedRestore(context: Context, logTag: String) {
        val stagingDirectory = stagingDirectory(context)
        if (stagingDirectory.exists() && !stagingDirectory.deleteRecursively()) {
            Log.w(logTag, "Could not delete the restore staging directory $stagingDirectory")
        }
    }

    fun copyFileWithSync(source: File, destination: File) {
        FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output ->
                input.copyTo(output)
                output.flush()
                output.fd.sync()
            }
        }
    }
}
