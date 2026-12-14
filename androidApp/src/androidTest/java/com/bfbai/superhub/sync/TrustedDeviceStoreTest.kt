package com.bfbai.superhub.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrustedDeviceStoreTest {
    @Test
    fun approvedPeersPersistAndCanBeRevoked() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val suffix = System.nanoTime().toString()
        val fileName = "hubsync_test_roster_$suffix.bin"
        val file = java.io.File(context.noBackupFilesDir, fileName)
        val alias = "hubsync.test.roster.$suffix"
        try {
            val store = TrustedDeviceStore(context, alias, fileName)
            assertTrue(store.listTrusted()?.isEmpty() == true)

            val keyPair = KeyPairGenerator.getInstance("EC").run {
                initialize(ECGenParameterSpec("secp256r1"))
                generateKeyPair()
            }
            val encoded = keyPair.public.encoded
            val fingerprint = DeviceIdentityProtocol.fingerprint(encoded)!!
            val deviceId = DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint)!!
            val record = TrustedDeviceRecord(deviceId, fingerprint, encoded, 1_800_000_000_000L)

            assertTrue(store.approvePeer(record))
            assertTrue(store.isTrusted(deviceId, fingerprint))
            assertTrue(store.listTrusted()?.size == 1)

            val reloaded = TrustedDeviceStore(context, alias, fileName)
            assertTrue(reloaded.isTrusted(deviceId, fingerprint))

            val originalEnvelope = file.readBytes()
            val corruptedEnvelope = originalEnvelope.copyOf()
            corruptedEnvelope[corruptedEnvelope.lastIndex / 2] =
                (corruptedEnvelope[corruptedEnvelope.lastIndex / 2].toInt() xor 0x01).toByte()
            file.writeBytes(corruptedEnvelope)
            assertTrue(reloaded.listTrusted() == null)
            assertFalse(reloaded.approvePeer(record))
            file.writeBytes(originalEnvelope)
            originalEnvelope.fill(0)
            corruptedEnvelope.fill(0)
            assertTrue(reloaded.isTrusted(deviceId, fingerprint))

            assertFalse(
                reloaded.approvePeer(
                    record.copy(fingerprint = "0".repeat(64))
                )
            )
            assertTrue(reloaded.revokePeer(deviceId))
            assertFalse(reloaded.isTrusted(deviceId, fingerprint))
            assertTrue(reloaded.listTrusted()?.isEmpty() == true)

            java.security.KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                deleteEntry(alias)
            }
            // A missing integrity key must not cause the persisted roster to be trusted or recreated.
            assertTrue(reloaded.listTrusted() == null)
            assertFalse(reloaded.approvePeer(record))
        } finally {
            file.delete()
            java.io.File(file.path + ".bak").delete()
            java.io.File(file.path + ".new").delete()
            java.security.KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                if (containsAlias(alias)) deleteEntry(alias)
            }
        }
    }
    @Test
    fun approvalPersistsValidatedSnapshotNotCallerMutableKeyArray() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val suffix = System.nanoTime().toString()
        val fileName = "hubsync_test_roster_snapshot_$suffix.bin"
        val file = java.io.File(context.noBackupFilesDir, fileName)
        val alias = "hubsync.test.roster.snapshot.$suffix"
        try {
            val store = TrustedDeviceStore(context, alias, fileName)
            val pair = KeyPairGenerator.getInstance("EC").run {
                initialize(ECGenParameterSpec("secp256r1"))
                generateKeyPair()
            }
            val encoded = pair.public.encoded
            val fingerprint = DeviceIdentityProtocol.fingerprint(encoded)!!
            val deviceId = DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint)!!
            val record = TrustedDeviceRecord(deviceId, fingerprint, encoded, 1_800_000_000_000L)

            assertTrue(store.approvePeer(record))
            encoded.fill(0)

            val stored = store.listTrusted()?.singleOrNull()
            assertNotNull(stored)
            assertTrue(stored!!.publicKeyEncoded.contentEquals(pair.public.encoded))
            assertTrue(store.isTrusted(deviceId, fingerprint))
        } finally {
            file.delete()
            java.io.File(file.path + ".bak").delete()
            java.io.File(file.path + ".new").delete()
            java.security.KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                if (containsAlias(alias)) deleteEntry(alias)
            }
        }
    }

    @Test
    fun concurrentStoreInstancesDoNotLoseApprovedPeers() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val suffix = System.nanoTime().toString()
        val fileName = "hubsync_test_roster_concurrent_$suffix.bin"
        val file = java.io.File(context.noBackupFilesDir, fileName)
        val alias = "hubsync.test.roster.concurrent.$suffix"
        try {
            val first = TrustedDeviceStore(context, alias, fileName)
            val second = TrustedDeviceStore(context, alias, fileName)
            val records = (0 until 16).map {
                val pair = KeyPairGenerator.getInstance("EC").run {
                    initialize(ECGenParameterSpec("secp256r1"))
                    generateKeyPair()
                }
                val encoded = pair.public.encoded
                val fingerprint = DeviceIdentityProtocol.fingerprint(encoded)!!
                TrustedDeviceRecord(
                    DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint)!!,
                    fingerprint,
                    encoded,
                    1_800_000_000_000L + it
                )
            }
            val gate = java.util.concurrent.CountDownLatch(1)
            val results = java.util.Collections.synchronizedList(mutableListOf<Boolean>())
            val workers = records.mapIndexed { index, record ->
                Thread {
                    gate.await()
                    val store = if (index % 2 == 0) first else second
                    results.add(store.approvePeer(record))
                }.apply { start() }
            }
            gate.countDown()
            workers.forEach { it.join() }

            assertTrue(results.all { it })
            assertTrue(first.listTrusted()?.map { it.deviceId }?.toSet() == records.map { it.deviceId }.toSet())
        } finally {
            file.delete()
            java.io.File(file.path + ".bak").delete()
            java.io.File(file.path + ".new").delete()
            java.security.KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                if (containsAlias(alias)) deleteEntry(alias)
            }
        }
    }

}
