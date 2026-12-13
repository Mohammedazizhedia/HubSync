package com.bfbai.superhub.sync

import android.security.keystore.KeyStoreException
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
        val file = java.io.File(context.noBackupFilesDir, "hubsync_trusted_devices.bin")
        file.delete()
        java.io.File(file.path + ".bak").delete()
        java.io.File(file.path + ".new").delete()
        val alias = "hubsync.test.roster.${System.nanoTime()}"
        try {
            val store = TrustedDeviceStore(context, alias)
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

            val reloaded = TrustedDeviceStore(context, alias)
            assertTrue(reloaded.isTrusted(deviceId, fingerprint))
            assertFalse(
                reloaded.approvePeer(
                    record.copy(fingerprint = "0".repeat(64))
                )
            )
            assertTrue(reloaded.revokePeer(deviceId))
            assertFalse(reloaded.isTrusted(deviceId, fingerprint))
            assertTrue(reloaded.listTrusted()?.isEmpty() == true)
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
