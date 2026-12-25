import Shared
import SwiftUI

/// Profile's `Route → View` mapping, exhaustive like `SplitDestination`.
struct ProfileDestination: View {
    let route: any ProfileRoute

    var body: some View {
        switch onEnum(of: route) {
        case .profile:
            ProfileView()
        case .editProfile(let editProfile):
            EditProfileView(route: editProfile)
        case .deleteProfile:
            DeleteProfileView()
        }
    }
}
