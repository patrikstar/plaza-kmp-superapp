import PlazaDesignSystem
import Shared
import SwiftUI

/// What the group asks before it does something — the twin of Compose `GroupDetailsDialog`.
struct GroupDetailsDialogs: ViewModifier {
    let overlays: ScreenOverlays
    let onDismiss: (any ScreenDialog) -> Void
    let send: (any GroupDetailsIntent) -> Void

    func body(content: Content) -> some View {
        content
            .alert(
                Text("Remove \((overlays.dialog as? GroupDetailsDialogConfirmRemoveMember)?.name ?? "")?"),
                isPresented: overlays.presents(GroupDetailsDialogConfirmRemoveMember.self, onDismiss: onDismiss),
                presenting: overlays.dialog as? GroupDetailsDialogConfirmRemoveMember
            ) { dialog in
                Button("Split their shares among the others") { remove(dialog.memberId, shares: .redistribute) }
                Button("Keep their shares") { remove(dialog.memberId, shares: .keep) }
                Button("Cancel", role: .cancel) {}
            } message: { _ in
                Text("They stay in the history of expenses and payments. What happens to their shares?")
            }
            .alert(
                Text("Take back the invitation of \((overlays.dialog as? GroupDetailsDialogConfirmWithdraw)?.name ?? "")?"),
                isPresented: overlays.presents(GroupDetailsDialogConfirmWithdraw.self, onDismiss: onDismiss),
                presenting: overlays.dialog as? GroupDetailsDialogConfirmWithdraw
            ) { dialog in
                Button(String(localized: "invitation.withdraw", defaultValue: "Take back")) {
                    send(GroupDetailsIntentWithdrawInvitationConfirmed(memberId: dialog.memberId))
                }
                Button("Cancel", role: .cancel) {}
            } message: { _ in
                Text("They stay in the group as a name, and you can invite them again.")
            }
            .alert(
                Text("Delete this payment?"),
                isPresented: overlays.presents(GroupDetailsDialogConfirmDeletePayment.self, onDismiss: onDismiss),
                presenting: overlays.dialog as? GroupDetailsDialogConfirmDeletePayment
            ) { dialog in
                Button("Delete", role: .destructive) {
                    send(GroupDetailsIntentDeletePaymentConfirmed(settlementId: dialog.settlementId))
                }
                Button("Cancel", role: .cancel) {}
            } message: { _ in
                Text(String(localized: "payment.delete.balances", defaultValue: "Balances will be recalculated without it."))
            }
            .alert(
                Text("Leave this group?"),
                isPresented: overlays.presents(GroupDetailsDialogConfirmLeave.self, onDismiss: onDismiss),
                presenting: overlays.dialog as? GroupDetailsDialogConfirmLeave
            ) { _ in
                Button("Leave", role: .destructive) { send(GroupDetailsIntentLeaveConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: { dialog in
                Text(verbatim: dialog.explanation)
            }
    }

    private func remove(_ memberId: String, shares: RemovedMemberShares) {
        send(GroupDetailsIntentRemoveMemberConfirmed(memberId: memberId, shares: shares))
    }
}

private extension GroupDetailsDialogConfirmLeave {
    var explanation: String {
        let consequence = endsGroup
            ? String(localized: "Nobody else here has a Plaza account, so the group will be deleted for good.")
            : String(localized: "You will no longer see the group. Your expenses and shares stay in it.")
        return [debt, consequence].compactMap(\.self).joined(separator: " ")
    }

    private var debt: String? {
        switch onEnum(of: balance) {
        case .youAreOwed(let owed): String(localized: "The group still owes you \(owed.amount.withoutSign).")
        case .youOwe(let owe): String(localized: "You still owe the group \(owe.amount.withoutSign).")
        case .settled: nil
        }
    }
}
