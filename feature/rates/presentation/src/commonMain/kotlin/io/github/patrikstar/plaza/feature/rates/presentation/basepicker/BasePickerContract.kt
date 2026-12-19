package io.github.patrikstar.plaza.feature.rates.presentation.basepicker

/** [codes] in the order shown; [selectedCode] is checked and saved on Done. */
public data class BasePickerUiState(
    val codes: List<String> = emptyList(),
    val selectedCode: String = "",
)

public sealed interface BasePickerIntent {
    public data class CurrencyClicked(val code: String) : BasePickerIntent

    public data object DoneClicked : BasePickerIntent

    public data object CloseClicked : BasePickerIntent
}

public sealed interface BasePickerEffect
