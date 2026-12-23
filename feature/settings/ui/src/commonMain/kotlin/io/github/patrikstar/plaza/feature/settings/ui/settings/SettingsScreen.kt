package io.github.patrikstar.plaza.feature.settings.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaValueRow
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ContentErrorMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.designsystem.window.PlazaModalSheet
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.AccountKind
import io.github.patrikstar.plaza.feature.settings.presentation.settings.AppSetting
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsDialog
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsIntent
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsUiState
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsViewModel
import io.github.patrikstar.plaza.feature.settings.ui.resources.Res
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_app_lock
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_app_lock_off
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_app_lock_on
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_default_currency
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_default_currency_hint
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_language
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_language_system
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_loading
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_section_app
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_section_security
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_theme
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_theme_dark
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_theme_light
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_theme_system
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun SettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    SettingsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        contentError = overlays.contentError,
        onRetry = viewModel::onContentRetry,
    )
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            when (dialog) {
                is SettingsDialog.Choice -> PlazaModalSheet(onDismissRequest = onDismiss) {
                    ChoiceSheet(dialog.setting, state, viewModel::onIntent, onDismiss)
                }
            }
        },
    )
}

@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentError: ContentError? = null,
    onRetry: () -> Unit = {},
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.settings_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = if (state.canGoBack) ({ onIntent(SettingsIntent.BackClicked) }) else null,
    ) { contentPadding ->
        when {
            contentError != null -> ContentErrorMessage(contentError, onRetry, contentPadding)
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.settings_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
            else -> LazyColumn(
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                sectionHeader("app-header") { stringResource(Res.string.settings_section_app) }
                item(key = "app") {
                    PlazaRowGroup(AppSetting.entries) { setting ->
                        PlazaValueRow(
                            label = setting.title(),
                            value = setting.value(state),
                            onClick = { onIntent(SettingsIntent.SettingClicked(setting)) },
                        )
                    }
                }
                if (state.canLockApp) {
                    sectionHeader("security-header") { stringResource(Res.string.settings_section_security) }
                    item(key = "security") { AppLockRow(state.isAppLockOn, onIntent) }
                }
            }
        }
    }
}

@Composable
private fun AppLockRow(isOn: Boolean, onIntent: (SettingsIntent) -> Unit) {
    PlazaRowGroup(listOf(isOn)) {
        PlazaValueRow(
            label = stringResource(Res.string.settings_app_lock),
            value = stringResource(if (isOn) Res.string.settings_app_lock_on else Res.string.settings_app_lock_off),
            onClick = { onIntent(SettingsIntent.AppLockClicked) },
        )
    }
}

@Composable
private fun AppSetting.title(): String = when (this) {
    AppSetting.Theme -> stringResource(Res.string.settings_theme)
    AppSetting.Language -> stringResource(Res.string.settings_language)
    AppSetting.DefaultCurrency -> stringResource(Res.string.settings_default_currency)
}

@Composable
private fun AppSetting.value(state: SettingsUiState): String = when (this) {
    AppSetting.Theme -> state.theme.label()
    AppSetting.Language -> state.language.label()
    AppSetting.DefaultCurrency -> state.currencyCode
}

/** A tap chooses and closes: there is nothing to save. */
@Composable
private fun ChoiceSheet(
    setting: AppSetting,
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
    onCancel: () -> Unit,
) {
    Column(Modifier.navigationBarsPadding().padding(bottom = PlazaSpacing.md)) {
        PlazaSheetHeader(title = setting.title(), onCancel = onCancel, confirmText = null)
        when (setting) {
            AppSetting.Theme -> Options(state.themes, state.theme, { it.label() }) {
                onIntent(SettingsIntent.ThemeSelected(it))
            }
            AppSetting.Language -> Options(state.languages, state.language, { it.label() }) {
                onIntent(SettingsIntent.LanguageSelected(it))
            }
            AppSetting.DefaultCurrency -> {
                Text(
                    text = stringResource(Res.string.settings_default_currency_hint),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = PlazaSpacing.md),
                )
                Options(state.currencyCodes, state.currencyCode, { it }) {
                    onIntent(SettingsIntent.CurrencySelected(it))
                }
            }
        }
    }
}

@Composable
private fun <T> Options(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            OptionRow(text = label(option), selected = option == selected, onClick = { onSelect(option) })
        }
    }
}

/** The whole row is the touch target and announces its state. */
@Composable
private fun OptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = PlazaSpacing.md),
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
                isAppLockOn = true,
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
