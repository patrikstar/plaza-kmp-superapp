package io.github.patrikstar.plaza.core.presentation

import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CodedError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenOverlaysTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadingIsShownWhileBlockRunsAndHiddenAfterSuccess() = runTest {
        val viewModel = OverlayViewModel()
        val gate = CompletableDeferred<Unit>()

        viewModel.load { gate.await() }
        assertTrue(viewModel.overlays.value.isLoading)

        gate.complete(Unit)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun failureHidesLoadingAndShowsGeneralError() = runTest {
        val viewModel = OverlayViewModel()

        viewModel.load { error("boom") }

        assertFalse(viewModel.overlays.value.isLoading)
        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
    }

    @Test
    fun noConnectionCodeShowsNoInternet() = runTest {
        val viewModel = OverlayViewModel()

        viewModel.load { throw CodedException(ClientErrorCodes.NO_CONNECTION) }

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
    }

    @Test
    fun otherCodesShowGeneralError() = runTest {
        val viewModel = OverlayViewModel()

        viewModel.load { throw CodedException(ClientErrorCodes.TIMEOUT) }

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
    }

    @Test
    fun cancellationHidesLoadingWithoutDialog() = runTest {
        val viewModel = OverlayViewModel()

        val job = viewModel.load { CompletableDeferred<Unit>().await() }
        job.cancel()

        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
        assertTrue(job.isCancelled)
    }

    @Test
    fun loadingStaysUntilEveryJobFinishes() = runTest {
        val viewModel = OverlayViewModel()
        val first = CompletableDeferred<Unit>()
        val second = CompletableDeferred<Unit>()

        viewModel.load { first.await() }
        viewModel.load { second.await() }
        first.complete(Unit)
        assertTrue(viewModel.overlays.value.isLoading)

        second.complete(Unit)
        assertFalse(viewModel.overlays.value.isLoading)
    }

    @Test
    fun sameDialogClassIsReplacedNotStacked() {
        val viewModel = OverlayViewModel()

        viewModel.onIntent(OverlayIntent.Confirm("Lviv"))
        viewModel.onIntent(OverlayIntent.Confirm("Kyiv"))

        assertEquals(listOf<ScreenDialog>(ConfirmDialog("Kyiv")), viewModel.overlays.value.dialogs)
    }

    @Test
    fun dismissByTypeClosesOnlyThatType() {
        val viewModel = OverlayViewModel()
        viewModel.onIntent(OverlayIntent.Confirm("Lviv"))
        viewModel.onIntent(OverlayIntent.Fail)

        viewModel.onIntent(OverlayIntent.DismissConfirm)

        assertEquals(listOf<ScreenDialog>(ScreenDialog.GeneralError), viewModel.overlays.value.dialogs)
    }

    @Test
    fun userDismissRemovesThatDialog() {
        val viewModel = OverlayViewModel()
        viewModel.onIntent(OverlayIntent.Confirm("Lviv"))
        viewModel.onIntent(OverlayIntent.Fail)

        viewModel.onDialogDismissed(ScreenDialog.GeneralError)

        assertEquals(ConfirmDialog("Lviv"), viewModel.overlays.value.dialog)
    }

    @Test
    fun dismissAllClosesDialogsButKeepsRunningLoading() = runTest {
        val viewModel = OverlayViewModel()
        viewModel.load { CompletableDeferred<Unit>().await() }
        viewModel.onIntent(OverlayIntent.Confirm("Lviv"))

        viewModel.onIntent(OverlayIntent.DismissAll)

        assertTrue(viewModel.overlays.value.dialogs.isEmpty())
        assertTrue(viewModel.overlays.value.isLoading)
    }
}

private data class ConfirmDialog(val name: String) : ScreenDialog.FeatureDialog

private class CodedException(override val code: String) : Exception(code), CodedError

private sealed interface OverlayIntent {
    data class Confirm(val name: String) : OverlayIntent
    data object Fail : OverlayIntent
    data object DismissConfirm : OverlayIntent
    data object DismissAll : OverlayIntent
}

private class OverlayViewModel : MviViewModel<Unit, OverlayIntent, Nothing>(Unit) {
    fun load(block: suspend () -> Unit) = launchWithLoading { block() }

    override fun onIntent(intent: OverlayIntent) {
        when (intent) {
            is OverlayIntent.Confirm -> showDialog(ConfirmDialog(intent.name))
            OverlayIntent.Fail -> showGeneralError()
            OverlayIntent.DismissConfirm -> dismiss<ConfirmDialog>()
            OverlayIntent.DismissAll -> dismissAll()
        }
    }
}
