package io.github.patrikstar.plaza.feature.marketplace.presentation.form

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi

/**
 * @property isLoading only for a listing that exists.
 * @property photos the first is the cover.
 * @property descriptionText not just `description`: every Objective-C object has one already, so Swift would get another name.
 * @property category `null` until one is chosen.
 * @property errors shown from the first try to publish on, and follow the typing after it.
 * @property hasChanges leaving would lose something, so it is asked about.
 */
public data class ListingFormUiState(
    val isLoading: Boolean = false,
    val isEditing: Boolean = false,
    val photos: List<FormPhoto> = emptyList(),
    val maxPhotos: Int = 0,
    val title: String = "",
    val descriptionText: String = "",
    val price: String = "",
    val currencyCode: String = "",
    val currencies: List<String> = emptyList(),
    val category: CategoryUi? = null,
    val condition: ConditionUi = ConditionUi.Used,
    val city: String = "",
    val errors: Map<ListingField, ListingFieldError> = emptyMap(),
    val hasChanges: Boolean = false,
) {
    val canAddPhotos: Boolean get() = photos.size < maxPhotos
}

public sealed interface FormPhoto {
    public val id: String

    /** The listing has it already. */
    public data class Published(override val id: String, val previewUrl: String) : FormPhoto

    /** Goes to the server with the listing. */
    public data class New(override val id: String, val picture: PickedPhoto) : FormPhoto
}

/** A photo from this device as two JPEGs, small enough for the server and without the place where it was taken. */
public class PickedPhoto(public val full: ByteArray, public val preview: ByteArray)

/** In the order of the screen: the first one that is wrong is shown first. */
public enum class ListingField { Photos, Title, Description, Price, Category, City }

public enum class ListingFieldError {
    Required,
    TooLong,
    AmountFormat,
    AmountTooPrecise,
    AmountNotPositive,
    AmountTooLarge,
}

public sealed interface ListingFormIntent {
    /** @property field one that is typed: the title, the description, the price or the city. */
    public data class TextChanged(val field: ListingField, val text: String) : ListingFormIntent
    public data class CurrencySelected(val currencyCode: String) : ListingFormIntent
    public data class CategorySelected(val category: CategoryUi) : ListingFormIntent
    public data class ConditionSelected(val condition: ConditionUi) : ListingFormIntent

    /** @property unreadable how many more were picked, but aren't pictures this device can read. */
    public data class PhotosPicked(val photos: List<PickedPhoto>, val unreadable: Int) : ListingFormIntent
    public data class PhotoRemoved(val photoId: String) : ListingFormIntent
    public data class CoverSelected(val photoId: String) : ListingFormIntent
    public data object SaveClicked : ListingFormIntent
    public data object BackClicked : ListingFormIntent
    public data object LeaveConfirmed : ListingFormIntent
}

public sealed interface ListingFormEffect {
    /** The listing can't be saved until this field is right, and it may be out of sight. */
    public data class FieldNeedsFixing(val field: ListingField) : ListingFormEffect
}

public sealed interface ListingFormDialog : ScreenDialog.FeatureDialog {
    /** The money for the listing would have nowhere to go. */
    public data class AccountNeeded(val currencyCode: String) : ListingFormDialog

    /** Somebody has just paid for the listing, so it stays as it is. */
    public data object Reserved : ListingFormDialog

    /** Some of the picked photos can't be read. */
    public data object PhotosUnreadable : ListingFormDialog

    /** More were picked than a listing may have. */
    public data class TooManyPhotos(val max: Int) : ListingFormDialog

    public data object ConfirmLeave : ListingFormDialog
}
