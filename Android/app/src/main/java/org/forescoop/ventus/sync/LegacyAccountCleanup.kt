package org.forescoop.ventus.sync

import android.content.Context
import android.net.Uri
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import org.forescoop.ventus.data.local.LegacyCredentials
import org.forescoop.ventus.data.local.PreferenceStore

object LegacyAccountCleanup {
    private const val KEY_DONE = "legacy_account_removed"
    private const val KEY_WATCH_DONE = "legacy_watch_account_removed"

    suspend fun run(context: Context) {
        val prefs = PreferenceStore(context)
        if (!prefs.getBoolean(KEY_DONE, false).first()) {
            LegacyCredentials.remove(context)
            prefs.remove("active_username")
            prefs.remove("is_pro")
            prefs.saveBoolean(KEY_DONE, true)
        }
        if (prefs.getBoolean(KEY_WATCH_DONE, false).first()) return
        if (removeWatchCopy(context)) prefs.saveBoolean(KEY_WATCH_DONE, true)
    }

    private suspend fun removeWatchCopy(context: Context): Boolean = try {
        Wearable.getDataClient(context).deleteDataItems(Uri.Builder().scheme("wear").path("/windguru_account").build()).await()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: ApiException) {
        e.statusCode == CommonStatusCodes.API_NOT_CONNECTED
    } catch (e: Exception) {
        false
    }
}
