package com.bfbai.superhub.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.security.KeyStore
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

        keyStore.deleteEntry(alias)
    }
}
