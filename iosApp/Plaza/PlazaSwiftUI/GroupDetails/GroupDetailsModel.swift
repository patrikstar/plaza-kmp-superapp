import Foundation
import Observation
import Shared

/// Swift owner of one Kotlin `GroupDetailsViewModel` (same pattern as `GroupsModel`).
/// `groupId` is passed to Kotlin as a runtime parameter (`@InjectedParam` in the ViewModel).
@MainActor
@Observable
final class GroupDetailsModel {
    private(set) var state: GroupDetailsUiState

    @ObservationIgnored private let store = ScreenViewModelStore()
    @ObservationIgnored private let viewModel: GroupDetailsViewModel

    init(groupId: String) {
        viewModel = ViewModels.shared.groupDetails(store: store, groupId: groupId)
        state = viewModel.state.value
    }

    deinit {
        // Popped (swipe-back or back button): the Kotlin ViewModel's scope is cancelled.
        store.clear()
    }

    func observeState() async {
        for await newState in viewModel.state {
            state = newState
        }
    }

    // No intents from SwiftUI: back is the system back button / swipe, synced through AppRouter.
}
