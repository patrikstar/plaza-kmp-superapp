import PlazaDesignSystem
import Shared
import SwiftUI

typealias ServicesModel = KotlinScreenModel<ServicesUiState, any ServicesIntent, any ServicesEffect>

/// The catalogue to choose a subscription from — the twin of Compose `ServicesRoute`.
struct ServicesView: View {
    @State private var model: ServicesModel?

    var body: some View {
        ServicesScreen(
            state: model?.state ?? ServicesUiState(isLoading: true, query: "", services: []),
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? ServicesModel { ViewModels.shared.subscriptionServices(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct ServicesScreen: View {
    let state: ServicesUiState
    let send: (any ServicesIntent) -> Void

    // Local, as in the forms: a field whose value lags behind the keyboard drops characters.
    @State private var query = ""

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Find a service"), isCompact: true)
            .searchable(
                text: $query.onSet { send(ServicesIntentQueryChanged(query: $0)) },
                placement: .navigationBarDrawer(displayMode: .always),
                prompt: Text("Find a service")
            )
            .autocorrectionDisabled()
            .plazaBottomActions {
                Button("Add by hand") { send(ServicesIntentOtherClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading services")
        } else if state.services.isEmpty {
            ContentUnavailableView(
                "No such service",
                systemImage: "magnifyingglass",
                description: Text("Add it by hand: the name is filled in already.")
            )
        } else {
            List {
                Section {
                    ForEach(state.services, id: \.mark.serviceId) { service in
                        Button { send(ServicesIntentServiceClicked(serviceId: service.mark.serviceId)) } label: {
                            PlazaListRow(
                                title: Text(verbatim: service.name),
                                subtitle: Text(verbatim: service.category.text),
                                showsDisclosure: true
                            ) {
                                ServiceMark(name: service.name, mark: service.mark)
                            } trailing: {
                                EmptyView()
                            }
                        }
                    }
                } footer: {
                    Text("Names and logos belong to their owners. Plaza is not affiliated with them.")
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ServicesScreen(
            state: ServicesUiState(isLoading: false, query: "", services: [
                ServiceItem(
                    name: "Disney+", category: .entertainment, mark: ServiceMarkUi(serviceId: "disney-plus", color: 0x113CCF)
                ),
                ServiceItem(name: "Glovo", category: .dining, mark: ServiceMarkUi(serviceId: "glovo", color: 0xF2CC38)),
            ]),
            send: { _ in }
        )
    }
}
