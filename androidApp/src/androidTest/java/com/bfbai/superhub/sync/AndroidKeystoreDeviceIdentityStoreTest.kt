package com.bfbai.superhub.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidKeystoreDeviceIdentityStoreTest {
    @Test
    fun createsNonExportableInstallationIdentityAndReloadsSamePublicIdentity() {
        val alias = "hubsync.test.identity.${System.nanoTime()}"
        try {
            val store = AndroidKeystoreDeviceIdentityStore(alias)
            val first = store.loadOrCreate()
            assertNotNull(first)
            first!!

            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val privateKey = keyStore.getKey(alias, null)
            assertNotNull(privateKey)
            // Android Keystore private-key handles must not expose encoded key material.
            assertTrue(privateKey.encoded == null)

            val second = store.loadOrCreate()
            assertNotNull(second)
            second!!
            assertTrue(first.deviceId == second.deviceId)
            assertTrue(first.fingerprint == second.fingerprint)
            assertArrayEquals(first.publicKeyEncoded, second.publicKeyEncoded)

            val peer = KeyPairGenerator.getInstance("EC").run {
                initialize(ECGenParameterSpec("secp256r1"))
                generateKeyPair()
            }
            val peerFingerprint = DeviceIdentityProtocol.fingerprint(peer.public.encoded)!!
            val proof = DeviceIdentityProof(
                sessionId = "android-test-session-001",
                challenge = ByteArray(32) { (it + 3).toByte() },
                signerDeviceId = first.deviceId,
                signerFingerprint = first.fingerprint,
                peerDeviceId = DeviceIdentityProtocol.deviceIdForFingerprint(peerFingerprint)!!,
                peerFingerprint = peerFingerprint
            )
            val signature = first.sign(proof)
            assertNotNull(signature)
            assertTrue(
                DeviceIdentityProtocol.verify(proof, first.publicKeyEncoded, signature!!)
            )
        } finally {
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                if (containsAlias(alias)) deleteEntry(alias)
            }
        }
    }
}
