package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.accounts.presentation.CardFace
import io.github.patrikstar.plaza.feature.accounts.presentation.history.RecentTransaction
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus

/** My accounts and cards as [slides], and the mini-apps under them (ADR-041). Balances are formatted. */
public data class OverviewUiState(
    val isLoading: Boolean = true,
    /** The full name; `null` for the moment until it is read from the device. */
    val userName: String? = null,
    val partOfDay: PartOfDay = PartOfDay.Morning,
    /** There from the start: they don't wait for the bank. */
    val miniApps: List<MiniAppItem> = emptyList(),
    /**
     * Every account, [OverviewSlide.OpenAccount] while there is a currency without one, every card in the order of the
     * accounts, and [OverviewSlide.IssueCard]. Empty without accounts, apart from [OverviewSlide.OpenAccount].
     */
    val slides: List<OverviewSlide> = emptyList(),
    /** The bank opens accounts only for people it knows (ADR-037). `null` while that isn't known. */
    val identity: IdentityStatus? = null,
    val hasClosedAccounts: Boolean = false,
    /** Under the slider, not in it (ADR-055). */
    val savings: List<SavingsItem> = emptyList(),
    /** There is a currency with a current account and without savings. */
    val canOpenSavings: Boolean = false,
    /** The ones that aren't repaid. */
    val loans: List<LoanItem> = emptyList(),
    /** The ones that wait for the bank's answer, or for mine. */
    val loanApplications: List<LoanApplicationItem> = emptyList(),
    /** The money needs a current account. */
    val canGetLoan: Boolean = false,
) {
    /** How the app addresses the user. */
    val firstName: String? get() = userName?.trim()?.substringBefore(' ')

    val canTransfer: Boolean get() = slides.count { it is OverviewSlide.Account } + savings.size > 1

    /** A card needs an account, so without accounts there is nothing at all. */
    val isEmpty: Boolean get() = !isLoading && slides.none { it is OverviewSlide.Account }
}

/** [id] is `MiniApp.id`: each UI looks up the title and the icon by it. [badge] is the number on the icon, none for `0`. */
public data class MiniAppItem(val id: String, val badge: Int = 0)

/** [rate] is what they earn a year (`10%`). */
public data class SavingsItem(val accountId: String, val name: String, val rate: String, val balance: String)

/** @property due everything that should have been paid by now, or else the next payment; [on] is the day of its first one. */
public data class LoanItem(
    val id: String,
    val owed: String,
    val due: String,
    val on: DateUi,
    val status: LoanItemStatus,
)

public enum class LoanItemStatus { OnSchedule, DueToday, Overdue }

/** @property amount what I asked for, or what the bank offers instead ([isOffer]). */
public data class LoanApplicationItem(val id: String, val amount: String, val isOffer: Boolean)

/** One page of the slider on the main screen. [key] is stable: the page in front stays when others come or go. */
public sealed interface OverviewSlide {
    public val key: String

    /** What Transfer and Send start from while this page is in front; `null` leaves it to them. */
    public val accountId: String?

    /** The newest lines to show under the page; `null` until they are read, empty when there are none. */
    public val recent: List<RecentTransaction>?

    /** [iban] is shortened (`UA90 … 6789`). */
    public data class Account(
        override val accountId: String,
        val name: String,
        val iban: String,
        val balance: String,
        val currencyCode: String,
        override val recent: List<RecentTransaction>? = null,
    ) : OverviewSlide {
        override val key: String get() = "account-$accountId"
    }

    /** The way to one more account, after the last one. */
    public data object OpenAccount : OverviewSlide {
        override val key: String get() = "open-account"
        override val accountId: String? get() = null
        override val recent: List<RecentTransaction>? get() = null
    }

    /** A card with the account it spends from. The money is the account's, so there is no balance here. */
    public data class Card(
        val face: CardFace,
        override val accountId: String,
        val accountName: String,
        val currencyCode: String,
        override val recent: List<RecentTransaction>? = null,
    ) : OverviewSlide {
        override val key: String get() = "card-${face.id}"
    }

    /** The way to one more card, after the last one; an account has none of its own when it is opened. */
    public data object IssueCard : OverviewSlide {
        override val key: String get() = "issue-card"
        override val accountId: String? get() = null
        override val recent: List<RecentTransaction>? get() = null
    }
}

public sealed interface OverviewIntent {
    /** The screen is in front of the user again, maybe at another time of the day. */
    public data object Resumed : OverviewIntent

    /**
     * An account opens its history, a card its details, [OverviewSlide.OpenAccount] what a new account needs,
     * [OverviewSlide.IssueCard] the form for a card.
     */
    public data class SlideClicked(val key: String) : OverviewIntent

    /** Everything of which the slide shows the newest: the account's history, or what the card paid. */
    public data class AllRecentClicked(val key: String) : OverviewIntent

    /** Opens the payment to a person, or else the same as [AllRecentClicked]. */
    public data class RecentClicked(val key: String, val transactionId: String) : OverviewIntent

    /** The first account. Leads to the identity check first, as long as it isn't passed. */
    public data object OpenAccountClicked : OverviewIntent

    /** Opens their history. */
    public data class SavingsClicked(val accountId: String) : OverviewIntent

    public data object OpenSavingsClicked : OverviewIntent

    public data class LoanClicked(val id: String) : OverviewIntent

    public data class LoanApplicationClicked(val id: String) : OverviewIntent

    public data object GetLoanClicked : OverviewIntent

    /** From the account of the slide in front ([OverviewSlide.accountId]). */
    public data class TransferClicked(val fromAccountId: String?) : OverviewIntent

    /** Money to another person (ADR-030), from the account of the slide in front. */
    public data class SendClicked(val fromAccountId: String?) : OverviewIntent

    public data object ClosedAccountsClicked : OverviewIntent

    public data class MiniAppClicked(val id: String) : OverviewIntent

    public data object ProfileClicked : OverviewIntent
}

public sealed interface OverviewEffect
