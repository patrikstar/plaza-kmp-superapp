package io.github.patrikstar.plaza.feature.subscriptions.presentation.form

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.subscriptions.presentation.BillingPeriodUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ProblemUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ServiceMarkUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.SubscriptionCategoryUi

/**
 * @property mark of the service it is; `null` when it is added by hand.
 * @property cards mine in the chosen currency; `null` until they are known.
 * @property cardId the one that pays; `null` when Plaza only reminds.
 * @property problem of the last payment.
 * @property nameError shown from the first try to save on, and follows the typing after it, like the other errors.
 * @property hasChanges leaving would lose something, so it is asked about.
 */
public data class SubscriptionFormUiState(
    val isLoading: Boolean = true,
    val isEditing: Boolean = false,
    val mark: ServiceMarkUi? = null,
    val name: String = "",
    val amount: String = "",
    val currencyCode: String = "",
    val currencies: List<String> = emptyList(),
    val period: BillingPeriodUi = BillingPeriodUi.Month,
    val firstOn: FormDate? = null,
    val category: SubscriptionCategoryUi = SubscriptionCategoryUi.Other,
    val cards: List<CardItem>? = null,
    val cardId: String? = null,
    val problem: ProblemUi? = null,
    val nameError: SubscriptionNameError? = null,
    val amountError: AmountInputError? = null,
    val isDateOutOfRange: Boolean = false,
    val hasChanges: Boolean = false,
)

/** @property epochDay for the date picker. @property month `1..12`. */
public data class FormDate(val epochDay: Long, val day: Int, val month: Int, val year: Int)

/** @property number masked. @property name what I call it. */
public data class CardItem(val id: String, val number: String, val name: String?)

public enum class SubscriptionNameError { Required, TooLong }

public sealed interface SubscriptionFormIntent {
    public data class NameChanged(val name: String) : SubscriptionFormIntent
    public data class AmountChanged(val amount: String) : SubscriptionFormIntent
    public data class CurrencySelected(val currencyCode: String) : SubscriptionFormIntent
    public data class PeriodSelected(val period: BillingPeriodUi) : SubscriptionFormIntent
    public data class FirstDaySelected(val epochDay: Long) : SubscriptionFormIntent
    public data class CategorySelected(val category: SubscriptionCategoryUi) : SubscriptionFormIntent

    /** @property cardId `null` turns paying off. */
    public data class CardSelected(val cardId: String?) : SubscriptionFormIntent
    public data object SaveClicked : SubscriptionFormIntent
    public data object RemoveClicked : SubscriptionFormIntent
    public data object RemoveConfirmed : SubscriptionFormIntent
    public data object BackClicked : SubscriptionFormIntent
    public data object LeaveConfirmed : SubscriptionFormIntent
}

public sealed interface SubscriptionFormEffect {
    /** The name or the amount at the top is wrong, and may be out of sight. */
    public data object ScrollToTop : SubscriptionFormEffect
}

public sealed interface SubscriptionFormDialog : ScreenDialog.FeatureDialog {
    public data class ConfirmRemove(val name: String) : SubscriptionFormDialog
    public data object ConfirmLeave : SubscriptionFormDialog

    /** The card is gone since the form was opened. */
    public data object CardUnusable : SubscriptionFormDialog
}
