package org.forescoop.ventus.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class RedactCredentialsTest {
    @Test
    fun masksUsernameAndPassword() {
        assertEquals(
            "--> GET https://www.windguru.cz/int/jsonapi.php?q=user&username=██&password=██&client=wgapp",
            redactCredentials("--> GET https://www.windguru.cz/int/jsonapi.php?q=user&username=someone&password=s3cr%26t&client=wgapp")
        )
        assertEquals("password=██", redactCredentials("password=abc"))
        assertEquals("q=forecast&id_spot=43", redactCredentials("q=forecast&id_spot=43"))
    }
}
