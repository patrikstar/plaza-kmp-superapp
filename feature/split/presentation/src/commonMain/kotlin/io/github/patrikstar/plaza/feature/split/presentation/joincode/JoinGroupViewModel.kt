package io.github.patrikstar.plaza.feature.split.presentation.joincode

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.JoinCode
import io.github.patrikstar.plaza.feature.split.domain.JoinCodeRepository
import io.github.patrikstar.plaza.feature.split.domain.JoinOffer
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import kotlinx.coroutines.flow.flow
import org.koin.core.annotation.InjectedParam

/** Scanning doesn't join by itself (ADR-053): this shows where the code leads and asks who I am there. */
public class JoinGroupViewModel internal constructor(
    @InjectedParam code: String,
    private val codes: JoinCodeRepository,
    private val navigator: Navigator,
) : MviViewModel<JoinGroupUiState, JoinGroupIntent, JoinGroupEffect>(JoinGroupUiState()) {

    private val code = JoinCode(code)
    private var isJoining = false

    init {
        load()
    }

    override fun onIntent(intent: JoinGroupIntent) {
        when (intent) {
            JoinGroupIntent.BackClicked -> navigator.back()
            is JoinGroupIntent.Chosen -> reduce { copy(choice = intent.choice, isNameTaken = false) }
            JoinGroupIntent.JoinClicked -> if (currentState.canJoin) join()
        }
    }

    private fun load() {
        flow { emit(open()) }.observeScreenContent(
            onBack = { navigator.back() },
            onValue = { opened ->
                when (opened) {
                    Opened.Ended -> showEnded()
                    is Opened.MyGroup -> openGroup(opened.id)
                    is Opened.Offer -> show(opened.offer)
                }
            },
        )
    }

    private sealed interface Opened {
        data object Ended : Opened

        /** I am in it already, so there is nothing to ask. */
        data class MyGroup(val id: GroupId) : Opened
        data class Offer(val offer: JoinOffer) : Opened
    }

    private suspend fun open(): Opened {
        val result = codes.open(code)
        val hasEnded = result is Outcome.Failure && result.error.code == SplitErrorCodes.CODE_ENDED
        if (hasEnded) return Opened.Ended
        val offer = result.getOrThrow()
        return if (offer.isMember) Opened.MyGroup(codes.join(code, name = null).getOrThrow()) else Opened.Offer(offer)
    }

    private fun openGroup(id: GroupId) = navigator.replaceCurrent(SplitRoute.GroupDetails(id.value))

    private fun show(offer: JoinOffer) = reduce {
        copy(
            isLoading = false,
            groupName = offer.groupName,
            invitedBy = offer.invitedBy,
            memberCount = offer.memberCount,
            names = offer.names.map { FreeNameItem(it.id.value, it.name) },
            choice = null,
        )
    }

    private fun showEnded() = reduce { copy(isLoading = false, hasEnded = true) }

    private fun join() {
        if (isJoining) return
        isJoining = true
        val name = (currentState.choice as? WhoAmI.Name)?.let { MemberId(it.memberId) }
        launchWithLoading {
            try {
                codes.join(code, name)
                    .onSuccess(::openGroup)
                    .onError(::showJoinError)
            } finally {
                isJoining = false
            }
        }
    }

    private fun showJoinError(error: AppError) {
        when (error.code) {
            SplitErrorCodes.CODE_ENDED -> showEnded()
            SplitErrorCodes.MEMBER_TAKEN -> {
                reduce { copy(isNameTaken = true) }
                load()
            }
            else -> showError(error)
        }
    }
}
