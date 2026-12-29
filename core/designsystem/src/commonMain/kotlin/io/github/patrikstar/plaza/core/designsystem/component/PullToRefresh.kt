package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_refresh_failed
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_refresh_no_internet
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.RefreshError
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import org.jetbrains.compose.resources.stringResource

/**
 * Pull to refresh for a [PlazaScreenScaffold] (ADR-017 Amendment 6); made by [pullToRefresh]. Its content has to scroll, or
 * the pull never gets here: [fillScrollable] is for a message that fits the screen.
 *
 * @property isEnabled `false` while the screen has nothing to refresh, e.g. during its first load.
 */
public class PullToRefresh internal constructor(
    internal val isEnabled: Boolean,
    internal val isRefreshing: Boolean,
    internal val error: RefreshError?,
    internal val onRefresh: () -> Unit,
    internal val onErrorShown: (RefreshError) -> Unit,
)

/** For a screen whose ViewModel overrides `refreshContent`. [overlays] are the ones of this ViewModel. */
public fun MviViewModel<*, *, *>.pullToRefresh(overlays: ScreenOverlays, isEnabled: Boolean): PullToRefresh =
    PullToRefresh(
        isEnabled = isEnabled,
        isRefreshing = overlays.isRefreshing,
        error = overlays.refreshError,
        onRefresh = ::onRefresh,
        onErrorShown = ::onRefreshErrorShown,
    )

/** Fills the screen and scrolls, also when everything fits: a pull reaches [PullToRefresh] only from what scrolls. */
@Composable
public fun Modifier.fillScrollable(): Modifier = fillMaxSize().verticalScroll(rememberScrollState())

/** @param top where the app bar ends: the content is drawn behind it, and the indicator would be, too. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RefreshableContent(refresh: PullToRefresh, top: Dp, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refresh.isRefreshing,
        onRefresh = refresh.onRefresh,
        modifier = Modifier.fillMaxSize(),
        state = state,
        indicator = {
            Box(Modifier.align(Alignment.TopCenter).padding(top = top)) {
                PullToRefreshDefaults.Indicator(
                    state = state,
                    isRefreshing = refresh.isRefreshing,
                    containerColor = PlazaTheme.colors.surfaceRaised,
                    color = PlazaTheme.colors.brandPrimary,
                )
            }
        },
        enabled = refresh.isEnabled,
    ) { content() }
}

/** The old content stays, so a short message is enough. */
@Composable
internal fun RefreshErrorMessage(refresh: PullToRefresh, snackbarHostState: SnackbarHostState) {
    val error = refresh.error ?: return
    val text = stringResource(
        if (error.isNoConnection) Res.string.plaza_refresh_no_internet else Res.string.plaza_refresh_failed,
    )
    LaunchedEffect(error) {
        try {
            snackbarHostState.showSnackbar(text)
        } finally {
            // Also when the user leaves meanwhile: on the way back it would be old news.
            refresh.onErrorShown(error)
        }
    }
}
