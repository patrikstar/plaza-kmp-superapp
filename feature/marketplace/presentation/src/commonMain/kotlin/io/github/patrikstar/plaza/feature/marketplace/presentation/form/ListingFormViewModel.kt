package io.github.patrikstar.plaza.feature.marketplace.presentation.form

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.marketplace.domain.DraftPhoto
import io.github.patrikstar.plaza.feature.marketplace.domain.Listing
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingDraft
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingId
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingRules
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.toDomain
import io.github.patrikstar.plaza.feature.marketplace.presentation.toUi
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.flow
import org.koin.core.annotation.InjectedParam

/** A new listing, or changes to mine (ADR-050). Photos go to the server only together with the listing. */
public class ListingFormViewModel internal constructor(
    @InjectedParam private val route: MarketplaceRoute.Form,
    private val repository: MarketplaceRepository,
    private val navigator: Navigator,
) : MviViewModel<ListingFormUiState, ListingFormIntent, ListingFormEffect>(
    ListingFormUiState(
        isLoading = route.listingId != null,
        isEditing = route.listingId != null,
        maxPhotos = ListingRules.MAX_PHOTOS,
        currencies = ListingRules.currencies.map { it.code },
        currencyCode = ListingRules.currencies.first().code,
    ),
) {
    /** The same for every try, so a listing whose answer was lost isn't published twice. */
    private val id = ListingId(route.listingId ?: Uuid.random().toString())
    private var original = currentState.toContent()
    private var showsErrors = false
    private var isSaving = false

    init {
        if (route.listingId != null) {
            flow { emit(load()) }.observeScreenContent(
                onBack = { navigator.back() },
                onValue = { listing -> if (listing == null) showNotFound() else start(listing) },
            )
        }
    }

    override fun onIntent(intent: ListingFormIntent) {
        when (intent) {
            is ListingFormIntent.TextChanged -> change { with(intent.field, intent.text) }
            is ListingFormIntent.CurrencySelected -> change { copy(currencyCode = intent.currencyCode) }
            is ListingFormIntent.CategorySelected -> change { copy(category = intent.category) }
            is ListingFormIntent.ConditionSelected -> change { copy(condition = intent.condition) }
            is ListingFormIntent.PhotosPicked -> addPhotos(intent)
            is ListingFormIntent.PhotoRemoved -> change { copy(photos = photos.filterNot { it.id == intent.photoId }) }
            is ListingFormIntent.CoverSelected -> change {
                copy(photos = photos.sortedByDescending { it.id == intent.photoId })
            }
            ListingFormIntent.SaveClicked -> save()
            ListingFormIntent.BackClicked ->
                if (currentState.hasChanges) showDialog(ListingFormDialog.ConfirmLeave) else navigator.back()
            ListingFormIntent.LeaveConfirmed -> navigator.back()
        }
    }

    /** `null` if it is gone, or isn't mine to change. */
    private suspend fun load(): Listing? {
        val answer = repository.listing(id)
        val isGone = answer is Outcome.Failure && answer.error.code == CommonErrorCodes.NOT_FOUND
        return if (isGone) null else answer.getOrThrow().takeIf { it.isMine }
    }

    private fun start(listing: Listing) {
        reduce {
            copy(
                isLoading = false,
                photos = listing.photos.map { FormPhoto.Published(it.id, it.previewUrl) },
                title = listing.title,
                descriptionText = listing.description,
                price = AmountParser.toInput(listing.price),
                currencyCode = listing.price.currency.code,
                category = listing.category.toUi(),
                condition = listing.condition.toUi(),
                city = listing.city,
            )
        }
        original = currentState.toContent()
    }

    private fun addPhotos(picked: ListingFormIntent.PhotosPicked) {
        val room = ListingRules.MAX_PHOTOS - currentState.photos.size
        change {
            copy(photos = photos + picked.photos.take(room).map { FormPhoto.New(Uuid.random().toString(), it) })
        }
        if (picked.photos.size > room) showDialog(ListingFormDialog.TooManyPhotos(ListingRules.MAX_PHOTOS))
        if (picked.unreadable > 0) showDialog(ListingFormDialog.PhotosUnreadable)
    }

    private fun change(transform: ListingFormUiState.() -> ListingFormUiState) = reduce {
        val changed = transform()
        changed.copy(
            errors = if (showsErrors) changed.findErrors() else emptyMap(),
            hasChanges = changed.toContent() != original,
        )
    }

    private fun save() {
        if (isSaving) return
        showsErrors = true
        change { this }
        currentState.errors.keys.minOrNull()?.let { emit(ListingFormEffect.FieldNeedsFixing(it)) }
        val draft = currentState.toDraft() ?: return
        isSaving = true
        launchWithLoading {
            try {
                repository.save(id, draft)
                    .onSuccess {
                        val isNew = route.listingId == null
                        if (isNew) navigator.replaceCurrent(MarketplaceRoute.Listing(id.value)) else navigator.back()
                    }
                    .onError { error ->
                        when (error.code) {
                            MarketplaceErrorCodes.ACCOUNT_NEEDED ->
                                showDialog(ListingFormDialog.AccountNeeded(draft.price.currency.code))
                            MarketplaceErrorCodes.LISTING_RESERVED -> showDialog(ListingFormDialog.Reserved)
                            else -> showError(error)
                        }
                    }
            } finally {
                isSaving = false
            }
        }
    }
}

