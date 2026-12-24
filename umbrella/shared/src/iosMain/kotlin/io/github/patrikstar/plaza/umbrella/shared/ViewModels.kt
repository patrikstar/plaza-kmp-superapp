package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.feature.auth.presentation.account.AccountViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount.DeleteAccountViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.editprofile.EditProfileViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword.ForgotPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.intro.IntroViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.newpassword.NewPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signin.SignInViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.VerifyCodeViewModel
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormViewModel
import io.github.patrikstar.plaza.feature.split.presentation.addmember.AddMemberViewModel
import io.github.patrikstar.plaza.feature.split.presentation.creategroup.CreateGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.settleup.SettleUpViewModel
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

    fun account(store: ScreenViewModelStore): AccountViewModel = store.getOrCreate { get<AccountViewModel>() }

    fun editProfile(store: ScreenViewModelStore, route: AuthRoute.EditProfile): EditProfileViewModel =
        store.getOrCreate(key = route.toString()) { get<EditProfileViewModel> { parametersOf(route) } }

    fun deleteAccount(store: ScreenViewModelStore): DeleteAccountViewModel =
        store.getOrCreate { get<DeleteAccountViewModel>() }

    fun settings(store: ScreenViewModelStore): SettingsViewModel = store.getOrCreate { get<SettingsViewModel>() }

    fun groups(store: ScreenViewModelStore): GroupsViewModel = store.getOrCreate { get<GroupsViewModel>() }

    /** Runtime parameter → `@InjectedParam groupId` of the ViewModel. */
    fun groupDetails(store: ScreenViewModelStore, groupId: String): GroupDetailsViewModel =
        store.getOrCreate(key = groupId) { get<GroupDetailsViewModel> { parametersOf(groupId) } }

    /** The route (`AddExpense` or `EditExpense`) → `@InjectedParam route` of the ViewModel. */
    fun expenseForm(store: ScreenViewModelStore, route: SplitRoute.ExpenseForm): ExpenseFormViewModel =
        store.getOrCreate(key = route.toString()) { get<ExpenseFormViewModel> { parametersOf(route) } }

    fun createGroup(store: ScreenViewModelStore): CreateGroupViewModel = store.getOrCreate { get<CreateGroupViewModel>() }

    /** Runtime parameter → `@InjectedParam groupId` of the ViewModel. */
    fun addMember(store: ScreenViewModelStore, groupId: String): AddMemberViewModel =
        store.getOrCreate(key = groupId) { get<AddMemberViewModel> { parametersOf(groupId) } }

    /** The route → `@InjectedParam route` of the ViewModel. */
    fun settleUp(store: ScreenViewModelStore, route: SplitRoute.SettleUp): SettleUpViewModel =
        store.getOrCreate(key = route.toString()) { get<SettleUpViewModel> { parametersOf(route) } }
}
