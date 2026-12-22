package io.github.patrikstar.plaza.core.network

import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import java.net.ConnectException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class NoInternetTest {

    @Test
    fun anUnresolvedNameIsNoConnection() = runTest {
        val unresolved = UnknownHostException("Unable to resolve host")

        assertEquals(ClientErrorCodes.NO_CONNECTION, unresolved.networkErrorCode())
        assertEquals(ClientErrorCodes.NO_CONNECTION, IOException("wrapped", unresolved).networkErrorCode())
    }

    @Test
    fun aRefusedConnectionIsServerUnavailable() = runTest {
        assertEquals(
            CommonErrorCodes.SERVER_UNAVAILABLE,
            ConnectException("Failed to connect to localhost/127.0.0.1:8080").networkErrorCode(),
        )
    }
}
