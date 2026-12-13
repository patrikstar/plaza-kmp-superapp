import Foundation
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
/// - No effects to observe: tapping a group is navigation — the Kotlin ViewModel calls the shared Navigator, and
///   `AppRouter` pushes the details screen.
@MainActor
@Observable
final class GroupsModel {
    private(set) var state: GroupsUiState

    @ObservationIgnored private let store = ScreenViewModelStore()
    @ObservationIgnored private let viewModel: GroupsViewModel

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

    func groupTapped(id: String) {
        viewModel.onIntent(intent: GroupsIntentGroupClicked(groupId: id))
    }
}
