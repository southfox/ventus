package org.forescoop.ventus.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import org.forescoop.ventus.data.model.WindguruFineTune

object RemoteFineTuneSync {
    const val KEY = "windguru_fine_tune"

    fun start(context: Context) {
        val app = runCatching {
            FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(context)
        }.getOrNull() ?: return
        val config = runCatching { FirebaseRemoteConfig.getInstance(app) }.getOrNull() ?: return
        config.fetchAndActivate().addOnCompleteListener {
            val json = config.getString(KEY)
            if (json.isNotBlank()) WindguruFineTune.applyRemote(context.applicationContext, json)
        }
    }
}
