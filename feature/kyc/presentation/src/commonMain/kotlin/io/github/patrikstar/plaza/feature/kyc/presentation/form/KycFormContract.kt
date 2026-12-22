package io.github.patrikstar.plaza.feature.kyc.presentation.form

import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationRules

/** The application, one [step] at a time (ADR-037). Every finished step is saved on the server. */
public data class KycFormUiState(
    val isLoading: Boolean = true,
    val step: KycStep = KycStep.Personal,
    val texts: Map<KycField, String> = emptyMap(),
    val dates: Map<KycField, KycDateUi> = emptyMap(),
    val documentType: KycDocumentType = KycDocumentType.IdCard,
    val currencies: List<String> = ApplicationRules.CURRENCIES.map { it.code },
    val currencyCode: String = "",
    /** Of this step, once the user tried to go on. */
    val errors: Map<KycField, KycFieldError> = emptyMap(),
    /** Agrees to the check; needed to send. */
    val hasConsent: Boolean = false,
) {
    val stepNumber: Int get() = step.ordinal + 1
    val stepCount: Int get() = KycStep.entries.size

    /** On the last step the application is sent, so it needs the consent. */
    val canContinue: Boolean get() = step != KycStep.Review || hasConsent

    public fun text(field: KycField): String = texts[field].orEmpty()
}

public enum class KycStep { Personal, Document, Address, Currency, Review }

public enum class KycField(internal val step: KycStep) {
    FirstName(KycStep.Personal),
    LastName(KycStep.Personal),
    BirthDate(KycStep.Personal),
    TaxNumber(KycStep.Personal),
    DocumentType(KycStep.Document),
    DocumentNumber(KycStep.Document),
    DocumentExpiresOn(KycStep.Document),
    Country(KycStep.Address),
    City(KycStep.Address),
    Street(KycStep.Address),
    PostalCode(KycStep.Address),
    Currency(KycStep.Currency),
}

public enum class KycFieldError {
    Required,
    TooLong,
    NotLatin,
    TaxNumberFormat,
    IdCardNumberFormat,
    PassportNumberFormat,
    TooYoung,
    DocumentExpired,
}

public enum class KycDocumentType { IdCard, Passport }

/** [month] `1..12`; [epochDay] (days since 1970-01-01) is what date pickers count in. */
public data class KycDateUi(val epochDay: Long, val year: Int, val month: Int, val day: Int)

public sealed interface KycFormIntent {
    /** Of a field that is typed. */
    public data class TextChanged(val field: KycField, val text: String) : KycFormIntent

    /** [KycField.BirthDate] or [KycField.DocumentExpiresOn]. */
    public data class DateSelected(val field: KycField, val epochDay: Long) : KycFormIntent

    public data class DocumentTypeSelected(val type: KycDocumentType) : KycFormIntent

    public data class CurrencySelected(val currencyCode: String) : KycFormIntent

    public data class ConsentChanged(val isGiven: Boolean) : KycFormIntent

    /** Corrects a step from the review; Continue then leads back there. */
    public data class EditClicked(val step: KycStep) : KycFormIntent

    /** The next step, or on the last one: send. */
    public data object ContinueClicked : KycFormIntent

    /** The previous step, or out of the form. */
    public data object BackClicked : KycFormIntent
}

public sealed interface KycFormEffect
