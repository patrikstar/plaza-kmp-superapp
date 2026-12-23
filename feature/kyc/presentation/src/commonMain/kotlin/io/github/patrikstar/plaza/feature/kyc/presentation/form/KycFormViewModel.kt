package io.github.patrikstar.plaza.feature.kyc.presentation.form

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationRules
import io.github.patrikstar.plaza.feature.kyc.domain.DocumentType
import io.github.patrikstar.plaza.feature.kyc.domain.KycErrorCodes
import io.github.patrikstar.plaza.feature.kyc.domain.KycRepository
import io.github.patrikstar.plaza.feature.kyc.domain.PersonDetails
import io.github.patrikstar.plaza.feature.kyc.domain.PhotoKind
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** Opens at the first step that isn't finished: the draft is on the server, maybe from another device. */
public class KycFormViewModel internal constructor(
    private val repository: KycRepository,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<KycFormUiState, KycFormIntent, KycFormEffect>(KycFormUiState()) {

    private var details = PersonDetails()
    private var takenPhotos = emptySet<PhotoKind>()
    private var isStarted = false
    private var showsErrors = false
    private var isCorrecting = false
    private var isWorking = false

    init {
        repository.observeApplication().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { application ->
                takenPhotos = application.photos
                // Only the first draft: what the user types here is newer than any other. The country isn't typed.
                if (isStarted) {
                    details = details.copy(country = application.details.country)
                    show()
                } else {
                    start(application.details)
                }
            },
        )
    }

    override fun onIntent(intent: KycFormIntent) {
        when (intent) {
            is KycFormIntent.TextChanged -> change { with(intent.field, intent.text) }
            is KycFormIntent.DateSelected -> {
                val date = LocalDate.fromEpochDays(intent.epochDay)
                change {
                    when (intent.field) {
                        KycField.BirthDate -> copy(birthDate = date)
                        KycField.DocumentExpiresOn -> copy(documentExpiresOn = date)
                        else -> this
                    }
                }
            }
            is KycFormIntent.DocumentTypeSelected -> {
                val type = intent.type.toDomain()
                // The server deletes them, too, when it gets the new type.
                if (type != details.documentType) takenPhotos = takenPhotos intersect setOf(PhotoKind.Selfie)
                change { copy(documentType = type) }
            }
            is KycFormIntent.PhotoClicked -> reduce { copy(camera = intent.kind) }
            is KycFormIntent.PhotoConfirmed -> savePhoto(intent.jpeg)
            is KycFormIntent.CurrencySelected -> change {
                copy(currency = ApplicationRules.CURRENCIES.firstOrNull { it.code == intent.currencyCode } ?: currency)
            }
            is KycFormIntent.ConsentChanged -> reduce { copy(hasConsent = intent.isGiven) }
            is KycFormIntent.EditClicked -> {
                isCorrecting = true
                open(intent.step)
            }
            KycFormIntent.ContinueClicked -> if (currentState.step == KycStep.Review) send() else saveStep()
            KycFormIntent.BackClicked -> back()
        }
    }

    /** Until the user goes on with it, a suggestion that follows the country. */
    private val shownCurrency: Currency
        get() = details.currency ?: details.country?.currency ?: ApplicationRules.CURRENCIES.first()

    private fun start(draft: PersonDetails) {
        isStarted = true
        details = draft.copy(documentType = draft.documentType ?: DocumentType.IdCard)
        reduce { copy(isLoading = false) }
        // Of the draft, without the choice made above: that step wasn't seen yet.
        open(firstUnfinishedStep(draft) ?: KycStep.Review)
    }

    private fun saveStep() {
        val step = currentState.step
        showsErrors = true
        if (step == KycStep.Currency) details = details.copy(currency = shownCurrency)
        show()
        if (currentState.errors.isNotEmpty() || currentState.photos.any { it.isMissing }) return
        work {
            repository.saveDraft(details.trimmed())
                .onSuccess { open(if (isCorrecting) KycStep.Review else KycStep.entries[step.ordinal + 1]) }
                .onError(::onFailure)
        }
    }

    private fun savePhoto(jpeg: ByteArray) {
        val kind = currentState.camera?.toDomain() ?: return
        work {
            // The draft first: if the server still had another type of document, the photo would be deleted with it later.
            repository.saveDraft(details.trimmed())
                .flatMap { repository.savePhoto(kind, jpeg) }
                .onSuccess {
                    takenPhotos += kind
                    reduce { copy(camera = null) }
                    show()
                }
                .onError(::onFailure)
        }
    }

    private fun send() {
        if (!currentState.canContinue) return
        firstUnfinishedStep(details.trimmed())?.let { step ->
            isCorrecting = true
            open(step, showsErrors = true)
            return
        }
        work {
            // Saved once more: Back leaves a corrected step without saving it.
            repository.saveDraft(details.trimmed())
                .flatMap { repository.submit() }
                .onSuccess { navigator.back() }
                .onError(::onFailure)
        }
    }

    private fun back() {
        val step = currentState.step
        when {
            currentState.camera != null -> reduce { copy(camera = null) }
            isCorrecting && step != KycStep.Review -> open(KycStep.Review)
            step == KycStep.Personal || currentState.isLoading -> navigator.back()
            else -> open(KycStep.entries[step.ordinal - 1])
        }
    }

    /** Sent from another device: the status screen shows how far it is. */
    private fun onFailure(error: AppError) {
        if (error.code == KycErrorCodes.NOT_EDITABLE) navigator.back() else showError(error)
    }

    private fun work(block: suspend () -> Unit) {
        if (isWorking) return
        isWorking = true
        launchWithLoading {
            try {
                block()
            } finally {
                isWorking = false
            }
        }
    }

    private fun open(step: KycStep, showsErrors: Boolean = false) {
        if (step == KycStep.Review) isCorrecting = false
        this.showsErrors = showsErrors
        reduce { copy(step = step) }
        show()
    }

    private fun change(transform: PersonDetails.() -> PersonDetails) {
        details = details.transform()
        show()
    }

    private fun show() {
        val shown = details
        reduce {
            copy(
                texts = KycField.entries.associateWith { shown.text(it) }.filterValues { it.isNotEmpty() },
                dates = buildMap {
                    shown.birthDate?.let { put(KycField.BirthDate, it.toUi()) }
                    shown.documentExpiresOn?.let { put(KycField.DocumentExpiresOn, it.toUi()) }
                },
                documentType = shown.documentType.toUi(),
                photos = shown.neededPhotos.map { kind ->
                    val isTaken = kind in takenPhotos
                    KycPhotoUi(kind.toUi(), isTaken, isMissing = showsErrors && step == KycStep.Photos && !isTaken)
                },
                countryCode = shown.country?.code.orEmpty(),
                currencyCode = shownCurrency.code,
                errors = if (showsErrors) {
                    shown.trimmed().errors(today()).filterKeys { it.step == step }
                } else {
                    emptyMap()
                },
            )
        }
    }

    private fun firstUnfinishedStep(details: PersonDetails): KycStep? =
        (details.errors(today()).keys.map { it.step } + listOfNotNull(KycStep.Photos.takeIf { lacksPhotos(details) }))
            .minOrNull()

    private fun lacksPhotos(details: PersonDetails): Boolean = !takenPhotos.containsAll(details.neededPhotos)
}

