package com.example.data

import android.util.Log
import java.io.File
import java.io.IOException

/**
 * Writes UTF-8 files atomically using a sibling temporary file to avoid corrupting
 * saved automation profiles or history on sudden process termination.
 */
class AtomicFileStore(private val file: File) {

    @Synchronized
    fun readTextOrNull(): String? {
        if (!file.exists()) return null
        return try {
            file.readText(Charsets.UTF_8)
        } catch (e: IOException) {
            Log.e(TAG, "Failed to read ${file.name}", e)
            null
        }
    }

    @Synchronized
    fun writeText(content: String) {
        try {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(content, Charsets.UTF_8)
            if (file.exists() && !file.delete()) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            } else if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write ${file.name}", e)
        }
    }

    @Synchronized
    fun delete() {
        if (file.exists()) {
            file.delete()
        }
    }

    companion object {
        private const val TAG = "AtomicFileStore"
    }
}
