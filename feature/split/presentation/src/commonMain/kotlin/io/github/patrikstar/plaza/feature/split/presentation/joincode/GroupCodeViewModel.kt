package io.github.patrikstar.plaza.feature.split.presentation.joincode

import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.JoinCodeRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import org.koin.core.annotation.InjectedParam

/** Every visit makes a new code: the server keeps no secret that it could show again (ADR-053). */
public class GroupCodeViewModel internal constructor(
    @InjectedParam private val groupId: String,
    private val repository: GroupRepository,
    private val codes: JoinCodeRepository,
    private val navigator: Navigator,
) : MviViewModel<GroupCodeUiState, GroupCodeIntent, GroupCodeEffect>(GroupCodeUiState()) {

    init {
        flow { emit(loadState()) }.observeScreenContent(
            onBack = { navigator.back() },
            onValue = { loaded -> if (loaded == null) showNotFound() else reduce { loaded } },
        )
    }

    override fun onIntent(intent: GroupCodeIntent) {
        when (intent) {
            GroupCodeIntent.BackClicked -> navigator.back()
            GroupCodeIntent.TurnOffClicked -> if (currentState.canTurnOff) showDialog(GroupCodeDialog.ConfirmTurnOff)
            GroupCodeIntent.TurnOffConfirmed -> turnOff()
        }
    }

    private suspend fun loadState(): GroupCodeUiState? {
        val details = repository.observeGroupDetails(GroupId(groupId)).first() ?: return null
        return GroupCodeUiState(
            isLoading = false,
            groupName = details.group.name,
            link = codes.create(details.group.id).getOrThrow().link,
            canTurnOff = details.isMine,
        )
    }

    private fun turnOff() {
        dismiss<GroupCodeDialog.ConfirmTurnOff>()
        launchWithLoading {
            codes.turnOff(GroupId(groupId)).onSuccess { navigator.back() }.onError(::showError)
        }
    }
}
