package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_country_pick
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.designsystem.window.PlazaModalSheet
import io.github.patrikstar.plaza.core.designsystem.window.rememberPlazaSheetState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Looks like the text fields around it, but a tap opens the list of the countries Plaza serves (ADR-044).
 *
 * @param countryCode ISO 3166-1 alpha-2; `null` while none is chosen.
 */
@Composable
public fun PlazaCountryField(
    countryCode: String?,
    label: String,
    onSelect: (countryCode: String) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val name = countryCode?.let { PlazaStrings.countryName(it) }.orEmpty()
    Box(modifier) {
        PlazaTextField(
            value = name,
            onValueChange = {},
            label = label,
            // The box over it is the button; the field only draws.
            modifier = Modifier.focusProperties { canFocus = false }.clearAndSetSemantics {},
            errorText = errorText,
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable(
                    onClickLabel = stringResource(Res.string.plaza_country_pick),
                    role = Role.Button,
                    onClick = { isPicking = true },
                )
                .semantics {
                    contentDescription = if (name.isEmpty()) label else "$label, $name"
                    if (errorText != null) error(errorText)
                },
        )
    }
    if (isPicking) CountrySheet(label, countryCode, onSelect, onClose = { isPicking = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountrySheet(title: String, selected: String?, onSelect: (String) -> Unit, onClose: () -> Unit) {
    val sheet = rememberPlazaSheetState()
    val scope = rememberCoroutineScope()
    val hide: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
    PlazaModalSheet(onDismissRequest = onClose, sheetState = sheet) {
        PlazaSheetHeader(title = title, onCancel = hide, confirmText = null)
        PlazaCountryList(
            selectedCode = selected,
            onSelect = { code ->
                onSelect(code)
                hide()
            },
        )
    }
}

/** The countries Plaza serves, for a sheet that changes nothing else. */
@Composable
public fun PlazaCountryList(
    selectedCode: String?,
    onSelect: (countryCode: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val countries = PlazaStrings.countries
    // The list is longer than a phone: it opens with the selected country in sight, not at the top.
    val selectedIndex = countries.indexOfFirst { it.code == selectedCode }
    LazyColumn(
        modifier = modifier.selectableGroup(),
        state = rememberLazyListState((selectedIndex - ROWS_ABOVE_SELECTED).coerceAtLeast(0)),
        contentPadding = PaddingValues(bottom = PlazaSpacing.lg),
    ) {
        items(countries, key = { it.code }) { country ->
            CountryOption(country.name, isSelected = country.code == selectedCode) { onSelect(country.code) }
        }
    }
}

private const val ROWS_ABOVE_SELECTED = 3

@Composable
private fun CountryOption(name: String, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = PlazaSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row handles the click and announces the state; the button only draws it.
        RadioButton(
            selected = isSelected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = PlazaTheme.colors.brandPrimary),
        )
        Text(
            text = name,
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textPrimary,
            modifier = Modifier.padding(start = PlazaSpacing.sm),
        )
    }
}

@Preview
@Composable
private fun PlazaCountryFieldPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaCountryField(countryCode = null, label = "Country", onSelect = {}, errorText = "Pick a country")
    }
}
