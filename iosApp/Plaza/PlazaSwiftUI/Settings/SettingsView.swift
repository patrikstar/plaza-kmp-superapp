import PlazaDesignSystem
import Shared
import SwiftUI

typealias SettingsModel = KotlinScreenModel<SettingsUiState, any SettingsIntent, any SettingsEffect>

/// Theme, language and default currency (ADR-025) — the twin of Compose `SettingsRoute`. A tab, and a screen over the intro.
struct SettingsView: View {
    @State private var model: SettingsModel?

    var body: some View {
        SettingsScreen(
            // `nil` until the model exists: the state has too many lists to spell out for one frame.
            state: model?.state,
            contentError: model?.overlays.contentError,
            onRetry: { model?.retryContent() },
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? SettingsModel { ViewModels.shared.settings(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct SettingsScreen: View {
    let state: SettingsUiState?
    var contentError: ContentError?
    var onRetry: () -> Void = {}
    let send: (any SettingsIntent) -> Void

    @Environment(\.openURL) private var openURL

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Settings"))
    }

    @ViewBuilder
    private var content: some View {
        if let contentError {
            ContentErrorView(error: contentError, onRetry: onRetry)
        } else if let state, !state.isLoading {
            form(state)
        } else {
            ProgressView("Loading settings")
        }
    }

    // iOS chooses in menus right in the row, so Kotlin's `SettingClicked` with its sheet isn't used here.
    private func form(_ state: SettingsUiState) -> some View {
        Form {
            Section {
                Picker("Theme", selection: Binding(
                    get: { state.theme },
                    set: { send(SettingsIntentThemeSelected(theme: $0)) }
                )) {
                    ForEach(state.themes, id: \.self) { Text(verbatim: $0.label).tag($0) }
                }
                ValueRow(title: Text("Language"), value: Self.languageName, action: openLanguageSettings)
            } header: {
                Text("App")
            } footer: {
                Text("The language is changed in the iOS settings.")
            }
            .plazaRowBackground()
            Section {
                Picker("Default currency", selection: Binding(
                    get: { state.currencyCode },
                    set: { send(SettingsIntentCurrencySelected(code: $0)) }
                )) {
                    ForEach(state.currencyCodes, id: \.self) { Text(verbatim: $0).tag($0) }
                }
            } footer: {
                Text("Preselected in Exchange rates and for new Split groups.")
            }
            .plazaRowBackground()
            if state.canLockApp || state.canChangePassword {
                Section("Security") {
                    if state.canLockApp {
                        ValueRow(
                            title: Text("PIN and biometrics"),
                            value: state.isAppLockOn ? String(localized: "On") : String(localized: "Off")
                        ) { send(SettingsIntentAppLockClicked.shared) }
                    }
                    if state.canChangePassword {
                        ValueRow(title: Text("Password"), value: String(localized: "Change")) {
                            send(SettingsIntentChangePasswordClicked.shared)
                        }
                    }
                }
                .plazaRowBackground()
            }
        }
        .plazaListStyle()
    }

    /// The language the app is shown in, named in itself: a user who switched by mistake can still find theirs.
    private static var languageName: String {
        let code = Bundle.main.preferredLocalizations.first ?? "en"
        let locale = Locale(identifier: code)
        return locale.localizedString(forLanguageCode: code)?.capitalized(with: locale) ?? code
    }

    /// iOS has a language setting for each app and restarts the app for it (ADR-025 Amendment 1).
    private func openLanguageSettings() {
        guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
        openURL(url)
    }
}

private extension ThemeMode {
    var label: String {
        switch self {
        case .system: String(localized: "Same as the device")
        case .light: String(localized: "Light")
        case .dark: String(localized: "Dark")
        }
    }
}
