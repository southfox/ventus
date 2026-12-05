package org.forescoop.ventus.data.remote

import android.content.Context
import androidx.core.content.edit
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.forescoop.ventus.data.model.WindguruFineTune

object RemoteConfigSync {
    const val KEY_FINE_TUNE = "windguru_fine_tune"
    private const val PREFS = "remote_settings"
    private const val KEY_VALUES = "values"

    fun start(context: Context) {
        val appContext = context.applicationContext
        val cached = RemoteSettings.parse(storedValues(appContext))
        RemoteSettings.current = cached
        RemoteSettings.publish(cached)
        val app = runCatching {
            FirebaseApp.getApps(appContext).firstOrNull() ?: FirebaseApp.initializeApp(appContext)
        }.getOrNull() ?: return
        val config = runCatching { FirebaseRemoteConfig.getInstance(app) }.getOrNull() ?: return
        config.fetchAndActivate().addOnCompleteListener {
            val fineTune = config.getString(KEY_FINE_TUNE)
            if (fineTune.isNotBlank()) WindguruFineTune.applyRemote(appContext, fineTune)
            val values = RemoteSettings.KEYS.associateWith { config.getString(it) }.filterValues { it.isNotBlank() }
            store(appContext, values)
            RemoteSettings.publish(RemoteSettings.current.withImmediateValues(RemoteSettings.parse(values)))
        }
    }

    private fun storedValues(context: Context): Map<String, String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_VALUES, null) ?: return emptyMap()
        return runCatching {
            Gson().fromJson<Map<String, String>>(raw, object : TypeToken<Map<String, String>>() {}.type)
        }.getOrNull().orEmpty()
    }

    private fun store(context: Context, values: Map<String, String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_VALUES, Gson().toJson(values)) }
    }
}
