package org.forescoop.ventus.data.local

import android.content.Context
import java.security.KeyStore

object LegacyCredentials {
    fun remove(context: Context) {
        listOf("secure_credentials", "secure_prefs_fallback", "wear_account").forEach { context.deleteSharedPreferences(it) }
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry("ventus_windguru_credentials") }
    }
}
