import Foundation
import Accessibility
import Observation
import Shared

/// Swift owner of one Kotlin `GroupsViewModel` — the SwiftUI counterpart of `koinViewModel()` + ViewModelStore.
///
/// - `@Observable` (iOS 17 Observation framework) replaces `ObservableObject`/`@Published`: SwiftUI re-renders only
///   the views that read a property that changed, and no `@StateObject`/`@ObservedObject` wrappers are needed.
/// - The Kotlin ViewModel lives in a per-screen `ScreenViewModelStore`, cleared in `deinit`
///   → Kotlin `onCleared()` runs and `viewModelScope` is cancelled.
/// - Flows are consumed with `for await` (SKIE turns `StateFlow`/`Flow` into Swift `AsyncSequence`s) inside
///   `.task {}`: SwiftUI cancels the task when the view disappears, and SKIE cancels the Kotlin collection with it.
@MainActor
@Observable
final class GroupsModel {
    private(set) var state: GroupsUiState
    private(set) var toast: String?

    @ObservationIgnored private let store = ScreenViewModelStore()
    @ObservationIgnored private let viewModel: GroupsViewModel
    @ObservationIgnored private var toastTask: Task<Void, Never>?

    init() {
        viewModel = ViewModels.shared.groups(store: store)
        // StateFlow always has a value: the first frame renders real state, not an empty placeholder.
        state = viewModel.state.value
    }

    deinit {
        // The screen is gone for good: end the Kotlin ViewModel's life (like popping a back stack entry on Android).
        store.clear()
    }

    /// Mirrors Kotlin state into the observable property. Run from `.task {}`.
    func observeState() async {
        for await newState in viewModel.state {
            state = newState
        }
    }

    /// One-off effects (ADR-005). Exactly one collector per screen — the Kotlin side is a Channel.
    func observeEffects() async {
        for await effect in viewModel.effects {
            // SKIE: `onEnum(of:)` turns a Kotlin sealed interface into an exhaustive Swift enum —
            // adding a new effect in Kotlin makes this `switch` fail to compile until it is handled.
            switch onEnum(of: effect) {
            case .showGroupDetailsComingSoon(let effect):
                showToast(String(localized: "Details for “\(effect.groupName)” are coming soon"))
            }
        }
    }

    func groupTapped(id: String) {
        viewModel.onIntent(intent: GroupsIntentGroupClicked(groupId: id))
    }

    /// iOS has no system snackbar: a short non-blocking toast, also announced to VoiceOver.
    private func showToast(_ message: String) {
        toastTask?.cancel()
        toast = message
        AccessibilityNotification.Announcement(message).post()
        toastTask = Task {
            try? await Task.sleep(for: .seconds(2.5))
            guard !Task.isCancelled else { return }
            toast = nil
        }
    }
}