/** What the user fills in, to tell whether anything has changed. */
private fun ListingFormUiState.toContent(): List<Any?> =
    listOf(photos.map { it.id }, title, descriptionText, price, currencyCode, category, condition, city)

private fun ListingFormUiState.with(field: ListingField, text: String) = when (field) {
    ListingField.Title -> copy(title = text)
    ListingField.Description -> copy(descriptionText = text)
    ListingField.Price -> copy(price = text)
    ListingField.City -> copy(city = text)
    ListingField.Photos, ListingField.Category -> this
}

private fun ListingFormUiState.parsePrice(): AmountParseResult {
    val parsed = AmountParser.parse(price, ListingRules.currencies.first { it.code == currencyCode })
    val isTooLarge = parsed is AmountParseResult.Valid && parsed.money.amountMinor > ListingRules.MAX_PRICE_MINOR
    return if (isTooLarge) AmountParseResult.Invalid(AmountInputError.TooLarge) else parsed
}

private fun ListingFormUiState.findErrors(): Map<ListingField, ListingFieldError> = buildMap {
    if (photos.isEmpty()) put(ListingField.Photos, ListingFieldError.Required)
    if (category == null) put(ListingField.Category, ListingFieldError.Required)
    textError(title, ListingRules.MAX_TITLE_LENGTH)?.let { put(ListingField.Title, it) }
    textError(descriptionText, ListingRules.MAX_DESCRIPTION_LENGTH)?.let { put(ListingField.Description, it) }
    textError(city, ListingRules.MAX_CITY_LENGTH)?.let { put(ListingField.City, it) }
    (parsePrice() as? AmountParseResult.Invalid)?.let { put(ListingField.Price, it.error.toFieldError()) }
}

private fun textError(text: String, maxLength: Int): ListingFieldError? = when {
    text.isBlank() -> ListingFieldError.Required
    text.trim().length > maxLength -> ListingFieldError.TooLong
    else -> null
}

private fun AmountInputError.toFieldError() = when (this) {
    AmountInputError.Required -> ListingFieldError.Required
    AmountInputError.InvalidFormat -> ListingFieldError.AmountFormat
    AmountInputError.TooManyFractionDigits -> ListingFieldError.AmountTooPrecise
    AmountInputError.NotPositive -> ListingFieldError.AmountNotPositive
    AmountInputError.TooLarge -> ListingFieldError.AmountTooLarge
}

/** `null` while something is missing or wrong. */
private fun ListingFormUiState.toDraft(): ListingDraft? {
    if (findErrors().isNotEmpty()) return null
    val price: Money = (parsePrice() as? AmountParseResult.Valid)?.money ?: return null
    return ListingDraft(
        title = title.trim(),
        description = descriptionText.trim(),
        price = price,
        category = category?.toDomain() ?: return null,
        condition = condition.toDomain(),
        city = city.trim(),
        photos = photos.map { photo ->
            when (photo) {
                is FormPhoto.Published -> DraftPhoto.Kept(photo.id)
                is FormPhoto.New -> DraftPhoto.New(photo.id, photo.picture.full, photo.picture.preview)
            }
        },
    )
}
