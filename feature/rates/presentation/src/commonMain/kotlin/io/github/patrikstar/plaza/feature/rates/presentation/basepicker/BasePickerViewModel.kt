package io.github.patrikstar.plaza.feature.rates.presentation.basepicker

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.rates.domain.RatesCurrencies
import io.github.patrikstar.plaza.feature.rates.presentation.SelectedBaseCurrency
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The sheet that picks the base currency. Cancel leaves it as it was; Done selects and closes. */
public class BasePickerViewModel internal constructor(
    private val selectedBase: SelectedBaseCurrency,
    private val navigator: Navigator,
) : MviViewModel<BasePickerUiState, BasePickerIntent, BasePickerEffect>(
    BasePickerUiState(codes = RatesCurrencies.all.map { it.code }),
) {

    init {
        viewModelScope.launch {
            val current = selectedBase.base.first()
            // A tap that came first wins over the current base.
            reduce { if (selectedCode.isEmpty()) copy(selectedCode = current.code) else this }
        }
    }

    override fun onIntent(intent: BasePickerIntent) {
        when (intent) {
            is BasePickerIntent.CurrencyClicked -> {
                if (intent.code in currentState.codes) reduce { copy(selectedCode = intent.code) }
            }
            BasePickerIntent.DoneClicked -> {
                RatesCurrencies.byCode(currentState.selectedCode)?.let(selectedBase::select)
                navigator.back()
            }
            BasePickerIntent.CloseClicked -> navigator.back()
        }
    }
}
