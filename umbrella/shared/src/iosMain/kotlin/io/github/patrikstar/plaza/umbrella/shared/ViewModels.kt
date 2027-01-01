package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.core.paging.PagedItems
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.presentation.card.CardDetailsViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.cardpayment.CardPaymentViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.closed.ClosedAccountsViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.history.AccountHistoryViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.accounts.presentation.issue.IssueCardViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.open.OpenAccountViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.lock.LockViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.PinGoal
import io.github.patrikstar.plaza.feature.applock.presentation.offer.LockOfferViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.pin.EnterPinViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.settings.LockSettingsViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.changepassword.ChangePasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword.ForgotPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.intro.IntroViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.newpassword.NewPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signin.SignInViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.VerifyCodeViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.bankimport.ImportFromBankViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.categories.CategoriesViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.categoryform.CategoryFormViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.expenseform.BudgetExpenseFormViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.month.MonthViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.ImportFromSplitViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.PickSplitGroupViewModel
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.chat.presentation.chats.ChatsViewModel
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationItem
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationViewModel
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatViewModel
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycFormViewModel
import io.github.patrikstar.plaza.feature.kyc.presentation.status.KycStatusViewModel
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationViewModel
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanViewModel
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.CheckoutViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedItem
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.mine.MyListingsViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrdersViewModel
import io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile.DeleteProfileViewModel
import io.github.patrikstar.plaza.feature.profile.presentation.editprofile.EditProfileViewModel
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileRoute
import io.github.patrikstar.plaza.feature.profile.presentation.profile.ProfileViewModel
import io.github.patrikstar.plaza.feature.rates.presentation.basepicker.BasePickerViewModel
import io.github.patrikstar.plaza.feature.rates.presentation.rates.RatesViewModel
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.addmember.AddMemberViewModel
import io.github.patrikstar.plaza.feature.split.presentation.choosegroup.ChooseGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.creategroup.CreateGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormViewModel
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.joincode.GroupCodeViewModel
import io.github.patrikstar.plaza.feature.split.presentation.joincode.JoinGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.joincode.ScanCodeViewModel
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.settleup.SettleUpViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.SubscriptionListViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.feature.subscriptions.presentation.services.ServicesViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.checkout.TicketCheckoutViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.order.TicketOrderViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.MyTicketsViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.search.SearchViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatsViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.trains.TrainsViewModel
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.PaymentDetailsViewModel
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransfer
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransferViewModel
import io.github.patrikstar.plaza.feature.transfers.presentation.send.SendMoneyViewModel
import io.github.patrikstar.plaza.feature.transfers.presentation.transfer.TransferViewModel
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.parameter.parametersOf

/**
 * Typed ViewModel factories for Swift (ADR-007): `ViewModels.shared.groups(store: store)`.
 * Swift gets a concrete type per screen and never sees Koin, generics or KClass.
 */
object ViewModels : KoinComponent {
    fun intro(store: ScreenViewModelStore): IntroViewModel = store.getOrCreate { get<IntroViewModel>() }

    fun signIn(store: ScreenViewModelStore): SignInViewModel = store.getOrCreate { get<SignInViewModel>() }

    fun signUp(store: ScreenViewModelStore): SignUpViewModel = store.getOrCreate { get<SignUpViewModel>() }

    /** Two runtime parameters → `@InjectedParam challengeId` and `purpose` of the ViewModel. */
    fun verifyCode(store: ScreenViewModelStore, route: AuthRoute.VerifyCode): VerifyCodeViewModel =
        store.getOrCreate(key = route.toString()) {
            get<VerifyCodeViewModel> { parametersOf(route.challengeId, route.purpose) }
        }

    fun forgotPassword(store: ScreenViewModelStore, route: AuthRoute.ForgotPassword): ForgotPasswordViewModel =
        store.getOrCreate(key = route.toString()) { get<ForgotPasswordViewModel> { parametersOf(route) } }

    /** Not `newPassword`: Objective-C has rules of its own for names with `new…`, so Swift would see `doNewPassword`. */
    fun choosePassword(store: ScreenViewModelStore, route: AuthRoute.NewPassword): NewPasswordViewModel =
        store.getOrCreate(key = route.toString()) { get<NewPasswordViewModel> { parametersOf(route) } }

