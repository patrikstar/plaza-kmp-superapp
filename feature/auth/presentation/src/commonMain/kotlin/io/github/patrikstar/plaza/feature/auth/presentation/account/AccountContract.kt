package io.github.patrikstar.plaza.feature.auth.presentation.account

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.auth.domain.Profile
import io.github.patrikstar.plaza.feature.auth.domain.ProfileField
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AccountIdentity
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.auth.presentation.signup.BirthDateUi
import io.github.patrikstar.plaza.feature.auth.presentation.signup.toUi
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber

/** Who the user is, what they said about themselves, and the ways out: signing out and deleting the account. */
public data class AccountUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val email: String = "",
    /** Can be left, but there is no account to delete (ADR-040). */
    val isDemo: Boolean = false,
    /** `null` while it isn't known, e.g. offline. */
    val identity: AccountIdentity? = null,
    val profile: ProfileContent = ProfileContent.Loading,
)

/** Only the server has it, so the page may be there without it (ADR-044). */
public sealed interface ProfileContent {
    public data object Loading : ProfileContent

    public data object Unavailable : ProfileContent

    /**
     * What an older account was never asked for is `null`.
     *
     * @property phone as people read it, `+380 50 123 45 67`.
     * @property countryCode ISO 3166-1 alpha-2.
     * @property editable what a tap can change; the rest is locked since the identity check was sent.
     */
    public data class Loaded(
        val birthDate: BirthDateUi?,
        val countryCode: String?,
        val phone: String?,
        val editable: Set<ProfilePart>,
    ) : ProfileContent {
        val isAnythingLocked: Boolean get() = editable.size < ProfilePart.entries.size

        /** Personal data must not get into a log. */
        override fun toString(): String = "Loaded"
    }
}

internal fun Profile.toContent(): ProfileContent.Loaded = ProfileContent.Loaded(
    birthDate = birthDate?.toUi(),
    countryCode = country?.code,
    phone = phone?.let(PhoneNumber::format),
    editable = ProfilePart.entries.filterTo(mutableSetOf(), ::canChange),
)

/** One of the two names may still be missing after the other was checked. */
internal fun Profile.canChange(part: ProfilePart): Boolean = when (part) {
    ProfilePart.Name -> ProfileField.FirstName in editable || ProfileField.LastName in editable
    ProfilePart.BirthDate -> ProfileField.BirthDate in editable
    ProfilePart.Country -> ProfileField.Country in editable
    ProfilePart.Phone -> ProfileField.Phone in editable
}

public sealed interface AccountIntent {
    public data class PartClicked(val part: ProfilePart) : AccountIntent

    /** Loads what is [ProfileContent.Unavailable] again. */
    public data object ProfileRetryClicked : AccountIntent

    /** Asks first: opens [AccountDialog.ConfirmSignOut]. */
    public data object SignOutClicked : AccountIntent

    /** The confirm button of [AccountDialog.ConfirmSignOut]; closes the dialog. */
    public data object SignOutConfirmed : AccountIntent

    public data object DeleteAccountClicked : AccountIntent
}

public sealed interface AccountDialog : ScreenDialog.FeatureDialog {
    /** Signing out erases what the app keeps on the device (ADR-034); a demo has nothing to lose, but it starts over. */
    public data class ConfirmSignOut(val isDemo: Boolean) : AccountDialog
}

public sealed interface AccountEffect
