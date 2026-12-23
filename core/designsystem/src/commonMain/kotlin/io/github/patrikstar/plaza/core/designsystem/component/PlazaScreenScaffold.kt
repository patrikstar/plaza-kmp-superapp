package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_arrow_back
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_back
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The frame of every Plaza screen: a large title that collapses into a small app bar on scroll (the iOS counterpart
 * is NavigationStack's large title), the canvas color, and an optional back arrow.
 *
 * [content] receives padding that already includes the app bar and the system bars (edge-to-edge) plus the screen
 * margins, so lists can scroll behind the navigation bar while their last item still scrolls above it.
 *
 * [actions]: icon buttons at the end of the app bar (e.g. the main screen's Settings gear).
 *
 * [floatingActionButton]: the screen's main action, floating at the bottom end (e.g. "Add expense"). The content
 * padding does not include it: give lists extra bottom padding so the last item can scroll above it.
 *
 * [searchField]: while a screen searches, a [PlazaSearchField] here takes the title's place in a small app bar;
 * [onBack] then closes the search.
 *
 * [isTitleLarge] `false`: a small app bar that stays as it is, with an optional [subtitle] under the title. For a
 * screen that is read from its end, such as a conversation: its scroll says nothing about how much room the title needs.
 *
 * [bottomBar]: stays at the bottom edge, e.g. a message field; it handles the system bars and the keyboard itself, and
 * the content padding includes it.
 *
 * [snackbarHostState]: for a screen that confirms an action with a snackbar ("3 expenses moved"); `null` for none.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun PlazaScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = stringResource(Res.string.plaza_back),
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    searchField: (@Composable () -> Unit)? = null,
    isTitleLarge: Boolean = true,
    subtitle: String? = null,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val canvas = PlazaTheme.colors.bgCanvas

    Scaffold(
        // A small bar has one height: nothing to collapse, so the list keeps the whole scroll.
        modifier = if (searchField == null && isTitleLarge) {
            modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        } else {
            modifier
        },
        containerColor = canvas,
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
        snackbarHost = { snackbarHostState?.let { SnackbarHost(it) } },
        topBar = {
            val colors = TopAppBarDefaults.topAppBarColors(containerColor = canvas, scrolledContainerColor = canvas)
            val navigationIcon = @Composable {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_arrow_back),
                            contentDescription = backContentDescription,
                        )
                    }
                }
            }
            if (searchField != null) {
                TopAppBar(title = searchField, navigationIcon = navigationIcon, actions = actions, colors = colors)
            } else if (!isTitleLarge) {
                TopAppBar(
                    title = { SmallTitle(title, subtitle) },
                    navigationIcon = navigationIcon,
                    actions = actions,
                    colors = colors,
                )
            } else {
                LargeTopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = navigationIcon,
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                    colors = colors,
                )
            }
        },
    ) { innerPadding ->
        content(
            PaddingValues(
                start = PlazaSpacing.md,
                top = innerPadding.calculateTopPadding() + PlazaSpacing.xs,
                end = PlazaSpacing.md,
                bottom = innerPadding.calculateBottomPadding() + PlazaSpacing.md,
            ),
        )
    }
}

@Composable
private fun SmallTitle(title: String, subtitle: String?) {
    Column {
        Text(title, style = PlazaTheme.typography.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview
@Composable
private fun PlazaScreenScaffoldPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaScreenScaffold(title = "Weekend in Lviv", onBack = {}) { contentPadding ->
            StateMessage(
                title = "Nothing here yet",
                body = "Content goes below the app bar.",
                contentPadding = contentPadding,
            )
        }
    }
}
