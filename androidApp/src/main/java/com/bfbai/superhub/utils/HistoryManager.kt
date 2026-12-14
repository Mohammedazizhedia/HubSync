// Built with BFB.AI
package com.bfbai.superhub.utils

import android.content.Context
import android.util.AtomicFile
import com.bfbai.superhub.service.ShelfItem
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream

class HistoryManager(context: Context) {

    private val dir: File = context.applicationContext.filesDir
    private val file: File = File(dir, FILE_NAME)
    private val atomicFile = AtomicFile(file)
    private val gson = Gson()

    companion object {
        private const val FILE_NAME = "hubsync_history.json"
        private const val CORRUPT_NAME = "hubsync_history.corrupt.json"

        // One lock protects all instances that address the same history file.
        private val lock = Mutex()
    }

    /**
     * Writes a complete snapshot atomically.
     * Returns false on failure instead of silently acknowledging an unsaved history.
     */
    suspend fun saveHistory(items: List<ShelfItem>, tombstones: Set<String> = emptySet()): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            var output: FileOutputStream? = null
            try {
                output = atomicFile.startWrite()
                val snapshot = HistoryFileSnapshot(items = items, tombstones = tombstones)
                output.write(gson.toJson(snapshot).toByteArray(Charsets.UTF_8))
                atomicFile.finishWrite(output)
                true
            } catch (e: CancellationException) {
                try {
                    output?.let { atomicFile.failWrite(it) }
                } catch (_: Exception) {
                }
                throw e
            } catch (e: Exception) {
                try {
                    output?.let { atomicFile.failWrite(it) }
                } catch (_: Exception) {
                }
                e.printStackTrace()
                false
            }
        }
    }

    suspend fun loadSnapshot(): HistoryFileSnapshot = withContext(Dispatchers.IO) {
        lock.withLock {
            val backup = File(file.path + ".bak")
            if (!file.exists() && !backup.exists()) {
                HistoryFileSnapshot()
            } else {
                try {
                    val json = atomicFile.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val root = JsonParser.parseString(json)
                    if (root.isJsonArray) {
                        // V1 and earlier stored a bare ShelfItem array. Preserve it as local-only
                        // legacy data until the user explicitly reviews a backfill candidate.
                        val type = object : TypeToken<List<ShelfItem>>() {}.type
                        HistoryFileSnapshot(items = gson.fromJson<List<ShelfItem>>(root, type) ?: emptyList())
                    } else if (root.isJsonObject) {
                        gson.fromJson(root, HistoryFileSnapshot::class.java) ?: HistoryFileSnapshot()
                    } else {
                        HistoryFileSnapshot()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: FileNotFoundException) {
                    HistoryFileSnapshot()
                } catch (e: Exception) {
                    e.printStackTrace()
                    // Keep a copy of malformed data before a later successful save replaces it.
                    try {
                        if (file.exists()) file.copyTo(File(dir, CORRUPT_NAME), overwrite = true)
                    } catch (_: Exception) {
                    }
                    HistoryFileSnapshot()
                }
            }
        }
    }

    /** Backward-compatible read API. */
    suspend fun loadHistory(): List<ShelfItem> = loadSnapshot().items

    suspend fun clearHistory() {
        withContext(Dispatchers.IO) {
            lock.withLock {
                try {
                    atomicFile.delete()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
