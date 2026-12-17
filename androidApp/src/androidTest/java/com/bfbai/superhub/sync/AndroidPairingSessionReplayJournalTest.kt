package com.bfbai.superhub.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidPairingSessionReplayJournalTest {
    private data class Fixture(
        val journal: AndroidPairingSessionReplayJournal,
        val file: File,
        val alias: String
    )

    private fun fixture(): Fixture {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val suffix = System.nanoTime().toString()
        val fileName = "hubsync_test_replay_$suffix.bin"
        return Fixture(
            AndroidPairingSessionReplayJournal(
                context = context,
                macAlias = "hubsync.test.replay.$suffix",
                fileName = fileName
            ),
            File(context.noBackupFilesDir, fileName),
            "hubsync.test.replay.$suffix"
        )
    }

    private fun cleanup(fixture: Fixture) {
        fixture.file.delete()
        File(fixture.file.path + ".bak").delete()
        File(fixture.file.path + ".new").delete()
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            if (containsAlias(fixture.alias)) deleteEntry(fixture.alias)
        }
    }

    @Test
    fun sessionIdsPersistAcrossJournalInstancesAndDuplicatesAreRejected() {
        val fixture = fixture()
        try {
            val sessionId = "0123456789abcdef0123456789abcdef"
            assertEquals(emptySet<String>(), fixture.journal.loadSeenSessionIds())
            assertTrue(fixture.journal.recordSeenSessionId(sessionId))
            assertFalse(fixture.journal.recordSeenSessionId(sessionId))

            val reloaded = AndroidPairingSessionReplayJournal(
                InstrumentationRegistry.getInstrumentation().targetContext,
                fixture.alias,
                fixture.file.name
            )
            assertEquals(setOf(sessionId), reloaded.loadSeenSessionIds())
            assertFalse(reloaded.recordSeenSessionId(sessionId))
        } finally {
            cleanup(fixture)
        }
    }

    @Test
    fun corruptedJournalFailsClosedAndCannotBeOverwritten() {
        val fixture = fixture()
        try {
            assertTrue(fixture.journal.recordSeenSessionId("11111111111111111111111111111111"))
            val bytes = fixture.file.readBytes()
            bytes[bytes.lastIndex / 2] = (bytes[bytes.lastIndex / 2].toInt() xor 0x01).toByte()
            fixture.file.writeBytes(bytes)
            bytes.fill(0)

            assertNull(fixture.journal.loadSeenSessionIds())
            assertFalse(fixture.journal.recordSeenSessionId("22222222222222222222222222222222"))
        } finally {
            cleanup(fixture)
        }
    }

    @Test
    fun missingKeystoreIntegrityKeyDoesNotRecreateJournalTrust() {
        val fixture = fixture()
        try {
            assertTrue(fixture.journal.recordSeenSessionId("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"))
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                deleteEntry(fixture.alias)
            }
            assertNull(fixture.journal.loadSeenSessionIds())
            assertFalse(fixture.journal.recordSeenSessionId("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"))
        } finally {
            cleanup(fixture)
        }
    }

    @Test
    fun journalRejectsMalformedSessionIds() {
        val fixture = fixture()
        try {
            assertFalse(fixture.journal.recordSeenSessionId("not-a-session"))
            assertEquals(emptySet<String>(), fixture.journal.loadSeenSessionIds())
        } finally {
            cleanup(fixture)
        }
    }
    @Test
    fun journalFailsClosedAtCapacityWithoutEvictingPreviouslySeenIds() {
        val fixture = fixture()
        try {
            val ids = (0 until 257).map { index -> "%032x".format(index) }
            ids.take(256).forEach { assertTrue(fixture.journal.recordSeenSessionId(it)) }
            assertFalse(fixture.journal.recordSeenSessionId(ids.last()))

            val restored = fixture.journal.loadSeenSessionIds()
            assertEquals(256, restored?.size)
            assertTrue(ids.first() in restored.orEmpty())
            assertTrue(ids[255] in restored.orEmpty())
            assertFalse(fixture.journal.recordSeenSessionId(ids.first()))
            assertFalse(fixture.journal.recordSeenSessionId(ids.last()))
        } finally {
            cleanup(fixture)
        }
    }

    @Test
    fun concurrentJournalInstancesDoNotLoseReservedSessionIds() {
        val fixture = fixture()
        try {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val second = AndroidPairingSessionReplayJournal(
                context, fixture.alias, fixture.file.name
            )
            val ids = (0 until 32).map { index -> "%032x".format(index + 1000) }
            val gate = java.util.concurrent.CountDownLatch(1)
            val results = java.util.Collections.synchronizedList(mutableListOf<Boolean>())
            val workers = ids.mapIndexed { index, id ->
                Thread {
                    gate.await()
                    val journal = if (index % 2 == 0) fixture.journal else second
                    results.add(journal.recordSeenSessionId(id))
                }.apply { start() }
            }
            gate.countDown()
            workers.forEach { it.join() }

            assertEquals(32, results.count { it })
            assertEquals(ids.toSet(), fixture.journal.loadSeenSessionIds())
        } finally {
            cleanup(fixture)
        }
    }

}
