package org.forescoop.ventus.wear

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import org.forescoop.ventus.data.WearAccountContract
import org.forescoop.ventus.data.local.SecureCredentialStore

data class WearAccountInfo(val username: String, val isPro: Boolean)

object WearAccount {
    private const val PREFS = "wear_account"
    private const val KEY_USERNAME = "username"
    private const val KEY_PRO = "pro"

    private val _account = MutableStateFlow<WearAccountInfo?>(null)
    val account: StateFlow<WearAccountInfo?> = _account.asStateFlow()

    fun load(context: Context): WearAccountInfo? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val info = prefs.getString(KEY_USERNAME, null)?.let { WearAccountInfo(it, prefs.getBoolean(KEY_PRO, false)) }
        _account.value = info
        return info
    }

    fun credentials(context: Context): Pair<String, String>? {
        val username = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_USERNAME, null) ?: return null
        val password = SecureCredentialStore(context).getPassword(username) ?: return null
        return username to password
    }

    @Synchronized
    fun apply(context: Context, data: DataMap?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val store = SecureCredentialStore(context)
        val previous = prefs.getString(KEY_USERNAME, null)
        val username = data?.getString(WearAccountContract.KEY_USERNAME)?.takeIf { it.isNotBlank() }
        val password = data?.getString(WearAccountContract.KEY_PASSWORD)?.takeIf { it.isNotEmpty() }
        val pro = data?.getBoolean(WearAccountContract.KEY_PRO, false) ?: false
        if (username == null || password == null) {
            previous?.let { store.removePassword(it) }
            prefs.edit { remove(KEY_USERNAME); remove(KEY_PRO) }
        } else {
            if (previous != null && previous != username) store.removePassword(previous)
            store.savePassword(username, password)
            prefs.edit { putString(KEY_USERNAME, username); putBoolean(KEY_PRO, pro) }
        }
        val info = load(context)
        if (previous != info?.username) {
            WearForecastSource.clear(context)
        }
    }

    suspend fun sync(context: Context) {
        try {
            val uri = Uri.Builder().scheme("wear").path(WearAccountContract.PATH).build()
            val items = Wearable.getDataClient(context).getDataItems(uri).await()
            val data = items.firstOrNull()?.let { DataMapItem.fromDataItem(it).dataMap }
            items.release()
            apply(context, data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            load(context)
        }
    }
}

class WearAccountListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        dataEvents.filter { it.dataItem.uri.path == WearAccountContract.PATH }.forEach { event ->
            if (event.type == DataEvent.TYPE_DELETED) {
                WearAccount.apply(this, null)
            } else {
                WearAccount.apply(this, DataMapItem.fromDataItem(event.dataItem).dataMap)
            }
        }
    }
}
