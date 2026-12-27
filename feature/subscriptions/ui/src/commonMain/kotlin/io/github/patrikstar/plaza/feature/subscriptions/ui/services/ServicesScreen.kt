package io.github.patrikstar.plaza.feature.subscriptions.ui.services

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSearchField
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ServiceMarkUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.SubscriptionCategoryUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.services.ServiceItem
import io.github.patrikstar.plaza.feature.subscriptions.presentation.services.ServicesIntent
import io.github.patrikstar.plaza.feature.subscriptions.presentation.services.ServicesUiState
import io.github.patrikstar.plaza.feature.subscriptions.presentation.services.ServicesViewModel
import io.github.patrikstar.plaza.feature.subscriptions.ui.ServiceMark
import io.github.patrikstar.plaza.feature.subscriptions.ui.categoryText
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.Res
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.services_choose
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.services_loading
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.services_none_body
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.services_none_title
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.services_other
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.services_owners
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.services_search
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun ServicesRoute(modifier: Modifier = Modifier, viewModel: ServicesViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ServicesScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun ServicesScreen(
    state: ServicesUiState,
    onIntent: (ServicesIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val search = stringResource(Res.string.services_search)
    // Local text state, as in the forms: a field whose value lags behind the keyboard drops characters.
    var query by rememberSaveable { mutableStateOf(state.query) }
    PlazaScreenScaffold(
        title = search,
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(ServicesIntent.BackClicked) },
        searchField = {
            PlazaSearchField(
                value = query,
                onValueChange = {
                    query = it
                    onIntent(ServicesIntent.QueryChanged(it))
                },
                placeholder = search,
                // Most people find it in the list.
                focusOnOpen = false,
            )
        },
        actionBar = {
            PlazaButton(
                text = stringResource(Res.string.services_other),
                onClick = { onIntent(ServicesIntent.OtherClicked) },
                modifier = Modifier.weight(1f),
            )
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.services_loading), contentPadding) {
                repeat(8) { SkeletonCard(SkeletonRowLines) }
            }
            state.services.isEmpty() -> StateMessage(
                title = stringResource(Res.string.services_none_title),
                body = stringResource(Res.string.services_none_body),
                contentPadding = contentPadding,
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                items(state.services, key = { it.mark.serviceId }) { service ->
                    PlazaListRow(
                        title = service.name,
                        subtitle = categoryText(service.category),
                        onClick = { onIntent(ServicesIntent.ServiceClicked(service.mark.serviceId)) },
                        onClickLabel = stringResource(Res.string.services_choose),
                        leading = { ServiceMark(service.name, service.mark) },
                    )
                }
                item(key = "owners") {
                    Text(
                        text = stringResource(Res.string.services_owners),
                        modifier = Modifier.padding(top = PlazaSpacing.md, start = PlazaSpacing.xxs),
                        style = PlazaTheme.typography.caption,
                        color = PlazaTheme.colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun ServicesPreview() {
    PlazaTheme(darkTheme = false) {
        ServicesScreen(
            state = ServicesUiState(
                isLoading = false,
                services = listOf(
                    ServiceItem(
                        "Disney+",
                        SubscriptionCategoryUi.Entertainment,
                        ServiceMarkUi("disney-plus", 0x113CCF),
                    ),
                    ServiceItem("Duolingo", SubscriptionCategoryUi.Other, ServiceMarkUi("duolingo", 0x58CC02)),
                    ServiceItem("Figma", SubscriptionCategoryUi.Other, ServiceMarkUi("figma", 0xF24E1E)),
                    ServiceItem("Glovo", SubscriptionCategoryUi.Dining, ServiceMarkUi("glovo", 0xF2CC38)),
                    ServiceItem("Netflix", SubscriptionCategoryUi.Entertainment, ServiceMarkUi("netflix", 0xE50914)),
                    ServiceItem("Notion", SubscriptionCategoryUi.Other, ServiceMarkUi("notion", 0x000000)),
                    ServiceItem("Spotify", SubscriptionCategoryUi.Entertainment, ServiceMarkUi("spotify", 0x1ED760)),
                ),
            ),
            onIntent = {},
        )
    }
}
