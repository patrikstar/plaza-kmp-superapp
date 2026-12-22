package io.github.patrikstar.plaza.feature.kyc.presentation.status

/** How far my application is (ADR-037). */
public data class KycStatusUiState(
    /** `null` while loading. */
    val status: KycStatusUi? = null,
    val fullName: String = "",
    /** The document's last digits, once it is approved. */
    val documentEnding: String = "",
)

public enum class KycStatusUi {
    NotStarted,

    /** Some steps are filled in. */
    Started,
    InReview,
    Approved,

    /** The document couldn't be confirmed. */
    Rejected,
}

public sealed interface KycStatusIntent {
    /** Starts, continues or corrects the application. */
    public data object FillInClicked : KycStatusIntent

    public data object OpenBankClicked : KycStatusIntent

    public data object BackClicked : KycStatusIntent
}

public sealed interface KycStatusEffect
