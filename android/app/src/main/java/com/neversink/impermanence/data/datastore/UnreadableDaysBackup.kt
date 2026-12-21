package com.neversink.impermanence.data.datastore

import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Keeps a copy of a days file that couldn't be read, before an empty list replaces it, so nothing is
 * lost silently. The app tells the person and offers to save the copy.
 */
object UnreadableDaysBackup {
    @Volatile var directory: File? = null

    private val _pending = MutableStateFlow<File?>(null)
    /** The kept copy the person hasn't been told about yet, or null. */
    val pending: StateFlow<File?> = _pending.asStateFlow()

    fun keep(bytes: ByteArray) {
        val dir = directory ?: return
        // Propagate IOException. Only CorruptionException authorizes DataStore to replace days.json.
        dir.mkdirs()
        val staging = File.createTempFile("days-unreadable-", ".tmp", dir)
        val file = File(dir, staging.nameWithoutExtension + ".json")
        try {
            staging.outputStream().use {
                it.write(bytes)
                it.fd.sync()
            }
            if (!staging.readBytes().contentEquals(bytes) || !staging.renameTo(file)) {
                throw IOException("Could not verify recovery copy")
            }
            _pending.value = file
        } finally {
            staging.delete()
        }
    }

    fun latest(): File? = directory?.listFiles()
        ?.filter { it.name.startsWith("days-unreadable-") && it.extension == "json" }
        ?.maxByOrNull { it.lastModified() }

    fun exported(file: File) {
        // Retain the private backup, but retire its Settings action after a successful export.
        file.renameTo(File(file.parentFile, file.nameWithoutExtension + ".saved"))
        if (_pending.value == file) dismiss()
    }

    fun dismiss() {
        _pending.value = null
    }
}
