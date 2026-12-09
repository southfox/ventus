package org.forescoop.ventus.sync

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import org.forescoop.ventus.data.local.LegacyCredentials
import org.forescoop.ventus.data.local.PreferenceStore

object LegacyAccountCleanup {
    private const val KEY_DONE = "legacy_account_removed"

    suspend fun run(context: Context) {
        val prefs = PreferenceStore(context)
        if (prefs.getBoolean(KEY_DONE, false).first()) return
        LegacyCredentials.remove(context)
        prefs.remove("active_username")
        prefs.remove("is_pro")
        try {
            Wearable.getDataClient(context).deleteDataItems(Uri.Builder().scheme("wear").path("/windguru_account").build()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
        }
        prefs.saveBoolean(KEY_DONE, true)
    }
}