private val PersonDetails.neededPhotos: Set<PhotoKind>
    get() = ApplicationRules.photosWith(documentType ?: DocumentType.IdCard)

private fun PersonDetails.with(field: KycField, text: String): PersonDetails = when (field) {
    KycField.FirstName -> copy(firstName = text)
    KycField.LastName -> copy(lastName = text)
    KycField.TaxNumber -> copy(taxNumber = text)
    KycField.DocumentNumber -> copy(documentNumber = text)
    KycField.City -> copy(city = text)
    KycField.Street -> copy(street = text)
    KycField.PostalCode -> copy(postalCode = text)
    KycField.BirthDate, KycField.DocumentType, KycField.DocumentExpiresOn, KycField.Currency -> this
}

private fun PersonDetails.text(field: KycField): String = when (field) {
    KycField.FirstName -> firstName
    KycField.LastName -> lastName
    KycField.TaxNumber -> taxNumber
    KycField.DocumentNumber -> documentNumber
    KycField.City -> city
    KycField.Street -> street
    KycField.PostalCode -> postalCode
    KycField.BirthDate, KycField.DocumentType, KycField.DocumentExpiresOn, KycField.Currency -> ""
}

/** People type spaces into numbers, and a passport's letters in lower case. */
private fun PersonDetails.trimmed() = copy(
    firstName = firstName.trim(),
    lastName = lastName.trim(),
    taxNumber = taxNumber.filterNot(Char::isWhitespace),
    documentNumber = documentNumber.filterNot(Char::isWhitespace).uppercase(),
    city = city.trim(),
    street = street.trim(),
    postalCode = postalCode.trim(),
)

private fun KycDocumentType.toDomain() = when (this) {
    KycDocumentType.IdCard -> DocumentType.IdCard
    KycDocumentType.Passport -> DocumentType.Passport
}

private fun DocumentType?.toUi() = when (this) {
    DocumentType.Passport -> KycDocumentType.Passport
    DocumentType.IdCard, null -> KycDocumentType.IdCard
}

private fun KycPhotoKind.toDomain() = when (this) {
    KycPhotoKind.DocumentFront -> PhotoKind.DocumentFront
    KycPhotoKind.DocumentBack -> PhotoKind.DocumentBack
    KycPhotoKind.Selfie -> PhotoKind.Selfie
}

private fun PhotoKind.toUi() = when (this) {
    PhotoKind.DocumentFront -> KycPhotoKind.DocumentFront
    PhotoKind.DocumentBack -> KycPhotoKind.DocumentBack
    PhotoKind.Selfie -> KycPhotoKind.Selfie
}

private fun LocalDate.toUi() = KycDateUi(epochDay = toEpochDays(), year = year, month = month.number, day = day)
