package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_arrow_back
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_back
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The frame of every Plaza screen: one compact app bar with the title, so the content starts high on the screen (the iOS
 * counterpart is NavigationStack's large title), the canvas color, and an optional back arrow.
 *
 * [content] receives padding that already includes the app bar and the system bars (edge-to-edge) plus the screen
 * margins, so lists can scroll behind the navigation bar while their last item still scrolls above it.
 *
 * [appBar]: the kind of bar. [PlazaAppBar.Personal] is for the main screen: it has no back arrow, [actions] or [searchField].
 *
 * [actions]: icon buttons at the end of the app bar, [PlazaRoundButton]s in a [PlazaAppBar.Centered] one.
 *
 * [actionBar]: the screen's main actions in a bar at the bottom (e.g. "Add expense"), each with `Modifier.weight(1f)`;
 * `null` for none. The content padding includes it.
 *
 * [searchField]: while a screen searches, a [PlazaSearchField] here takes the title's place in a small app bar;
 * [onBack] then closes the search.
 *
 * [subtitle]: a line under the title, for a screen named after a person or a thing, such as a conversation. In a
 * [PlazaAppBar.Compact] bar only with [isTitleLarge] `false`, which makes the title smaller.
 *
 * [bottomBar]: stays at the bottom edge, e.g. a message field; it handles the system bars and the keyboard itself, and
 * the content padding includes it. Not together with [actionBar].
 *
 * [snackbarHostState]: for a screen that confirms an action with a snackbar ("3 expenses moved"); `null` for none.
 *
 * [refresh]: pull to refresh, and the message when it failed; `null` for a screen that doesn't have it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun PlazaScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    appBar: PlazaAppBar = PlazaAppBar.Compact,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = stringResource(Res.string.plaza_back),
    actions: @Composable RowScope.() -> Unit = {},
    actionBar: (@Composable RowScope.() -> Unit)? = null,
    snackbarHostState: SnackbarHostState? = null,
    searchField: (@Composable () -> Unit)? = null,
    isTitleLarge: Boolean = true,
    subtitle: String? = null,
    refresh: PullToRefresh? = null,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    val canvas = PlazaTheme.colors.bgCanvas
    val refreshErrors = remember { SnackbarHostState() }
    val snackbars = snackbarHostState ?: refreshErrors.takeIf { refresh != null }
    if (refresh != null && snackbars != null) RefreshErrorMessage(refresh, snackbars)

    Scaffold(
        modifier = modifier,
        containerColor = canvas,
        bottomBar = { if (actionBar != null) ActionBar(actionBar) else bottomBar() },
        snackbarHost = { snackbars?.let { SnackbarHost(it) } },
        topBar = {
            when (appBar) {
                PlazaAppBar.Compact -> CompactBar(
                    title = title,
                    subtitle = subtitle,
                    isTitleLarge = isTitleLarge,
                    onBack = onBack,
                    backContentDescription = backContentDescription,
                    actions = actions,
                    searchField = searchField,
                )
                PlazaAppBar.Centered -> CenteredBar(
                    title = title,
                    subtitle = subtitle,
                    onBack = onBack,
                    backContentDescription = backContentDescription,
                    actions = actions,
                    searchField = searchField,
                    modifier = Modifier.fadeBelow(canvas),
                )
                is PlazaAppBar.Personal -> PersonalBar(title, appBar, Modifier.fadeBelow(canvas))
            }
        },
    ) { innerPadding ->
        val contentPadding = PaddingValues(
            start = PlazaSpacing.md,
            top =
                innerPadding.calculateTopPadding() +
                    if (appBar == PlazaAppBar.Compact) PlazaSpacing.xs else FadeHeight,
            end = PlazaSpacing.md,
            bottom = innerPadding.calculateBottomPadding() + PlazaSpacing.md,
        )
        if (refresh == null) {
            content(contentPadding)
        } else {
            RefreshableContent(refresh, top = innerPadding.calculateTopPadding()) { content(contentPadding) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactBar(
    title: String,
    subtitle: String?,
    isTitleLarge: Boolean,
    onBack: (() -> Unit)?,
    backContentDescription: String,
    actions: @Composable RowScope.() -> Unit,
    searchField: (@Composable () -> Unit)?,
) {
    TopAppBar(
        title = {
            when {
                searchField != null -> searchField()
                isTitleLarge -> Text(
                    title,
                    style = PlazaTheme.typography.headline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                else -> SmallTitle(title, subtitle)
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(Res.drawable.ic_arrow_back), backContentDescription)
                }
            }
        },
        actions = actions,
        colors = canvasBarColors(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CenteredBar(
    title: String,
    subtitle: String?,
    onBack: (() -> Unit)?,
    backContentDescription: String,
    actions: @Composable RowScope.() -> Unit,
    searchField: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val navigationIcon = @Composable {
        if (onBack != null) {
            PlazaRoundButton(
                icon = painterResource(Res.drawable.ic_arrow_back),
                contentDescription = backContentDescription,
                onClick = onBack,
                modifier = Modifier.padding(start = RoundButtonInset),
            )
        }
    }
    val insetActions: @Composable RowScope.() -> Unit = {
        actions()
        Spacer(Modifier.width(RoundButtonInset))
    }
    // The bars are Surfaces and clip what is drawn below them, so the fade needs a box of its own.
    Box(modifier) {
        if (searchField != null) {
            TopAppBar(
                title = searchField,
                navigationIcon = navigationIcon,
                actions = insetActions,
                expandedHeight = BarHeight,
                colors = canvasBarColors(),
            )
        } else {
            CenterAlignedTopAppBar(
                title = { SmallTitle(title, subtitle, Alignment.CenterHorizontally) },
                navigationIcon = navigationIcon,
                actions = insetActions,
                expandedHeight = BarHeight,
                colors = canvasBarColors(),
            )
        }
    }
}

/** Not a Material bar: those have a fixed height, and two lines of large text need more. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonalBar(name: String, bar: PlazaAppBar.Personal, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .background(PlazaTheme.colors.bgCanvas)
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .padding(start = PlazaSpacing.xs, top = PlazaSpacing.xs, end = PlazaSpacing.xs),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClickLabel = bar.onClickLabel, role = Role.Button, onClick = bar.onClick)
                .heightIn(min = BarHeight)
                .padding(start = PlazaSpacing.xs, end = PlazaSpacing.md),
        ) {
            // Without a background: a shape here would compete with the tiles of the content right below.
            PlazaMarkDots(Modifier.size(PersonalMarkSize))
            Column {
                Text(
                    bar.greeting,
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
                Text(
                    name,
                    style = PlazaTheme.typography.title,
                    color = PlazaTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun canvasBarColors(): TopAppBarColors {
    val canvas = PlazaTheme.colors.bgCanvas
    return TopAppBarDefaults.topAppBarColors(containerColor = canvas, scrolledContainerColor = canvas)
}

/**
 * Lets the content fade out just below the bar instead of being cut off. It covers exactly the gap above unscrolled content, so it
 * shows only while something is scrolled under it.
 */
private fun Modifier.fadeBelow(color: Color): Modifier = drawWithContent {
    drawContent()
    val fade = Brush.verticalGradient(
        colors = listOf(color, color.copy(alpha = 0f)),
        startY = size.height,
        endY = size.height + FadeHeight.toPx(),
    )
    drawRect(fade, topLeft = Offset(0f, size.height), size = Size(size.width, FadeHeight.toPx()))
}

/** The screen's main actions, side by side below the content, so they never cover a row. */
@Composable
private fun ActionBar(actions: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PlazaTheme.colors.bgCanvas)
            .navigationBarsPadding()
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        content = actions,
    )
}

@Composable
private fun SmallTitle(
    title: String,
    subtitle: String?,
    alignment: Alignment.Horizontal = Alignment.Start,
) {
    Column(horizontalAlignment = alignment) {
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

private val BarHeight = 56.dp
private val FadeHeight = PlazaSpacing.sm
private val PersonalMarkSize = 32.dp

/** On top of Material's 4dp and the touch target's 4dp around the circle: it lines up with the content below. */
private val RoundButtonInset = PlazaSpacing.xs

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

@Preview
@Composable
private fun PlazaScreenScaffoldCenteredPreview() {
    PlazaTheme(darkTheme = false) {
        PlazaScreenScaffold(title = "Regular account", appBar = PlazaAppBar.Centered, onBack = {}) {}
    }
}

@Preview
@Composable
private fun PlazaScreenScaffoldPersonalPreview() {
    PlazaTheme(darkTheme = false) {
        PlazaScreenScaffold(
            title = "Olena",
            appBar = PlazaAppBar.Personal("Good morning", "open your account", onClick = {}),
        ) {}
    }
}