    fun changePassword(store: ScreenViewModelStore): ChangePasswordViewModel =
        store.getOrCreate { get<ChangePasswordViewModel>() }

    fun profile(store: ScreenViewModelStore): ProfileViewModel = store.getOrCreate { get<ProfileViewModel>() }

    fun editProfile(store: ScreenViewModelStore, route: ProfileRoute.EditProfile): EditProfileViewModel =
        store.getOrCreate(key = route.toString()) { get<EditProfileViewModel> { parametersOf(route) } }

    fun deleteProfile(store: ScreenViewModelStore): DeleteProfileViewModel =
        store.getOrCreate { get<DeleteProfileViewModel>() }

    fun settings(store: ScreenViewModelStore): SettingsViewModel = store.getOrCreate { get<SettingsViewModel>() }

    fun groups(store: ScreenViewModelStore): GroupsViewModel = store.getOrCreate { get<GroupsViewModel>() }

    /** Runtime parameter → `@InjectedParam groupId` of the ViewModel. */
    fun groupDetails(store: ScreenViewModelStore, groupId: String): GroupDetailsViewModel =
        store.getOrCreate(key = groupId) { get<GroupDetailsViewModel> { parametersOf(groupId) } }

    /** The route (`AddExpense` or `EditExpense`) → `@InjectedParam route` of the ViewModel. */
    fun expenseForm(store: ScreenViewModelStore, route: SplitRoute.ExpenseForm): ExpenseFormViewModel =
        store.getOrCreate(key = route.toString()) { get<ExpenseFormViewModel> { parametersOf(route) } }

    fun chooseGroup(store: ScreenViewModelStore, route: SplitRoute.ChooseGroup): ChooseGroupViewModel =
        store.getOrCreate(key = route.toString()) { get<ChooseGroupViewModel> { parametersOf(route) } }

    fun createGroup(store: ScreenViewModelStore, route: SplitRoute.CreateGroup): CreateGroupViewModel =
        store.getOrCreate(key = route.toString()) { get<CreateGroupViewModel> { parametersOf(route) } }

    /** The route (`AddMember` or `InviteMember`) → `@InjectedParam route` of the ViewModel. */
    fun addMember(store: ScreenViewModelStore, route: SplitRoute.MemberForm): AddMemberViewModel =
        store.getOrCreate(key = route.toString()) { get<AddMemberViewModel> { parametersOf(route) } }

    /** The route → `@InjectedParam route` of the ViewModel. */
    fun settleUp(store: ScreenViewModelStore, route: SplitRoute.SettleUp): SettleUpViewModel =
        store.getOrCreate(key = route.toString()) { get<SettleUpViewModel> { parametersOf(route) } }

    fun groupCode(store: ScreenViewModelStore, groupId: String): GroupCodeViewModel =
        store.getOrCreate(key = groupId) { get<GroupCodeViewModel> { parametersOf(groupId) } }

    fun scanCode(store: ScreenViewModelStore): ScanCodeViewModel = store.getOrCreate { get<ScanCodeViewModel>() }

    fun joinGroup(store: ScreenViewModelStore, code: String): JoinGroupViewModel =
        store.getOrCreate(key = code) { get<JoinGroupViewModel> { parametersOf(code) } }

    fun applyForLoan(store: ScreenViewModelStore): ApplyForLoanViewModel =
        store.getOrCreate { get<ApplyForLoanViewModel>() }

    fun loanApplication(store: ScreenViewModelStore, route: LoansRoute.Application): LoanApplicationViewModel =
        store.getOrCreate(key = route.toString()) { get<LoanApplicationViewModel> { parametersOf(route) } }

    fun loan(store: ScreenViewModelStore, route: LoansRoute.Loan): LoanViewModel =
        store.getOrCreate(key = route.toString()) { get<LoanViewModel> { parametersOf(route) } }

    fun subscriptions(store: ScreenViewModelStore): SubscriptionListViewModel =
        store.getOrCreate { get<SubscriptionListViewModel>() }

    fun subscriptionServices(store: ScreenViewModelStore): ServicesViewModel =
        store.getOrCreate { get<ServicesViewModel>() }

