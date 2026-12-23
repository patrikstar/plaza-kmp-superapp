package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.feature.auth.data.di.SESSION_FILE
import io.github.patrikstar.plaza.feature.auth.domain.Session
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import okio.fakefilesystem.FakeFileSystem

/** The session on a real DataStore file (ADR-028): what the next app start reads. Encryption is `core:datastore`'s. */
@OptIn(ExperimentalSerializationApi::class)
class SessionStorageTest {

    private val fileSystem = FakeFileSystem()
    private val directory = DataStoreDirectory("/app/datastore")

    /** A new data layer on the same file is the app after a restart. */
    private fun auth(scope: CoroutineScope) = AuthFixture(
        file = directory.protoDataStore(
            fileName = SESSION_FILE,
            serializer = ProtoBufSerializer(StoredSession.serializer(), StoredSession.SignedOut),
            scope = scope,
            fileSystem = fileSystem,
        ),
    )

    @Test
    fun freshInstallIsSignedOut() = runTest {
        assertNull(auth(backgroundScope).repository.session.first())
    }

    @Test
    fun aRestartKeepsTheSession() = runTest {
        firstRun { signIn() }

        val session = auth(backgroundScope).repository.session.first()

        assertEquals(Session("user-1", "Demo User", "demo@plaza.dev"), session)
    }

    @Test
    fun signOutIsKeptToo() = runTest {
        firstRun {
            signIn()
            repository.signOut()
        }

        assertNull(auth(backgroundScope).repository.session.first())
    }

    /** The bytes are the format: changing them breaks every stored session. */
    @Test
    fun theFileFormatIsPinned() {
        val stored = StoredSession("a@b.c", userId = "u", name = "n", accessToken = "a", refreshToken = "r", "o", "c")

        val bytes = ProtoBuf.encodeToByteArray(StoredSession.serializer(), stored)

        val oneLetterFields = listOf(2 to 'u', 3 to 'n', 4 to 'a', 5 to 'r', 6 to 'o', 7 to 'c')
            .flatMap { (number, letter) -> listOf((number shl 3 or 2).toByte(), 1, letter.code.toByte()) }
        assertContentEquals(byteArrayOf(0x0A, 0x05) + "a@b.c".encodeToByteArray() + oneLetterFields, bytes)
    }

    /**
     * Runs [block] on a data layer whose DataStore is then closed, like the app's process ending: DataStore refuses
     * a second instance on a file while the first one is active.
     */
    private suspend fun TestScope.firstRun(block: suspend AuthFixture.() -> Unit) {
        val run = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))
        auth(run).block()
        run.coroutineContext[Job]!!.cancelAndJoin()
    }
}
