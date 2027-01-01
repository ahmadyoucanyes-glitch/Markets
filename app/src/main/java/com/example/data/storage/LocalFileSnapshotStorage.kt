package com.example.data.storage

import com.example.domain.repository.SnapshotStoragePort
import java.io.File
import java.io.FileOutputStream

/**
 * Atomic file-backed implementation of [SnapshotStoragePort].
 *
 * Writes JSON to a temporary sibling file, flushes & syncs to disk, then replaces the target file.
 * Prevents half-written JSON files if the app is killed mid-save.
 * Requires zero Android storage permissions when pointed at `context.filesDir`.
 */
class LocalFileSnapshotStorage(
    private val directory: File,
) : SnapshotStoragePort {

    init {
        if (!directory.exists()) {
            directory.mkdirs()
        }
    }

    override fun saveJson(key: String, payload: String) {
        if (!directory.exists()) {
            directory.mkdirs()
        }
        val target = fileFor(key)
        val temp = File(directory, "${target.name}.tmp")
        FileOutputStream(temp).use { out ->
            out.write(payload.toByteArray(Charsets.UTF_8))
            out.flush()
            out.fd.sync()
        }
        if (target.exists() && !temp.renameTo(target)) {
            target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } else if (!target.exists()) {
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    override fun loadJson(key: String): String? {
        val target = fileFor(key)
        if (!target.exists() || !target.isFile) return null
        return runCatching { target.readText(Charsets.UTF_8) }.getOrNull()
    }

    override fun clear(key: String) {
        val target = fileFor(key)
        val temp = File(directory, "${target.name}.tmp")
        if (target.exists()) target.delete()
        if (temp.exists()) temp.delete()
    }

    private fun fileFor(key: String): File {
        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(directory, "$safeName.json")
    }
}
