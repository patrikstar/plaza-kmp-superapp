package io.github.patrikstar.plaza.feature.settings.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.AccountKind
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsDialog
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsIntent
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsUiState
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsViewModel
import io.github.patrikstar.plaza.feature.settings.ui.resources.Res
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_app_lock
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_default_currency
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_default_currency_hint
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_delete_account
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_language
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_language_system
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_leave_demo
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_leave_demo_body
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_leave_demo_title
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_loading
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_sign_out
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_sign_out_body
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_sign_out_title
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_theme
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_theme_dark
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_theme_light
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_theme_system
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun SettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    SettingsScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            when (dialog) {
                is SettingsDialog.ConfirmSignOut -> ConfirmDialog(
                    title = stringResource(
                        if (dialog.isDemo) Res.string.settings_leave_demo_title else Res.string.settings_sign_out_title,
                    ),
                    body = stringResource(
                        if (dialog.isDemo) Res.string.settings_leave_demo_body else Res.string.settings_sign_out_body,
                    ),
                    confirmText = signOutText(dialog.isDemo),
                    onConfirm = { viewModel.onIntent(SettingsIntent.SignOutConfirmed) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.settings_title),
        modifier = modifier,
        onBack = { onIntent(SettingsIntent.BackClicked) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.settings_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
            return@PlazaScreenScaffold
        }
        LazyColumn(contentPadding = contentPadding) {
            optionSection(
                title = { stringResource(Res.string.settings_theme) },
                options = state.themes,
                selected = state.theme,
                label = { it.label() },
                onSelect = { onIntent(SettingsIntent.ThemeSelected(it)) },
            )
            optionSection(
                title = { stringResource(Res.string.settings_language) },
                options = state.languages,
                selected = state.language,
                label = { it.label() },
                onSelect = { onIntent(SettingsIntent.LanguageSelected(it)) },
            )
            optionSection(
                title = { stringResource(Res.string.settings_default_currency) },
                hint = { stringResource(Res.string.settings_default_currency_hint) },
                options = state.currencyCodes,
                selected = state.currencyCode,
                label = { it },
                onSelect = { onIntent(SettingsIntent.CurrencySelected(it)) },
            )
            accountActions(state.account, onIntent)
        }
    }
}

@Composable
private fun signOutText(isDemo: Boolean): String =
    stringResource(if (isDemo) Res.string.settings_leave_demo else Res.string.settings_sign_out)

private fun LazyListScope.accountActions(account: AccountKind, onIntent: (SettingsIntent) -> Unit) {
    if (account == AccountKind.None) return
    if (account == AccountKind.Own) {
        item(key = "app_lock") {
            PlazaButton(
                text = stringResource(Res.string.settings_app_lock),
                onClick = { onIntent(SettingsIntent.AppLockClicked) },
                style = PlazaButtonStyle.Secondary,
                modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.lg),
            )
        }
    }
    item(key = "sign_out") {
        PlazaButton(
            text = signOutText(isDemo = account == AccountKind.Demo),
            onClick = { onIntent(SettingsIntent.SignOutClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.lg),
        )
    }
    if (account == AccountKind.Demo) return
    item(key = "delete_account") {
        PlazaButton(
            text = stringResource(Res.string.settings_delete_account),
            onClick = { onIntent(SettingsIntent.DeleteAccountClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.sm),
        )
    }
}

/** One section of radio options; the whole row is the touch target and announces its state. */
private fun <T> LazyListScope.optionSection(
    title: @Composable () -> String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    hint: (@Composable () -> String)? = null,
) {
    item {
        Column(modifier = Modifier.selectableGroup()) {
            SectionHeader(title())
            if (hint != null) {
                Text(
                    text = hint(),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                    // Lined up with the section header's text.
                    modifier = Modifier.padding(start = PlazaSpacing.xxs, bottom = PlazaSpacing.xs),
                )
            }
            options.forEach { option ->
                OptionRow(text = label(option), selected = option == selected, onClick = { onSelect(option) })
            }
        }
    }
}

@Composable
private fun OptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row handles the click and announces the state; the button only draws it.
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = PlazaTheme.colors.brandPrimary),
        )
        Text(
            text = text,
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textPrimary,
            modifier = Modifier.padding(start = PlazaSpacing.sm),
        )
    }
}

@Composable
private fun ThemeMode.label(): String = when (this) {
    ThemeMode.System -> stringResource(Res.string.settings_theme_system)
    ThemeMode.Light -> stringResource(Res.string.settings_theme_light)
    ThemeMode.Dark -> stringResource(Res.string.settings_theme_dark)
}

/** A language is named in itself, not in the current language: a user who switched by mistake can still find theirs. */
@Composable
private fun AppLanguage.label(): String = when (this) {
    AppLanguage.System -> stringResource(Res.string.settings_language_system)
    AppLanguage.English -> "English"
    AppLanguage.Ukrainian -> "Українська"
}

@Preview
@Composable
private fun SettingsPreview() {
    PlazaTheme(darkTheme = true) {
        SettingsScreen(
            state = SettingsUiState(
                isLoading = false,
                theme = ThemeMode.Dark,
                language = AppLanguage.Ukrainian,
                currencyCode = "UAH",
                currencyCodes = listOf("UAH", "EUR", "USD"),
                account = AccountKind.Own,
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun SettingsLoadingPreview() {
    PlazaTheme(darkTheme = true) {
        SettingsScreen(state = SettingsUiState(), onIntent = {})
    }
}
