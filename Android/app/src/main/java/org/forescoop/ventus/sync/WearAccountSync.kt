package org.forescoop.ventus.sync

import android.net.Uri
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.data.WearAccountContract
import org.forescoop.ventus.data.local.PreferenceStore

object WearAccountSync {
    fun start(application: VentusApplication) {
        val prefs = PreferenceStore(application)
        MainScope().launch {
            combine(prefs.getString("active_username"), prefs.getString("is_pro")) { username, pro ->
                username.orEmpty() to (pro == "true")
            }.distinctUntilChanged().collect { (username, pro) ->
                publish(application, username, pro)
            }
        }
    }

    private suspend fun publish(application: VentusApplication, username: String, pro: Boolean) {
        val client = Wearable.getDataClient(application)
        try {
            val password = if (username.isEmpty()) null else application.accountManager.getPassword()()
            if (password == null) {
                val uri = Uri.Builder().scheme("wear").path(WearAccountContract.PATH).build()
                client.deleteDataItems(uri).await()
                return
            }
            val request = PutDataMapRequest.create(WearAccountContract.PATH).apply {
                dataMap.putString(WearAccountContract.KEY_USERNAME, username)
                dataMap.putString(WearAccountContract.KEY_PASSWORD, password)
                dataMap.putBoolean(WearAccountContract.KEY_PRO, pro)
            }.asPutDataRequest().setUrgent()
            client.putDataItem(request).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            application.analytics.recordException(e)
        }
    }
}
