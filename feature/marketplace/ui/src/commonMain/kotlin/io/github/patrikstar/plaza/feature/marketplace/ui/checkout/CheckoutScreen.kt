package io.github.patrikstar.plaza.feature.marketplace.ui.checkout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionMessage
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.CheckoutIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.CheckoutUiState
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.CheckoutViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.DeliveryWayUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.LockerUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.RowPhoto
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_locker
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_locker_hint
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_lockers
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_lockers_empty_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_lockers_empty_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_lockers_failed_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_lockers_failed_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_lockers_search
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_meeting
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_meeting_hint
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_pay
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.checkout_way
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_loading
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun CheckoutRoute(
    route: MarketplaceRoute.Checkout,
    modifier: Modifier = Modifier,
    viewModel: CheckoutViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    CheckoutScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun CheckoutScreen(state: CheckoutUiState, onIntent: (CheckoutIntent) -> Unit, modifier: Modifier = Modifier) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.checkout_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(CheckoutIntent.BackClicked) },
        actionBar = if (state.isLoading) {
            null
        } else {
            {
                PlazaButton(
                    text = stringResource(Res.string.checkout_pay),
                    onClick = { onIntent(CheckoutIntent.PayClicked) },
                    modifier = Modifier.weight(1f),
                    enabled = state.canPay,
                )
            }
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.listing_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Content(state, onIntent, contentPadding)
        }
    }
}

@Composable
private fun Content(state: CheckoutUiState, onIntent: (CheckoutIntent) -> Unit, contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        item(key = "listing") {
            PlazaListRow(
                title = state.title,
                subtitle = "${state.price} · ${state.sellerName}",
                leading = { RowPhoto(state.coverUrl) },
            )
        }
        sectionHeader(key = "ways") { stringResource(Res.string.checkout_way) }
        item(key = "meeting") {
            Choice(
                title = stringResource(Res.string.checkout_meeting),
                subtitle = stringResource(Res.string.checkout_meeting_hint, state.city),
                isSelected = state.way == DeliveryWayUi.Meeting,
                onClick = { onIntent(CheckoutIntent.WaySelected(DeliveryWayUi.Meeting)) },
            )
        }
        item(key = "locker") {
            Choice(
                title = stringResource(Res.string.checkout_locker),
                subtitle = stringResource(Res.string.checkout_locker_hint),
                isSelected = state.way == DeliveryWayUi.Locker,
                onClick = { onIntent(CheckoutIntent.WaySelected(DeliveryWayUi.Locker)) },
            )
        }
        if (state.way == DeliveryWayUi.Locker) lockers(state, onIntent)
    }
}

private fun LazyListScope.lockers(state: CheckoutUiState, onIntent: (CheckoutIntent) -> Unit) {
    sectionHeader(key = "lockers") { stringResource(Res.string.checkout_lockers) }
    item(key = "search") { SearchField(state.searchText, onIntent) }
    when {
        state.haveLockersFailed -> item(key = "failed") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SectionMessage(
                    title = stringResource(Res.string.checkout_lockers_failed_title),
                    body = stringResource(Res.string.checkout_lockers_failed_body),
                )
                TextButton(onClick = { onIntent(CheckoutIntent.LockersRetried) }) { Text(PlazaStrings.retry()) }
            }
        }
        state.lockers.isEmpty() && state.areLockersLoading ->
            items(3, key = { "loading $it" }) { SkeletonCard(SkeletonRowLines) }
        state.lockers.isEmpty() -> item(key = "empty") {
            SectionMessage(
                title = stringResource(Res.string.checkout_lockers_empty_title),
                body = stringResource(Res.string.checkout_lockers_empty_body),
            )
        }
        else -> items(state.lockers, key = { it.id }) { locker ->
            Choice(
                title = "${locker.city}, ${locker.address}",
                subtitle = locker.id,
                isSelected = locker == state.locker,
                onClick = { onIntent(CheckoutIntent.LockerSelected(locker)) },
            )
        }
    }
}

/** Local text state, as in the forms: a field whose value lags behind the keyboard drops characters. */
@Composable
private fun SearchField(searchText: String, onIntent: (CheckoutIntent) -> Unit) {
    var text by rememberSaveable { mutableStateOf(searchText) }
    PlazaTextField(
        value = text,
        onValueChange = {
            text = it
            onIntent(CheckoutIntent.SearchTextChanged(it))
        },
        label = stringResource(Res.string.checkout_lockers_search),
    )
}

@Composable
private fun Choice(title: String, subtitle: String, isSelected: Boolean, onClick: () -> Unit) {
    PlazaCard(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PlazaRadius.lg))
            .selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The card handles the click and announces the state; the button only draws it.
            RadioButton(
                selected = isSelected,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = PlazaTheme.colors.brandPrimary),
            )
            Column(Modifier.weight(1f).padding(start = PlazaSpacing.sm)) {
                Text(title, style = PlazaTheme.typography.rowTitle)
                Text(subtitle, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            }
        }
    }
}

private val previewLockers = listOf(
    LockerUi("LVI01", "Lviv", "Svobody Avenue 28"),
    LockerUi("LVI03", "Lviv", "Naukova Street 35"),
)

private val previewState = CheckoutUiState(
    isLoading = false,
    title = "City bike with a basket",
    price = "₴ 6 500,00",
    coverUrl = "1",
    sellerName = "Marko",
    city = "Lviv",
    way = DeliveryWayUi.Locker,
    searchText = "Lviv",
    lockers = previewLockers,
    locker = previewLockers.last(),
)

@Preview
@Composable
private fun CheckoutLockerPreview() {
    PlazaTheme(darkTheme = false) { CheckoutScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun CheckoutLockersFailedPreview() {
    PlazaTheme(darkTheme = true) {
        CheckoutScreen(previewState.copy(locker = null, haveLockersFailed = true), onIntent = {})
    }
}
