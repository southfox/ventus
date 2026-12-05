package org.forescoop.ventus.data.local

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecureCredentialStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val username = "credential-store-test"
    private val encrypted get() = context.getSharedPreferences(SecureCredentialStore.PREFS, Context.MODE_PRIVATE)
    private val legacy get() = context.getSharedPreferences(SecureCredentialStore.LEGACY_PREFS, Context.MODE_PRIVATE)

    @After
    fun cleanUp() {
        SecureCredentialStore(context).removePassword(username)
    }

    @Test
    fun legacyPasswordStartingLikeCiphertextIsMigrated() {
        legacy.edit { putString(username, "v1:legacy-password") }
        val store = SecureCredentialStore(context)
        assertEquals("v1:legacy-password", store.getPassword(username))
        assertNull(legacy.getString(username, null))
        assertNotEquals("v1:legacy-password", encrypted.getString(username, null))
        assertEquals("v1:legacy-password", SecureCredentialStore(context).getPassword(username))
    }

    @Test
    fun savedPasswordIsEncryptedAndRemovable() {
        val store = SecureCredentialStore(context)
        store.savePassword(username, "secret")
        assertNotEquals("secret", encrypted.getString(username, null))
        assertEquals("secret", store.getPassword(username))
        store.removePassword(username)
        assertNull(store.getPassword(username))
    }
}
