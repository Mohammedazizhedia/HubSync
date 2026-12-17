package com.bfbai.superhub.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AtomicPairingStateRepositoryTest {
    @Test
    fun legacyRosterMigratesOnFirstMutationAndPendingPromotesAtomically() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val suffix = System.nanoTime().toString()
        val fileName = "hubsync_atomic_state_migration_$suffix.bin"
        val alias = "hubsync.test.atomic.migration.$suffix"
        val file = File(context.noBackupFilesDir, fileName)
        try {
            val oldPeer = newPeer(approvedAt = 1_800_000_000_001L)
            writeLegacyHstrust1(file, alias, oldPeer)
            assertTrue(file.readBytes().copyOfRange(0, 8).contentEquals("HSTRUST1".toByteArray()))

            val repository = AtomicPairingStateRepository(context, alias, fileName)
            assertEquals(oldPeer.deviceId, repository.listTrusted()!!.single().deviceId)
            val session = "0123456789abcdef0123456789abcdef"
            assertTrue(repository.saveInitiatorPending(session, "HUBSYNC2:INV", "HUBSYNC2:RES", "HUBSYNC2:CONF"))
            assertTrue(file.readBytes().copyOfRange(0, 8).contentEquals("HSTRUST2".toByteArray()))

            val reloaded = AtomicPairingStateRepository(context, alias, fileName)
            val pending = reloaded.loadInitiatorPending(session)
            assertNotNull(pending)
            assertEquals("HUBSYNC2:INV", pending!!.invitationCode)
            assertEquals(1, reloaded.listTrusted()!!.size)

            val newPeer = newPeer(approvedAt = 1_800_000_000_002L)
            val ack = "HUBSYNC3-ACK:durable-exact-ack"
            assertTrue(reloaded.promoteInitiatorAfterAck(session, newPeer, ack))
            assertTrue(reloaded.isTrusted(newPeer.deviceId, newPeer.fingerprint))
            assertNull(reloaded.loadInitiatorPending(session))
            assertEquals(2, reloaded.listTrusted()!!.size)
            assertTrue(reloaded.promoteInitiatorAfterAck(session, newPeer, ack))
        } finally {
            cleanup(context, file, alias)
        }
    }

    @Test
    fun responderPeerAndExactAckAreCommittedTogetherAndRetriesAreIdempotent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val suffix = System.nanoTime().toString()
        val fileName = "hubsync_atomic_state_ack_$suffix.bin"
        val alias = "hubsync.test.atomic.ack.$suffix"
        val file = File(context.noBackupFilesDir, fileName)
        try {
            val repository = AtomicPairingStateRepository(context, alias, fileName)
            val peer = newPeer(approvedAt = 1_800_000_000_003L)
            val session = "abcdef0123456789abcdef0123456789"
            val exactAck = "HUBSYNC3-ACK:exact-retry-payload"
            assertFalse(repository.approveResponderAndStoreAck("fedcba9876543210fedcba9876543210", peer, exactAck))
            assertTrue(repository.saveResponderPending(session, "HUBSYNC2:INV", "HUBSYNC2:RES"))
            assertTrue(repository.updatePendingConfirmation(session, "HUBSYNC2:CONF"))
            assertTrue(repository.approveResponderAndStoreAck(session, peer, exactAck))
            assertTrue(repository.isTrusted(peer.deviceId, peer.fingerprint))
            assertEquals(exactAck, AtomicPairingStateRepository(context, alias, fileName).loadResponderAck(session))
            assertTrue(repository.approveResponderAndStoreAck(session, peer, exactAck))
            assertFalse(repository.approveResponderAndStoreAck(session, peer, "HUBSYNC3-ACK:changed"))
            assertEquals(1, repository.listTrusted()!!.size)
        } finally {
            cleanup(context, file, alias)
        }
    }

    private fun writeLegacyHstrust1(file: File, alias: String, peer: TrustedDeviceRecord) {
        val key = KeyGenerator.getInstance("HmacSHA256", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setKeySize(256).setDigests(KeyProperties.DIGEST_SHA256).build())
        }.generateKey()
        val payload = java.io.ByteArrayOutputStream().use { buffer ->
            java.io.DataOutputStream(buffer).use { out ->
                out.writeInt(1); out.writeInt(1); out.writeUTF(peer.deviceId); out.writeUTF(peer.fingerprint)
                out.writeInt(peer.publicKeyEncoded.size); out.write(peer.publicKeyEncoded); out.writeLong(peer.approvedAtMillis)
            }; buffer.toByteArray()
        }
        val mac = Mac.getInstance("HmacSHA256").run { init(key); doFinal(payload) }
        java.io.DataOutputStream(file.outputStream()).use { out ->
            out.write("HSTRUST1".toByteArray(Charsets.US_ASCII)); out.writeInt(payload.size)
            out.write(payload); out.writeInt(mac.size); out.write(mac)
        }
        payload.fill(0); mac.fill(0)
    }

    private fun newPeer(approvedAt: Long): TrustedDeviceRecord {
        val pair = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }
        val publicKey = pair.public.encoded
        val fingerprint = DeviceIdentityProtocol.fingerprint(publicKey)!!
        return TrustedDeviceRecord(
            DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint)!!,
            fingerprint,
            publicKey,
            approvedAt
        )
    }

    private fun cleanup(context: android.content.Context, file: File, alias: String) {
        file.delete()
        File(file.path + ".bak").delete()
        File(file.path + ".new").delete()
        java.security.KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            if (containsAlias(alias)) deleteEntry(alias)
        }
    }
}
