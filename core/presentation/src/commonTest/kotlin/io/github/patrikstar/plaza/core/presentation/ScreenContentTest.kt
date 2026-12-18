package io.github.patrikstar.plaza.core.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** `observeScreenContent`, the blocking load dialogs, `onDialogAction` and the root inline error (ADR-017). */
@OptIn(ExperimentalCoroutinesApi::class)
class ScreenContentTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val offline = ScreenDialog.LoadFailed(ClientErrorCodes.NO_CONNECTION, canGoBack = true)

    private class NoConnection : Exception("offline"), CodedError {
        override val code: String = ClientErrorCodes.NO_CONNECTION
    }

    /** Fails on the first [failures] collections, then emits [value]. Counts collections. */
    private class FlakySource(private var failures: Int, private val value: String? = "content") {
        var collections = 0
        val flow: Flow<String?> = flow {
            collections++
            if (failures > 0) {
                failures--
                throw NoConnection()
            }
            emit(value)
        }
    }

    @Test
    fun contentIsPassedOn() {
        val viewModel = ContentViewModel(FlakySource(failures = 0).flow)

        assertEquals("content", viewModel.state.value.content)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun failedLoadShowsBlockingDialogWithCodeAndKeepsState() {
        val viewModel = ContentViewModel(FlakySource(failures = 1).flow)

        assertEquals(offline, viewModel.overlays.value.dialog)
        assertTrue((viewModel.overlays.value.dialog as ScreenDialog.LoadFailed).isNoConnection)
        assertNull(viewModel.state.value.content)
    }

    @Test
    fun unknownFailureHasUnknownCode() {
        val viewModel = ContentViewModel(flow { error("boom") })

        val dialog = viewModel.overlays.value.dialog as ScreenDialog.LoadFailed
        assertEquals(CommonErrorCodes.UNKNOWN, dialog.code)
        assertFalse(dialog.isNoConnection)
    }

    @Test
    fun retryClosesDialogAndCollectsAgain() {
        val source = FlakySource(failures = 1)
        val viewModel = ContentViewModel(source.flow)
        val dialog = viewModel.overlays.value.dialog!!

        viewModel.onDialogAction(dialog, ScreenDialogAction.Retry)

        assertEquals(2, source.collections)
        assertEquals("content", viewModel.state.value.content)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun retryThatFailsAgainShowsTheDialogAgain() {
        val source = FlakySource(failures = 2)
        val viewModel = ContentViewModel(source.flow)

        viewModel.onDialogAction(viewModel.overlays.value.dialog!!, ScreenDialogAction.Retry)

        // A new attempt number: the UI sees a change even if it never saw the dialog close.
        assertEquals(listOf<ScreenDialog>(offline.copy(attempt = 2)), viewModel.overlays.value.dialogs)
    }

    @Test
    fun backClosesDialogAndLeavesScreen() {
        val viewModel = ContentViewModel(FlakySource(failures = 1).flow)

        viewModel.onDialogAction(viewModel.overlays.value.dialog!!, ScreenDialogAction.Back)

        assertEquals(1, viewModel.backCalls)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun rootScreenShowsInlineErrorInsteadOfDialog() {
        val viewModel = ContentViewModel(FlakySource(failures = 1).flow, isRoot = true)

        assertEquals(ContentError(ClientErrorCodes.NO_CONNECTION), viewModel.overlays.value.contentError)
        assertTrue(viewModel.overlays.value.contentError!!.isNoConnection)
        assertTrue(viewModel.overlays.value.dialogs.isEmpty())
    }

    @Test
    fun rootRetryClearsErrorAndCollectsAgain() {
        val source = FlakySource(failures = 1)
        val viewModel = ContentViewModel(source.flow, isRoot = true)

        viewModel.onContentRetry()

        assertEquals(2, source.collections)
        assertEquals("content", viewModel.state.value.content)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun rootRetryThatFailsAgainCountsTheAttempt() {
        val source = FlakySource(failures = 2)
        val viewModel = ContentViewModel(source.flow, isRoot = true)

        viewModel.onContentRetry()

        assertEquals(ContentError(ClientErrorCodes.NO_CONNECTION, attempt = 2), viewModel.overlays.value.contentError)
    }

    @Test
    fun contentRetryWithoutErrorIsIgnored() {
        val source = FlakySource(failures = 0)
        val viewModel = ContentViewModel(source.flow, isRoot = true)

        viewModel.onContentRetry()

        assertEquals(1, source.collections)
    }

    @Test
    fun missingSubjectShowsNotFoundAndBackLeaves() {
        val viewModel = ContentViewModel(FlakySource(failures = 0, value = null).flow)

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)

        viewModel.onDialogAction(ScreenDialog.NotFound, ScreenDialogAction.Back)
        assertEquals(1, viewModel.backCalls)
    }

    @Test
    fun actionOnDialogThatIsNotOpenIsIgnored() {
        val source = FlakySource(failures = 1)
        val viewModel = ContentViewModel(source.flow)
        val dialog = viewModel.overlays.value.dialog!!

        viewModel.onDialogAction(dialog, ScreenDialogAction.Back)
        viewModel.onDialogAction(dialog, ScreenDialogAction.Back) // double tap

        assertEquals(1, viewModel.backCalls)
    }

    @Test
    fun failedOutcomeMapsToDialogByCode() {
        val viewModel = ContentViewModel(FlakySource(failures = 0).flow)

        viewModel.fail(AppError(ClientErrorCodes.NO_CONNECTION))
        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)

        viewModel.fail(AppError(CommonErrorCodes.UNKNOWN))
        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
    }
}

private data class ContentState(val content: String? = null)

private class ContentViewModel(
    source: Flow<String?>,
    isRoot: Boolean = false,
) : MviViewModel<ContentState, Unit, Unit>(ContentState()) {

    var backCalls = 0

    init {
        source.observeScreenContent(
            onBack = if (isRoot) null else ({ backCalls++ }),
            onValue = { value -> if (value == null) showNotFound() else reduce { copy(content = value) } },
        )
    }

    fun fail(error: AppError) = showError(error)

    override fun onIntent(intent: Unit) = Unit
}
