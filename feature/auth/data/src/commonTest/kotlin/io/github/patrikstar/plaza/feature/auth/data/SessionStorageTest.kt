package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.feature.auth.data.DemoAuthRepository.Companion.DEMO_ACCOUNT
import io.github.patrikstar.plaza.feature.auth.data.di.SESSION_FILE
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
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

/** The session on a real DataStore file (ADR-028): what the next app start reads. */
@OptIn(ExperimentalSerializationApi::class)
class SessionStorageTest {

    private val fileSystem = FakeFileSystem()
    private val directory = DataStoreDirectory("/app/datastore")

    /** A new repository on the same file is the app after a restart. */
    private fun repository(scope: CoroutineScope) = DemoAuthRepository(
        sessionStore = directory.protoDataStore(
            fileName = SESSION_FILE,
            serializer = ProtoBufSerializer(StoredSession.serializer(), StoredSession.SignedOut),
            scope = scope,
            fileSystem = fileSystem,
        ),
    )

    @Test
    fun freshInstallIsSignedOut() = runTest {
        assertNull(repository(backgroundScope).session.first())
    }

    @Test
    fun aRestartKeepsTheSession() = runTest {
        firstRun { signInToDemo() }

        assertEquals(Session(DEMO_ACCOUNT.email), repository(backgroundScope).session.first())
    }

    @Test
    fun signOutIsKeptToo() = runTest {
        firstRun {
            signInToDemo()
            signOut()
        }

        assertNull(repository(backgroundScope).session.first())
    }

    /** The bytes are the format: changing them breaks every stored session. */
    @Test
    fun theFileFormatIsPinned() {
        val bytes = ProtoBuf.encodeToByteArray(StoredSession.serializer(), StoredSession(email = "a@b.c"))

        assertContentEquals(byteArrayOf(0x0A, 0x05) + "a@b.c".encodeToByteArray(), bytes)
        assertEquals(StoredSession(email = "a@b.c"), ProtoBuf.decodeFromByteArray(StoredSession.serializer(), bytes))
    }

    /**
     * Runs [block] on a repository whose DataStore is then closed, like the app's process ending: DataStore refuses
     * a second instance on a file while the first one is active.
     */
    private suspend fun TestScope.firstRun(block: suspend DemoAuthRepository.() -> Unit) {
        val run = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))
        repository(run).block()
        run.coroutineContext[Job]!!.cancelAndJoin()
    }

    private suspend fun DemoAuthRepository.signInToDemo() {
        val challenge = (signIn(DEMO_ACCOUNT.email, DEMO_ACCOUNT.password) as Outcome.Success<ChallengeId>).value
        verifyCode(challenge, observeChallenge(challenge).first()!!.demoCode!!)
    }
}
