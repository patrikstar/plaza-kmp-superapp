package io.github.patrikstar.plaza.feature.split.presentation.addmember

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.person.isEmailShaped
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MembershipRepository
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.feature.split.presentation.NameError
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.validateName
import kotlinx.coroutines.flow.take
import org.koin.core.annotation.InjectedParam

/**
 * Names already in the group are a snapshot taken when the sheet opens, like the expense form (ADR-018).
 *
 * The name works offline and the invitation doesn't (ADR-053). When only the invitation fails, the member is in the group, and
 * the sheet stays to try the email again.
 */
public class AddMemberViewModel internal constructor(
    @InjectedParam private val route: SplitRoute.MemberForm,
    private val repository: GroupRepository,
    private val membership: MembershipRepository,
    private val navigator: Navigator,
) : MviViewModel<AddMemberUiState, AddMemberIntent, AddMemberEffect>(AddMemberUiState()) {

    private val groupId = GroupId(route.groupId)

    /** `null` until they are added. */
    private var memberId: MemberId? = (route as? SplitRoute.InviteMember)?.let { MemberId(it.memberId) }
    private var takenNames: List<String> = emptyList()
    private var nameTouched = false
    private var isSaving = false

    init {
        repository.observeGroupDetails(groupId).take(1).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { details ->
                val invited = details?.activeMembers?.firstOrNull { it.id == memberId }
                if (details == null || (memberId != null && invited == null)) {
                    showNotFound()
                } else {
                    takenNames = details.activeMembers.filterNot { it.isMe }.map { it.name }
                    updateForm { copy(isLoading = false, invitedName = invited?.name) }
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
            is AddMemberIntent.EmailChanged -> updateForm { copy(email = intent.email, emailError = null) }
            AddMemberIntent.SaveClicked -> save()
            AddMemberIntent.CloseClicked -> navigator.back()
        }
    }

    private fun save() {
        if (isSaving || currentState.isLoading) return
        nameTouched = true
        val email = currentState.email.trim()
        val emailError = validateEmail(email)
        updateForm { copy(emailError = emailError) }
        if (emailError != null || nameErrorOf(currentState) != null) return
        isSaving = true
        updateForm { this }
        launchWithLoading {
            try {
                memberOf(currentState.name.trim())
                    .flatMap { if (email.isEmpty()) Outcome.Success(Unit) else membership.invite(groupId, it, email) }
                    .onSuccess { navigator.back() }
                    .onError(::showSaveError)
            } finally {
                isSaving = false
                updateForm { this }
            }
        }
    }

    /** Adds them, unless that is done. */
    private suspend fun memberOf(name: String): Outcome<MemberId> =
        memberId?.let { Outcome.Success(it) } ?: repository.addMember(groupId, name).onSuccess { added ->
            memberId = added
            // Only seen if the invitation fails.
            updateForm { copy(invitedName = name) }
        }

    private fun showSaveError(error: AppError) {
        val emailError = when (error.code) {
            SplitErrorCodes.PERSON_NOT_FOUND -> InviteEmailError.NoAccount
            SplitErrorCodes.PERSON_IN_GROUP -> InviteEmailError.InGroup
            // The group or the member was deleted meanwhile.
            CommonErrorCodes.NOT_FOUND -> return showNotFound()
            else -> return showError(error)
        }
        updateForm { copy(emailError = emailError) }
    }

    private fun validateEmail(email: String): InviteEmailError? = when {
        email.isEmpty() -> InviteEmailError.Required.takeIf { memberId != null }
        !email.isEmailShaped() -> InviteEmailError.InvalidFormat
        else -> null
    }

    private fun nameErrorOf(form: AddMemberUiState): NameError? =
        if (form.invitedName == null) validateName(form.name, takenNames) else null

    private fun updateForm(change: AddMemberUiState.() -> AddMemberUiState) {
        reduce {
            val form = change()
            val error = nameErrorOf(form)
            form.copy(
                nameError = error.takeIf { nameTouched },
                canSave = !form.isLoading && error == null && !isSaving,
            )
        }
    }
}
