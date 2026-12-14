// Built with BFB.AI
package com.bfbai.superhub.utils

import android.content.Context
import android.util.AtomicFile
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class PersonalNote(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = createdAt
)


object PersonalNotesPolicy {
    fun filterAndSort(notes: List<PersonalNote>, query: String): List<PersonalNote> {
        val q = query.trim()
        return notes.asSequence()
            .filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) || it.body.contains(q, ignoreCase = true) }
            .sortedWith(compareByDescending<PersonalNote> { it.modifiedAt }.thenBy { it.id })
            .toList()
    }
}

object PersonalNotesRepository {
    private const val FILE_NAME = "hubsync_personal_notes.json"
    private val lock = Mutex()
    private val gson = Gson()
    private var atomic: AtomicFile? = null
    private val mutableNotes = MutableStateFlow<List<PersonalNote>>(emptyList())
    val notes: StateFlow<List<PersonalNote>> = mutableNotes.asStateFlow()
    private var initialized = false
    @Volatile private var loaded = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            atomic = AtomicFile(File(context.applicationContext.filesDir, FILE_NAME))
            initialized = true
        }
    }

    suspend fun load(): List<PersonalNote> = withContext(Dispatchers.IO) {
        if (loaded) return@withContext mutableNotes.value
        lock.withLock {
            if (loaded) return@withLock mutableNotes.value
            val file = atomic ?: error("PersonalNotesRepository is not initialized")
            val loaded = try {
                val json = file.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
                val type = object : TypeToken<List<PersonalNote>>() {}.type
                val decoded = gson.fromJson<List<PersonalNote>>(json, type) ?: emptyList()
                PersonalNotesPolicy.filterAndSort(decoded.filter { it.id.isNotBlank() }.distinctBy { it.id }, "")
            } catch (e: java.io.FileNotFoundException) {
                emptyList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Preserve malformed input for recovery; never overwrite it during load.
                val source = File(file.baseFile.path)
                if (source.exists()) {
                    runCatching {
                        source.copyTo(File(source.parentFile, "hubsync_personal_notes.corrupt.json"), overwrite = true)
                    }
                }
                emptyList()
            }
            mutableNotes.value = loaded
            this@PersonalNotesRepository.loaded = true
            loaded
        }
    }

    /** Store an explicitly received note as a new local note, never overwriting a same-ID local note. */
    suspend fun addSharedNote(
        title: String, body: String, createdAt: Long, modifiedAt: Long
    ): Boolean {
        if (!loaded) load()
        val safeCreated = createdAt.coerceAtLeast(1L)
        return upsert(
            PersonalNote(
                id = UUID.randomUUID().toString(),
                title = title,
                body = body,
                createdAt = safeCreated,
                modifiedAt = modifiedAt.coerceAtLeast(safeCreated)
            )
        )
    }

    suspend fun upsert(note: PersonalNote): Boolean {
        if (!loaded) load()
        return withContext(Dispatchers.IO) {
        lock.withLock {
            val current = mutableNotes.value
            val existing = current.firstOrNull { it.id == note.id }
            val normalized = note.copy(
                title = note.title.trim(),
                modifiedAt = if (existing == null) note.modifiedAt else maxOf(System.currentTimeMillis(), existing.modifiedAt + 1)
            )
            val next = (current.filterNot { it.id == note.id } + normalized)
                .sortedWith(compareByDescending<PersonalNote> { it.modifiedAt }.thenBy { it.id })
            if (!write(next)) return@withLock false
            mutableNotes.value = next
            true
        }
        }
    }

    suspend fun delete(id: String): PersonalNote? = withContext(Dispatchers.IO) {
        if (!loaded) load()
        lock.withLock {
            val current = mutableNotes.value
            val removed = current.firstOrNull { it.id == id } ?: return@withLock null
            val next = current.filterNot { it.id == id }
            if (!write(next)) return@withLock null
            mutableNotes.value = next
            removed
        }
    }

    suspend fun restore(note: PersonalNote): Boolean = upsert(note)

    private fun write(notes: List<PersonalNote>): Boolean {
        val file = atomic ?: return false
        var output: FileOutputStream? = null
        return try {
            output = file.startWrite()
            output.write(gson.toJson(notes).toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
            true
        } catch (e: CancellationException) {
            output?.let { runCatching { file.failWrite(it) } }
            throw e
        } catch (_: Exception) {
            output?.let { runCatching { file.failWrite(it) } }
            false
        }
    }
}
