import Shared
import SwiftUI

/// Auth's `Route → View` mapping, exhaustive like `SplitDestination`.
struct AuthDestination: View {
    let route: any AuthRoute

    var body: some View {
        switch onEnum(of: route) {
        case .intro:
            IntroView()
        case .signIn:
            SignInView()
        case .signUp:
            SignUpView()
        case .verifyCode(let verifyCode):
            VerifyCodeView(route: verifyCode)
        case .forgotPassword(let forgotPassword):
            ForgotPasswordView(route: forgotPassword)
        case .newPassword(let newPassword):
            NewPasswordView(route: newPassword)
        case .account:
            NotInThisVersionView(title: TabAppearance(id: "account").title)
        case .editProfile, .deleteAccount:
            NotInThisVersionView(title: nil)
        }
    }
}