    fun subscriptionForm(store: ScreenViewModelStore, route: SubscriptionsRoute.Form): SubscriptionFormViewModel =
        store.getOrCreate(key = route.toString()) { get<SubscriptionFormViewModel> { parametersOf(route) } }

    fun ticketSearch(store: ScreenViewModelStore): SearchViewModel = store.getOrCreate { get<SearchViewModel>() }

    fun trains(store: ScreenViewModelStore, route: TicketsRoute.Trains): TrainsViewModel =
        store.getOrCreate(key = route.toString()) { get<TrainsViewModel> { parametersOf(route) } }

    fun seats(store: ScreenViewModelStore, route: TicketsRoute.Seats): SeatsViewModel =
        store.getOrCreate(key = route.toString()) { get<SeatsViewModel> { parametersOf(route) } }

    fun ticketCheckout(store: ScreenViewModelStore, route: TicketsRoute.Checkout): TicketCheckoutViewModel =
        store.getOrCreate(key = route.toString()) { get<TicketCheckoutViewModel> { parametersOf(route) } }

    fun myTickets(store: ScreenViewModelStore): MyTicketsViewModel = store.getOrCreate { get<MyTicketsViewModel>() }

    fun ticketOrder(store: ScreenViewModelStore, route: TicketsRoute.Order): TicketOrderViewModel =
        store.getOrCreate(key = route.toString()) { get<TicketOrderViewModel> { parametersOf(route) } }

    fun marketplaceFeed(store: ScreenViewModelStore): FeedViewModel = store.getOrCreate { get<FeedViewModel>() }

    /** One per screen, like the ViewModel. */
    fun feedItems(viewModel: FeedViewModel): PagedItems<FeedItem> = PagedItems(viewModel.listings)

    fun listing(store: ScreenViewModelStore, route: MarketplaceRoute.Listing): ListingViewModel =
        store.getOrCreate(key = route.toString()) { get<ListingViewModel> { parametersOf(route) } }

    fun listingForm(store: ScreenViewModelStore, route: MarketplaceRoute.Form): ListingFormViewModel =
        store.getOrCreate(key = route.toString()) { get<ListingFormViewModel> { parametersOf(route) } }

    fun myListings(store: ScreenViewModelStore): MyListingsViewModel = store.getOrCreate { get<MyListingsViewModel>() }

    fun checkout(store: ScreenViewModelStore, route: MarketplaceRoute.Checkout): CheckoutViewModel =
        store.getOrCreate(key = route.toString()) { get<CheckoutViewModel> { parametersOf(route) } }

    fun orders(store: ScreenViewModelStore): OrdersViewModel = store.getOrCreate { get<OrdersViewModel>() }

    fun order(store: ScreenViewModelStore, route: MarketplaceRoute.Order): OrderViewModel =
        store.getOrCreate(key = route.toString()) { get<OrderViewModel> { parametersOf(route) } }

    fun bankOverview(store: ScreenViewModelStore): OverviewViewModel = store.getOrCreate { get<OverviewViewModel>() }

    fun cardDetails(store: ScreenViewModelStore, cardId: String): CardDetailsViewModel =
        store.getOrCreate(key = cardId) { get<CardDetailsViewModel> { parametersOf(cardId) } }

    fun accountHistory(store: ScreenViewModelStore, route: AccountsRoute.AccountHistory): AccountHistoryViewModel =
        store.getOrCreate(key = route.toString()) { get<AccountHistoryViewModel> { parametersOf(route) } }

    fun cardPayment(store: ScreenViewModelStore, transactionId: String): CardPaymentViewModel =
        store.getOrCreate(key = transactionId) { get<CardPaymentViewModel> { parametersOf(transactionId) } }

    /** The history itself: it isn't in the ViewModel's state. One per screen, like the ViewModel. */
    fun historyItems(viewModel: AccountHistoryViewModel): PagedItems<HistoryItem> = PagedItems(viewModel.history)

    fun openAccount(store: ScreenViewModelStore, kind: AccountKind): OpenAccountViewModel =
        store.getOrCreate { get<OpenAccountViewModel> { parametersOf(kind) } }

    fun issueCard(store: ScreenViewModelStore): IssueCardViewModel = store.getOrCreate { get<IssueCardViewModel>() }

