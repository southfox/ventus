package org.forescoop.ventus.wear

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.wearable.DataMap
import org.forescoop.ventus.data.WearAccountContract
import org.forescoop.ventus.data.local.SecureCredentialStore
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WearAccountTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun account(username: String, password: String, pro: Boolean) = DataMap().apply {
        putString(WearAccountContract.KEY_USERNAME, username)
        putString(WearAccountContract.KEY_PASSWORD, password)
        putBoolean(WearAccountContract.KEY_PRO, pro)
    }

    @Before
    fun selectBariloche() {
        WearStore(context).selectedId = "64141"
    }

    @After
    fun tearDown() = WearAccount.apply(context, null)

    @Test
    fun aResponseForAPreviouslySelectedSpotIsNeverSavedOrReturned() {
        WearAccount.apply(context, account("rider", "pw", pro = true))
        val selected = WearSnapshot("64141", "Bariloche", System.currentTimeMillis(), emptyList(), account = "rider")
        WearForecastSource.save(context, selected)
        WearStore(context).selectedId = "43"
        val late = selected.copy(spotName = "Old")
        assertFalse(WearForecastSource.isCurrent(context, late))
        WearForecastSource.save(context, late)
        assertNull(WearForecastSource.selectedSnapshot(context))
        WearStore(context).selectedId = "64141"
        assertEquals("Bariloche", WearForecastSource.selectedSnapshot(context)?.spotName)
    }

    @Test
    fun storesTheAccountEncryptedAndExposesIt() {
        WearAccount.apply(context, account("rider", "secret-1", pro = true))
        assertEquals("rider" to "secret-1", WearAccount.credentials(context))
        assertEquals(WearAccountInfo("rider", true), WearAccount.account.value)
        val raw = context.getSharedPreferences("wear_account", 0).all.values.joinToString() +
            context.getSharedPreferences("secure_credentials", 0).all.values.joinToString()
        assertFalse(raw.contains("secret-1"))
    }

    @Test
    fun switchingUsersRemovesThePreviousPasswordAndClearsTheSnapshot() {
        WearAccount.apply(context, account("first", "pw-1", pro = false))
        WearForecastSource.save(context, WearSnapshot("64141", "Bariloche", System.currentTimeMillis(), emptyList(), account = "first"))
        assertEquals("first", WearForecastSource.snapshot(context)?.account)
        WearAccount.apply(context, account("second", "pw-2", pro = true))
        assertNull(SecureCredentialStore(context).getPassword("first"))
        assertEquals("second" to "pw-2", WearAccount.credentials(context))
        assertNull(WearForecastSource.snapshot(context))
    }

    @Test
    fun aResponseFetchedForThePreviousAccountIsNeverSavedOrRead() {
        WearAccount.apply(context, account("first", "pw-1", pro = true))
        val late = WearSnapshot("64141", "Bariloche", System.currentTimeMillis(), emptyList(), account = "first")
        WearAccount.apply(context, account("second", "pw-2", pro = false))
        WearForecastSource.save(context, late)
        assertNull(WearForecastSource.snapshot(context))
        WearAccount.apply(context, null)
        WearForecastSource.save(context, late)
        assertNull(WearForecastSource.snapshot(context))
    }

    @Test
    fun signingOutOnThePhoneSignsTheWatchOut() {
        WearAccount.apply(context, account("rider", "secret-1", pro = true))
        WearAccount.apply(context, null)
        assertNull(WearAccount.credentials(context))
        assertNull(WearAccount.account.value)
        assertNull(SecureCredentialStore(context).getPassword("rider"))
        assertTrue(WearAccount.load(context) == null)
    }
}
