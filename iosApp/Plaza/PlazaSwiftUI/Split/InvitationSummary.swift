import PlazaDesignSystem
import SwiftUI

/// Whose group I am asked to join, and how many are in it.
struct InvitationSummary: View {
    let invitedBy: String
    let groupName: String
    let memberCount: Int

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
            Text("\(invitedBy) invites you to the group")
                .plazaTextStyle(.label)
                .foregroundStyle(Color.plazaTextSecondary)
            Text(verbatim: groupName)
                .plazaTextStyle(.headline)
                .foregroundStyle(Color.plazaTextPrimary)
            Text("\(memberCount) members")
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextSecondary)
        }
        .accessibilityElement(children: .combine)
    }
}
