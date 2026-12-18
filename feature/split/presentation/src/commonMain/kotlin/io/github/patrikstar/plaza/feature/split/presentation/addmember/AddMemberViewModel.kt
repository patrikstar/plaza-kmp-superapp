package io.github.patrikstar.plaza.feature.split.presentation.addmember

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.validateName
import kotlinx.coroutines.flow.take
import org.koin.core.annotation.InjectedParam

/** Names already in the group are a snapshot taken when the sheet opens, like the expense form (ADR-018). */
public class AddMemberViewModel internal constructor(
    @InjectedParam private val groupId: String,
    private val repository: GroupRepository,
    private val navigator: Navigator,
) : MviViewModel<AddMemberUiState, AddMemberIntent, AddMemberEffect>(AddMemberUiState()) {

    private var takenNames: List<String> = emptyList()
    private var nameTouched = false
    private var isSaving = false

    init {
        repository.observeGroupDetails(GroupId(groupId)).take(1).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { details ->
                if (details == null) {
                    showNotFound()
                } else {
                    takenNames = details.activeMembers.filterNot { it.isMe }.map { it.name }
                    updateForm { copy(isLoading = false) }
                }
            },
        )
    }

    override fun onIntent(intent: AddMemberIntent) {
        when (intent) {
            is AddMemberIntent.NameChanged -> {
                nameTouched = true
                updateForm { copy(name = intent.name) }
            }
            AddMemberIntent.SaveClicked -> save()
            AddMemberIntent.CloseClicked -> navigator.back()
        }
    }

    private fun save() {
        if (isSaving || currentState.isLoading) return
        nameTouched = true
        if (validateName(currentState.name, takenNames) != null) {
            updateForm { this }
            return
        }
        isSaving = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.addMember(GroupId(groupId), currentState.name.trim())
                    .onSuccess { navigator.back() }
                    .onError { error ->
                        val groupWasDeleted = error.code == CommonErrorCodes.NOT_FOUND
                        if (groupWasDeleted) showNotFound() else showError(error)
                    }
            } finally {
                isSaving = false
                updateForm { this }
            }
        }
    }

    private fun updateForm(change: AddMemberUiState.() -> AddMemberUiState) {
        reduce {
            val form = change()
            val error = validateName(form.name, takenNames)
            form.copy(
                nameError = error.takeIf { nameTouched },
                canSave = !form.isLoading && error == null && !isSaving,
            )
        }
    }
}
