package io.github.patrikstar.plaza.feature.applock.ui.offer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.applock.presentation.offer.LockOfferIntent
import io.github.patrikstar.plaza.feature.applock.presentation.offer.LockOfferViewModel
import io.github.patrikstar.plaza.feature.applock.ui.Explanation
import io.github.patrikstar.plaza.feature.applock.ui.resources.Res
import io.github.patrikstar.plaza.feature.applock.ui.resources.offer_create
import io.github.patrikstar.plaza.feature.applock.ui.resources.offer_later
import io.github.patrikstar.plaza.feature.applock.ui.resources.offer_title
import io.github.patrikstar.plaza.feature.applock.ui.resources.offer_what
import io.github.patrikstar.plaza.feature.applock.ui.resources.offer_without
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun LockOfferRoute(modifier: Modifier = Modifier, viewModel: LockOfferViewModel = koinViewModel()) {
    LockOfferScreen(onIntent = viewModel::onIntent, modifier = modifier)
}

@Composable
internal fun LockOfferScreen(onIntent: (LockOfferIntent) -> Unit, modifier: Modifier = Modifier) {
    PlazaScreenScaffold(title = "", isTitleLarge = false, modifier = modifier) { contentPadding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Explanation(
                title = stringResource(Res.string.offer_title),
                paragraphs = listOf(
                    stringResource(Res.string.offer_what),
                    stringResource(Res.string.offer_without),
                ),
            )
            Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
                PlazaButton(
                    text = stringResource(Res.string.offer_create),
                    onClick = { onIntent(LockOfferIntent.CreatePinClicked) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PlazaButton(
                    text = stringResource(Res.string.offer_later),
                    onClick = { onIntent(LockOfferIntent.LaterClicked) },
                    style = PlazaButtonStyle.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Preview
@Composable
private fun LockOfferDarkPreview() {
    PlazaTheme(darkTheme = true) { LockOfferScreen(onIntent = {}) }
}

@Preview
@Composable
private fun LockOfferLightPreview() {
    PlazaTheme(darkTheme = false) { LockOfferScreen(onIntent = {}) }
}
