package io.github.patrikstar.plaza.feature.split.presentation.creategroup

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.validateName
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam

/** The currency starts as the default currency from Settings (ADR-025), if Split offers it. */
public class CreateGroupViewModel internal constructor(
    @InjectedParam private val route: SplitRoute.CreateGroup,
    private val repository: GroupRepository,
    settingsSource: AppSettingsSource,
    private val navigator: Navigator,
) : MviViewModel<CreateGroupUiState, CreateGroupIntent, CreateGroupEffect>(
    CreateGroupUiState(
        currencyCodes = supportedCurrencies.map { it.code },
        selectedCurrencyCode = supportedCurrencies.first().code,
    ),
) {

    private var nameTouched = false
    private var currencyTouched = false
    private var isSaving = false

    init {
        updateForm { this }
        viewModelScope.launch {
            val default = settingsSource.settings.first().defaultCurrency
            if (!currencyTouched && default in supportedCurrencies) {
                updateForm { copy(selectedCurrencyCode = default.code) }
            }
        }
    }

    override fun onIntent(intent: CreateGroupIntent) {
        when (intent) {
            is CreateGroupIntent.NameChanged -> {
                nameTouched = true
                updateForm { copy(name = intent.name) }
            }
            is CreateGroupIntent.CurrencySelected -> {
                if (supportedCurrencies.any {
                        it.code == intent.code
                    }
                ) {
                    currencyTouched = true
                    updateForm { copy(selectedCurrencyCode = intent.code) }
                }
            }
            is CreateGroupIntent.MemberAdded -> addMember(intent.name)
            is CreateGroupIntent.MemberRemoved -> updateForm {
                copy(memberNames = memberNames.filterIndexed { index, _ -> index != intent.index })
            }
            CreateGroupIntent.SaveClicked -> save()
            CreateGroupIntent.CloseClicked -> navigator.back()
        }
    }

    /** I'm in the group under my own name, so "Dmytro" twice is fine: I show up as "You". */
    private fun addMember(name: String) {
        val error = validateName(name, takenNames = currentState.memberNames)
        reduce {
            copy(
                memberNames = if (error == null) memberNames + name.trim() else memberNames,
                memberNameError = error,
            )
        }
    }

    private fun save() {
        if (isSaving) return
        val form = currentState
        if (validateName(form.name) != null) {
            nameTouched = true
            updateForm { this }
            return
        }
        val group = NewGroup(
            name = form.name.trim(),
            currency = supportedCurrencies.first { it.code == form.selectedCurrencyCode },
            otherMemberNames = form.memberNames,
        )
        isSaving = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.createGroup(group)
                    .onSuccess { id ->
                        navigator.back()
                        navigator.navigate(
                            route.payment?.let { SplitRoute.AddExpense(id.value, it) }
                                ?: SplitRoute.GroupDetails(id.value),
                        )
                    }
                    .onError(::showError)
            } finally {
                isSaving = false
                updateForm { this }
            }
        }
    }

    private fun updateForm(change: CreateGroupUiState.() -> CreateGroupUiState) {
        reduce {
            val form = change()
            val nameError = validateName(form.name)
            form.copy(
                nameError = nameError.takeIf { nameTouched },
                canSave = nameError == null && !isSaving,
            )
        }
    }

    private companion object {
        /** Until the server sends the list (ADR-001: UAH first). */
        val supportedCurrencies = listOf(Currency.UAH, Currency.EUR, Currency.USD)
    }
}
