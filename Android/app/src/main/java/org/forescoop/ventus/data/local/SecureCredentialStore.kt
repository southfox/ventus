//
//  SecureCredentialStore.kt
//  Ventus
//

package org.forescoop.ventus.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.content.Context
import android.content.SharedPreferences

class SecureCredentialStore(context: Context) {
    private val encryptedPreferences: SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val legacyPreferences: SharedPreferences = context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)

    fun savePassword(username: String, password: String) {
        val sealed = runCatching { encrypt(password) }.getOrNull()
        encryptedPreferences.edit {
            if (sealed != null) putString(username, sealed) else remove(username)
        }
        if (sealed != null) legacyPreferences.edit { remove(username) }
    }

    fun getPassword(username: String): String? {
        encryptedPreferences.getString(username, null)?.let { sealed ->
            return runCatching { decrypt(sealed) }.getOrNull()
        }
        val legacy = legacyPreferences.getString(username, null) ?: return null
        savePassword(username, legacy)
        return legacy
    }

    fun removePassword(username: String) {
        encryptedPreferences.edit { remove(username) }
        legacyPreferences.edit { remove(username) }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val sealed = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 0, IV_LENGTH))
        return String(cipher.doFinal(sealed, IV_LENGTH, sealed.size - IV_LENGTH), Charsets.UTF_8)
    }

    companion object {
        const val PREFS = "secure_credentials"
        const val LEGACY_PREFS = "secure_prefs_fallback"
        private const val KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ventus_windguru_credentials"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
    }
}
