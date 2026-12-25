import PlazaDesignSystem
import Shared
import SwiftUI

typealias ProfileModel = KotlinScreenModel<ProfileUiState, any ProfileIntent, any ProfileEffect>

/// The user's own page, a tab (ADR-045) — the twin of Compose `ProfileScreenRoute`.
struct ProfileView: View {
    @State private var model: ProfileModel?

    var body: some View {
        ProfileScreen(
            state: model?.state ?? .loading,
            contentError: model?.overlays.contentError,
            onRetry: { model?.retryContent() },
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .alert(
            isDemo ? Text("Leave the demo?") : Text("Sign out?"),
            isPresented: (model?.overlays ?? .empty).presents(
                ProfileDialogConfirmSignOut.self,
                onDismiss: { model?.dismiss($0) }
            )
        ) {
            Button(role: .destructive) {
                model?.send(ProfileIntentSignOutConfirmed.shared)
            } label: {
                isDemo ? Text("Leave the demo") : Text("Sign out")
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            isDemo
                ? Text("Everything you did here will be erased. The next demo starts from the beginning.")
                : Text("Everything Plaza keeps on this phone will be erased. Your accounts and chats come back when you sign in again, but not messages that are still waiting to be sent. Groups and budget aren’t saved on the server yet, so they can’t be brought back.")
        }
        .task {
            let model = model ?? ProfileModel { ViewModels.shared.profile(store: $0) }
            self.model = model
            await model.observe()
        }
    }

    private var isDemo: Bool { model?.state.isDemo ?? false }
}

private extension ProfileUiState {
    static let loading = ProfileUiState(
        isLoading: true, name: "", email: "", isDemo: false, identity: nil, profile: ProfileContentLoading.shared
    )
}

struct ProfileScreen: View {
    let state: ProfileUiState
    var contentError: ContentError?
    var onRetry: () -> Void = {}
    let send: (any ProfileIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Profile"))
    }

    @ViewBuilder
    private var content: some View {
        if let contentError {
            ContentErrorView(error: contentError, onRetry: onRetry)
        } else if state.isLoading {
            ProgressView("Loading your profile")
        } else {
            page
        }
    }

    private var profile: ProfileContentLoaded? { state.profile as? ProfileContentLoaded }

    private var page: some View {
        List {
            Section {
                person.plazaButtonRow()
            }
            Section {
                ValueRow(title: Text("Email"), value: state.email)
                if let profile { row(.phone, profile.phone, in: profile) }
            } header: {
                Text("Contacts")
            }
            .plazaRowBackground()
            Section {
                if let profile {
                    row(.name, state.name, in: profile)
                    row(.birthDate, birthDate(of: profile), in: profile)
                    row(.country, profile.countryCode.map { CountryOption(code: $0).name }, in: profile)
                } else {
                    ValueRow(title: ProfilePart.name.title, value: state.name)
                }
            } header: {
                Text("Personal data")
            } footer: {
                profileNote
            }
            .plazaRowBackground()
            waysOut
        }
        .plazaListStyle()
    }

    private var person: some View {
        HStack(spacing: PlazaSpacing.md) {
            InitialAvatar(name: state.name, size: 64)
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text(verbatim: state.name)
                    .plazaTextStyle(.headline)
                    .foregroundStyle(Color.plazaTextPrimary)
                if state.isDemo {
                    TintChip(Text("Demo"), tint: .indigo)
                } else if let identity = state.identity {
                    TintChip(identity.label, tint: identity.tint)
                }
            }
        }
        .accessibilityElement(children: .combine)
    }

    private func row(_ part: ProfilePart, _ value: String?, in profile: ProfileContentLoaded) -> some View {
        let canChange = profile.editable.contains(part)
        return ValueRow(
            title: part.title,
            value: value ?? String(localized: "Not set"),
            isLocked: !canChange,
            action: canChange ? { send(ProfileIntentPartClicked(part: part)) } : nil
        )
    }

    private func birthDate(of profile: ProfileContentLoaded) -> String? {
        profile.birthDate.map { Date(epochDay: $0.epochDay).formatted(.birthDate) }
    }

    @ViewBuilder
    private var profileNote: some View {
        switch onEnum(of: state.profile) {
        case .loading:
            ProgressView().frame(maxWidth: .infinity)
        case .unavailable:
            VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                Text("The rest of your data couldn’t be loaded.")
                Button("Try again") { send(ProfileIntentProfileRetryClicked.shared) }
                    .font(.footnote.weight(.semibold))
            }
        case .loaded(let profile):
            if profile.isAnythingLocked {
                Text("The bank has your identity check, so what it says can’t be changed here.")
            }
        }
    }

    private var waysOut: some View {
        Section {
            Button { send(ProfileIntentSignOutClicked.shared) } label: {
                (state.isDemo ? Text("Leave the demo") : Text("Sign out"))
                    .frame(maxWidth: .infinity)
                    // A line starts where the text above it starts, and that one is in the middle.
                    .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
            }
            if !state.isDemo {
                Button(role: .destructive) { send(ProfileIntentDeleteProfileClicked.shared) } label: {
                    Text("Delete profile").frame(maxWidth: .infinity)
                }
            }
        }
        .plazaRowBackground()
    }
}

extension ProfilePart {
    /// The same words on the profile page and in the sheet that changes it.
    var title: Text {
        switch self {
        case .name: Text("Name")
        case .birthDate: Text("Date of birth")
        case .country: Text("Country of residence")
        case .phone: Text("Phone number")
        }
    }
}

private extension ProfileIdentity {
    var label: Text {
        switch self {
        case .unconfirmed: Text("Identity not confirmed")
        case .inReview: Text("Identity is being checked")
        case .confirmed: Text("Identity confirmed")
        }
    }

    var tint: PlazaTint {
        switch self {
        case .unconfirmed: .coral
        case .inReview: .amber
        case .confirmed: .mint
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ProfileScreen(
            state: ProfileUiState(
                isLoading: false, name: "Olena Koval", email: "demo@plaza.dev", isDemo: false, identity: .confirmed,
                profile: ProfileContentLoaded(
                    birthDate: BirthDateUi(epochDay: 9131, year: 1995, month: 1, day: 1), countryCode: "UA",
                    phone: nil, editable: [.phone]
                )
            ),
            send: { _ in }
        )
    }
}
