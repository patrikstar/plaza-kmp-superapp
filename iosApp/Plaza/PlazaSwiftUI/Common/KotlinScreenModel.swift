import Foundation
import Observation
import Shared

/// Swift owner of one Kotlin screen ViewModel — the SwiftUI counterpart of `koinViewModel()` + ViewModelStore.
/// One generic class for every screen (ADR-017): `KotlinScreenModel { ViewModels.shared.groups(store: $0) }`.
///
/// - `@Observable` (iOS 17 Observation): SwiftUI re-renders only the views that read a property that changed.
/// - The Kotlin ViewModel lives in a per-screen `ScreenViewModelStore`, cleared in `deinit`
///   → Kotlin `onCleared()` runs and `viewModelScope` is cancelled.
/// - `state` and `overlays` are mirrored with `for await` (SKIE turns `StateFlow` into an `AsyncSequence`) from
///   `.task {}`: SwiftUI cancels the task when the view disappears, and SKIE cancels the Kotlin collection with it.
/// - Effects (if the screen has any) are collected by the view from `effects` in its own `.task {}`.
@MainActor
@Observable
final class KotlinScreenModel<State: AnyObject, Intent: AnyObject, Effect: AnyObject> {
    private(set) var state: State
    private(set) var overlays: ScreenOverlays

    @ObservationIgnored let viewModel: MviViewModel<State, Intent, Effect>
    @ObservationIgnored private let store: ScreenViewModelStore

    /// - Parameter makeViewModel: one of the typed factories, e.g. `{ ViewModels.shared.groups(store: $0) }`.
    init(_ makeViewModel: (ScreenViewModelStore) -> MviViewModel<State, Intent, Effect>) {
        let store = ScreenViewModelStore()
        let viewModel = makeViewModel(store)
        self.store = store
        self.viewModel = viewModel
        // StateFlow always has a value: the first frame renders real state, not an empty placeholder.
        state = viewModel.state.value
        overlays = viewModel.overlays.value
    }

    deinit {
        // The screen is gone for good: end the Kotlin ViewModel's life (like popping a back stack entry on Android).
        store.clear()
    }

    /// Mirrors Kotlin state and overlays into the observable properties. Run from `.task {}`.
    func observe() async {
        async let state: Void = observeState()
        async let overlays: Void = observeOverlays()
        _ = await (state, overlays)
    }

    /// What Kotlin has right now. `state` follows a moment later: for a text field that is long enough for another letter.
    var latestState: State {
        viewModel.state.value
    }

    /// Takes over `latestState` at once, for a frame that can't wait for `observe()`.
    func refreshState() {
        state = latestState
    }

    var effects: SkieSwiftFlow<Effect> {
        viewModel.effects
    }

    func send(_ intent: Intent) {
        viewModel.onIntent(intent: intent)
    }

    func dismiss(_ dialog: any ScreenDialog) {
        viewModel.onDialogDismissed(dialog: dialog)
        // At once, not with the next `for await` value: until then the closed alert would still count as presented.
        overlays = viewModel.overlays.value
    }

    /// A button of a blocking load dialog: Retry reloads the content, Back leaves the screen (ADR-017).
    func onDialogAction(_ dialog: any ScreenDialog, _ action: ScreenDialogAction) {
        viewModel.onDialogAction(dialog: dialog, action: action)
        overlays = viewModel.overlays.value
    }

    /// Retry of a root screen's failed load, shown inline by `ContentErrorView`.
    func retryContent() {
        viewModel.onContentRetry()
    }

    func onRefreshErrorShown(_ error: RefreshError) {
        viewModel.onRefreshErrorShown(error: error)
        overlays = viewModel.overlays.value
    }

    private func observeState() async {
        for await newState in viewModel.state {
            state = newState
        }
    }

    private func observeOverlays() async {
        for await newOverlays in viewModel.overlays {
            overlays = newOverlays
        }
    }
}

extension ScreenOverlays {
    /// Nothing over the screen. Not `none`: that name would clash with `Optional.none` in `model?.overlays ?? .empty`.
    static let empty = ScreenOverlays(loadingCount: 0, dialogs: [])
}
