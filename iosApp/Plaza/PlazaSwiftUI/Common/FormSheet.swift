import SwiftUI

extension View {
    /// A sheet of this screen and not a `ModalRoute` (ADR-018): it edits a part of the screen's own state. Kotlin opens and
    /// closes it by `form`; `onDismiss` tells Kotlin that the user has swiped it down.
    func formSheet<Form>(
        _ form: Form?,
        onDismiss: @escaping () -> Void,
        @ViewBuilder content: @escaping (Form) -> some View
    ) -> some View {
        sheet(item: Binding(
            get: { form.map(OpenForm.init) },
            set: { if $0 == nil, form != nil { onDismiss() } }
        )) { open in
            content(open.form).presentationDetents([.medium, .large])
        }
    }
}

/// One and the same sheet for as long as it is open, whatever changes in the form.
private struct OpenForm<Form>: Identifiable {
    let form: Form
    let id = 0
}
