import PlazaDesignSystem
import Shared
import SwiftUI

/// The first tab until Banking comes to SwiftUI (ROADMAP): the mini-apps this client has.
struct HomeView: View {
    // Read once: the list doesn't change while the app runs.
    @State private var miniApps = Shell.shared.miniApps().filter { MiniAppAppearance(id: $0.id) != nil }

    var body: some View {
        List {
            Section {
                ForEach(miniApps, id: \.id) { app in
                    if let appearance = MiniAppAppearance(id: app.id) {
                        Button {
                            Shell.shared.navigator().navigate(route: app.entryRoute)
                        } label: {
                            PlazaListRow(
                                title: Text(verbatim: appearance.title),
                                subtitle: Text(verbatim: appearance.subtitle),
                                showsDisclosure: true
                            ) {
                                Image(systemName: appearance.systemImage)
                                    .foregroundStyle(Color.plazaBrandPrimary)
                                    .frame(minWidth: 40, minHeight: 40)
                                    .accessibilityHidden(true)
                            } trailing: {
                                EmptyView()
                            }
                        }
                    }
                }
            } footer: {
                Text("Accounts, cards and payments aren’t in this version of the app yet.")
            }
            .plazaRowBackground()
        }
        .plazaListStyle()
        .plazaScreen(title: Text(verbatim: TabAppearance(id: "home").title))
    }
}

/// `nil` for a mini-app without SwiftUI screens yet.
private struct MiniAppAppearance {
    let title: String
    let subtitle: String
    let systemImage: String

    init?(id: String) {
        switch id {
        case "split":
            // The name of the mini-app, the same in every language.
            title = "Split"
            subtitle = String(localized: "Bills with friends")
            systemImage = "person.2"
        default:
            return nil
        }
    }
}