    fun closedAccounts(store: ScreenViewModelStore): ClosedAccountsViewModel =
        store.getOrCreate { get<ClosedAccountsViewModel>() }

    fun transfer(store: ScreenViewModelStore, route: TransfersRoute.BetweenAccounts): TransferViewModel =
        store.getOrCreate(key = route.toString()) { get<TransferViewModel> { parametersOf(route) } }

    fun sendMoney(store: ScreenViewModelStore, route: TransfersRoute.SendMoney): SendMoneyViewModel =
        store.getOrCreate(key = route.toString()) { get<SendMoneyViewModel> { parametersOf(route) } }

    fun personTransfer(store: ScreenViewModelStore, target: PersonTransfer): PersonTransferViewModel =
        store.getOrCreate(key = target.toString()) { get<PersonTransferViewModel> { parametersOf(target) } }

    fun paymentDetails(store: ScreenViewModelStore, paymentId: String): PaymentDetailsViewModel =
        store.getOrCreate(key = paymentId) { get<PaymentDetailsViewModel> { parametersOf(paymentId) } }

    fun rates(store: ScreenViewModelStore): RatesViewModel = store.getOrCreate { get<RatesViewModel>() }

    fun ratesBasePicker(store: ScreenViewModelStore): BasePickerViewModel =
        store.getOrCreate { get<BasePickerViewModel>() }

    fun budgetMonth(store: ScreenViewModelStore): MonthViewModel = store.getOrCreate { get<MonthViewModel>() }

    fun budgetExpenseForm(store: ScreenViewModelStore, route: BudgetRoute.ExpenseForm): BudgetExpenseFormViewModel =
        store.getOrCreate(key = route.toString()) { get<BudgetExpenseFormViewModel> { parametersOf(route) } }

    fun budgetCategories(store: ScreenViewModelStore): CategoriesViewModel =
        store.getOrCreate { get<CategoriesViewModel>() }

    fun budgetCategoryForm(store: ScreenViewModelStore, route: BudgetRoute.CategoryForm): CategoryFormViewModel =
        store.getOrCreate(key = route.toString()) { get<CategoryFormViewModel> { parametersOf(route) } }

    fun pickSplitGroup(store: ScreenViewModelStore): PickSplitGroupViewModel =
        store.getOrCreate { get<PickSplitGroupViewModel>() }

    fun importFromSplit(store: ScreenViewModelStore, groupId: String): ImportFromSplitViewModel =
        store.getOrCreate(key = groupId) { get<ImportFromSplitViewModel> { parametersOf(groupId) } }

    fun importFromBank(store: ScreenViewModelStore): ImportFromBankViewModel =
        store.getOrCreate { get<ImportFromBankViewModel>() }

    fun kycStatus(store: ScreenViewModelStore): KycStatusViewModel = store.getOrCreate { get<KycStatusViewModel>() }

    fun kycForm(store: ScreenViewModelStore): KycFormViewModel = store.getOrCreate { get<KycFormViewModel>() }

    fun chats(store: ScreenViewModelStore): ChatsViewModel = store.getOrCreate { get<ChatsViewModel>() }

    fun newChat(store: ScreenViewModelStore): NewChatViewModel = store.getOrCreate { get<NewChatViewModel>() }

    fun conversation(store: ScreenViewModelStore, route: ChatRoute.Conversation): ConversationViewModel =
        store.getOrCreate(key = route.toString()) { get<ConversationViewModel> { parametersOf(route) } }

    /** Newest first. One per screen, like the ViewModel. */
    fun conversationItems(viewModel: ConversationViewModel): PagedItems<ConversationItem> =
        PagedItems(viewModel.messages)

    /** Of the app's window, not of a screen. Create it after `AppStart`: only then its first state is the right one. */
    fun lock(store: ScreenViewModelStore): LockViewModel = store.getOrCreate { get<LockViewModel>() }

    fun lockOffer(store: ScreenViewModelStore): LockOfferViewModel = store.getOrCreate { get<LockOfferViewModel>() }

    fun lockSettings(store: ScreenViewModelStore): LockSettingsViewModel =
        store.getOrCreate { get<LockSettingsViewModel>() }

    fun enterPin(store: ScreenViewModelStore, goal: PinGoal): EnterPinViewModel =
        store.getOrCreate { get<EnterPinViewModel> { parametersOf(goal) } }
}
