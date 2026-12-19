package io.github.patrikstar.plaza.feature.rates.ui.basepicker

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.rates.presentation.basepicker.BasePickerIntent
import io.github.patrikstar.plaza.feature.rates.presentation.basepicker.BasePickerUiState
import io.github.patrikstar.plaza.feature.rates.presentation.basepicker.BasePickerViewModel
import io.github.patrikstar.plaza.feature.rates.ui.resources.Res
import io.github.patrikstar.plaza.feature.rates.ui.resources.base_picker_cancel
import io.github.patrikstar.plaza.feature.rates.ui.resources.base_picker_done
import io.github.patrikstar.plaza.feature.rates.ui.resources.base_picker_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Rendered inside the shell's bottom sheet (ADR-018): no scaffold. */
@Composable
public fun BasePickerRoute(
    modifier: Modifier = Modifier,
    viewModel: BasePickerViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BasePickerScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
}

@Composable
internal fun BasePickerScreen(
    state: BasePickerUiState,
    onIntent: (BasePickerIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.base_picker_title),
            cancelText = stringResource(Res.string.base_picker_cancel),
            onCancel = { onIntent(BasePickerIntent.CloseClicked) },
            confirmText = stringResource(Res.string.base_picker_done),
            onConfirm = { onIntent(BasePickerIntent.DoneClicked) },
        )
        LazyColumn(
            modifier = Modifier.selectableGroup(),
            contentPadding = PaddingValues(bottom = PlazaSpacing.lg),
        ) {
            items(state.codes, key = { it }) { code ->
                CurrencyOption(code, selected = code == state.selectedCode) {
                    onIntent(BasePickerIntent.CurrencyClicked(code))
                }
            }
        }
    }
}

@Composable
private fun CurrencyOption(code: String, selected: Boolean, onClick: () -> Unit) {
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
            text = code,
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textPrimary,
            modifier = Modifier.padding(start = PlazaSpacing.sm),
        )
    }
}

@Preview
@Composable
private fun BasePickerPreview() {
    PlazaTheme(darkTheme = true) {
        BasePickerScreen(
            state = BasePickerUiState(codes = listOf("EUR", "USD", "UAH", "GBP"), selectedCode = "UAH"),
            onIntent = {},
        )
    }
}
