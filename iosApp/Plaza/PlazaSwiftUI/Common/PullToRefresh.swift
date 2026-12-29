import Shared
import SwiftUI

/// Pull to refresh of one screen (ADR-017 Amendment 6): the twin of Compose `PullToRefresh`. Get it from
/// `model.pullToRefresh` and hand it to the screen's list with `plazaRefreshable`.
struct PullToRefresh {
    let error: RefreshError?
    let onErrorShown: (RefreshError) -> Void
    /// Returns when the refresh has ended, well or not.
    let perform: () async -> Void
}

extension KotlinScreenModel {
    var pullToRefresh: PullToRefresh {
        PullToRefresh(
            error: overlays.refreshError,
            onErrorShown: { self.onRefreshErrorShown($0) },
            perform: { [viewModel] in
                viewModel.onRefresh()
                for await overlays in viewModel.overlays where !overlays.isRefreshing {
                    break
                }
            }
        )
    }
}

extension View {
    /// For the list or the scroll view itself, not for the whole screen: a sheet would inherit the gesture, and the
    /// message about a failure would cover the buttons at the bottom.
    func plazaRefreshable(_ refresh: PullToRefresh?) -> some View {
        let forgetError = {
            if let refresh, let error = refresh.error { refresh.onErrorShown(error) }
        }
        return self
            // The system's spinner stays for as long as this runs.
            .refreshable { await refresh?.perform() }
            .plazaToast(
                Binding(
                    get: { refresh?.error?.message },
                    set: { text in if text == nil { forgetError() } }
                )
            )
            // The user has left meanwhile: on the way back it would be old news.
            .onDisappear(perform: forgetError)
    }

    /// Lets a message in place of a list be pulled like the list.
    func plazaPullable() -> some View {
        ScrollView {
            containerRelativeFrame([.horizontal, .vertical])
        }
    }
}

private extension RefreshError {
    var message: String {
        isNoConnection
            ? String(localized: "Couldn’t refresh. No internet connection.")
            : String(localized: "Couldn’t refresh. Try again later.")
    }
}
