# ADR-053: Split on the server, invitations and QR codes

- **Status:** Accepted
- **Date:** 2026-12-28
- **Amends:** [ADR-019](ADR-019-unequal-splits-and-allocation.md) (who gets the odd minor unit),
  [ADR-020](ADR-020-split-groups-members-balances.md) (leaving a group, deleting a payment),
  [ADR-027](ADR-027-one-app-database-and-split-on-room.md) (my member id)
- **Refines:** [ADR-035](ADR-035-chat-between-accounts.md) (the same outbox, versions and signals, for a group),
  [ADR-040](ADR-040-intro-sign-up-and-demo.md) (Split's demo comes from the demo server)

## Context
Split's groups live on one phone. Signing out erases them, and the other members are only names: nobody else sees the
group. The server becomes the source of truth, several people share a group, and everything they do in it works offline.

### Who is in a group
1. **People with an account and plain names, side by side** — chosen. A name can get an account later and keeps its history.
2. Only names: a backup for one person, nothing is shared.
3. Only accounts: a friend without Plaza can't be added.

### Two people change the same expense
1. **The change that reaches the server last wins, and the expense says who changed it** — chosen. The earlier change is lost.
2. The server refuses the second change and the app asks which to keep: nothing is lost silently, for one more screen and a
   "conflict" state in every client.
3. Merging field by field: the amount of one and the split of the other may not add up.

### How a person gets in
1. At once, as in Chat: simpler, but strangers can put anybody into a group.
2. **By an invitation that has to be accepted** — chosen: by email, or with a QR code.

### What a QR code holds
1. The group's id: whoever saw it once could join forever.
2. **A random token that the server knows and that ends** — chosen. The picture says nothing about the group.
3. The inviter scans the code of the invited person: they'd be added by somebody else's action, and a table of five needs
   five scans instead of one code for all.

### Reading a QR code on Android
1. **ML Kit with the model inside the app, on our CameraX** — chosen. Works offline and without Play Services, and the camera
   screen looks like ours. About 2.4 MB more, by Google's documentation. The pictures stay on the phone, but the library reports
   its own usage and performance to Google.
2. Google's code scanner: no camera permission and little code, but it needs Play Services, which may have to download it first,
   and the screen is Google's.
3. ZXing: small and pure Java, but in maintenance mode.

## Decision
### Members and accounts
- **A member is a name in a group; an account may be linked to it.** Every member has a UUID, me too: the shared id `me` goes away,
  and `isMe` means "linked to the signed-in user". Others see a linked member's name from their profile.
- **A group has an owner: the person who created it**, marked in the list of members. Only the owner removes others, plain names too, and
  turns off the group's QR codes. Everybody with an account, the owner included, invites, adds names, and adds, changes and deletes expenses
  and payments. The server checks this, the app hides what isn't allowed.
- **When the owner leaves or deletes their Plaza account**, the group goes to whoever joined it with an account the longest ago. A former
  owner who comes back is an ordinary member.
- **Leaving** is new: it is removal with `KeepShares`, done by myself. The app warns when my balance isn't zero.
- Whoever leaves or is removed no longer sees the group. Coming back gives them the same member again.
- When the last account leaves, the group is deleted. Deleting a Plaza account keeps its member as a plain name, because the
  others' balances depend on it.

### Invitation by email
- "Add member" gets an optional email. The name is in the group at once, so expenses can include them; the invitation links the
  account when it is accepted. A name that is already there can be invited too.
- The invited person sees the invitation above their groups, and a number on Split's icon: the group, who invites them, Join and
  Decline. Before joining they see the group's name and its number of members, no expenses.
- An invitation waits until it is answered, or withdrawn by whoever sent it or by the owner. After "Decline" the member stays a plain name.
- An email without an account is refused, as in Chat, with the same limit of 20 tries in 10 minutes. A name that was just added stays
  in the group then, and only the email is asked for again.
- **Somebody who was in the group before** becomes the same member again when they accept, and the new name goes away. If expenses
  are on the new name already, they become that one instead, and the former member stays in the old expenses as a name.
- **Invitations aren't kept on the phone.** They come with every sync, and answering one needs the network anyway.

### Invitation by QR code
- "Show QR code" in the group makes a code that **works for 24 hours and for any number of people**: one code for the whole table.
- **Scanning doesn't join by itself.** It opens the same invitation screen, with one question more: "Which one is you?", with the names
  that have no account, and "I'm new here". A name is taken once: whoever is second chooses again.
- **Somebody who was in the group before** isn't asked: they become the same member again. For somebody who is in it now, a code
  just opens the group.
- **"Turn off QR codes"** ends every code of the group at once. Only the owner may do that.
- **Removing somebody who has an account ends the codes too**, or they could come back with a photo of one.
- **Every visit to the screen makes a new code**, because the server can't show an old one: it has only the hash. Earlier codes
  work until their time is over.
- The code holds `plaza://split/join/<token>`. The token has 128 random bits, the server stores only its hash, and one person
  has 20 tries in 10 minutes. The app sends the token in the body of a request, never in its address, because addresses end up in logs.
- **It is scanned inside Plaza**, with "Scan QR code" in Split. Opening the app from the phone's own camera needs verified links on a
  domain of ours; it comes with deep links, and the code's content is ready for a handler.

### Changes and their order
- **API** (`feature/split/contract`, `/v1/split`): my groups with their versions, a group's changes after a version, `PUT` and `DELETE`
  for groups, members, expenses and payments, and requests for invitations and codes. The app makes the ids, and every write can be repeated.
- **A version per group**, one higher with every change, given while the group is locked. A changed row keeps the version; a deleted
  one stays as a mark, so a phone that was offline learns of it. `split_changed` in the live connection tells the members' devices to ask.
- **Outbox**: creating a group, names, expenses and payments work offline and are sent in the order they were made. What isn't sent yet
  isn't overwritten by a sync, and is marked on the screen.
- **What the outbox keeps** is only what was done to which row; the rest is read when it is sent. So an expense that was edited three
  times offline is sent once, as it is now.
- **A group with anything left to send isn't touched by a sync.** It is asked for again once everything has been sent, and that answer
  has my changes together with the others'. Nothing is merged on the phone.
- **"Not sent yet"** is shown only when the last try to reach the server failed, or it would flash after every tap.
- **Limits are the server's**: the forms accept no amount above ten million, because an offline change is refused much later, when nobody
  remembers it.
- **An expense made from a bank payment** keeps the payment's id. The server stores it, so "Already in Split" survives a sign-out, and
  gives it only to the person who made the expense: the others don't learn that there is a bank payment behind it. Somebody else's edit
  leaves the link as it is.
- **An edit has an id of its own.** An old one that is sent again after a lost answer is recognised and doesn't undo somebody's newer edit.
- **Needs the network:** inviting, codes, joining and leaving.

| What happens | Result |
|---|---|
| Two people edit one expense | The last to reach the server wins as a whole; the expense shows who changed it |
| One edits, another deletes | It is deleted, whichever came first |
| An expense includes somebody who was removed meanwhile | Accepted: removal is soft, their share stays with them |
| Shares of a removed member are split among the others | The server does it, so expenses that the remover hasn't seen are included |
| Two people record the same repayment | Both are kept; one can be deleted |
| I was removed while offline | The group disappears, and what wasn't sent is lost. The app says so |
| The server refuses a change | It is dropped, the group is loaded again as the server has it, and the app says so |

- **Deleting a payment** is new, because two people will record the same one. One that was paid through the bank can't be deleted.

### The odd minor unit
- It goes to **the payer if they take part, otherwise to the first participant**. "Me" is a different person on every phone, so balances
  would differ between members. The rule, and that of taking a member out of a split, move to `shared:kernel`: the server needs both.
- Balances of existing groups can change by one minor unit per expense.

### The app
- The database gets a new version with a migration: member ids, versions, marks of deletion and the outbox.
- **Groups that are already on the phone are uploaded** at the first sync, as if they had just been made; whoever is signed in owns
  them. A bank payment that is still on its way and names the old `me` settles with my new member.
- Budget and Transfers see no difference: `split:api` stays as it is.
- KYC's camera permission and preview move to a shared module, `core:camera`, since Split needs them too. What is done with the picture
  stays in the feature: a photo in KYC, reading codes in Split.
- QR codes are drawn by QRose in Compose and Core Image in SwiftUI; iOS reads them with AVFoundation, without a library. On
  Android it is ML Kit with CameraX's `MlKitAnalyzer`. Versions are in `libs.versions.toml`.
- **The demo**: groups come from the demo server. One invitation is waiting, and somebody joins a few seconds after a code is shown.
  Any code that is scanned there leads to one more group.

### Pull requests
Moving Banking expenses into Split is done first, as separate work.

1. Server: groups, changes, conflicts. The odd minor unit.
2. App: outbox and sync. Groups survive a sign-out.
3. Accounts in groups: email invitations, joining, leaving, who changed an expense.
4. QR codes.
5. SwiftUI: everything above.

Android and iOS-Compose get 2–4 together, through shared code.

## Consequences
- A change can be lost when two people edit one expense at the same moment; the name on it is the only trace.
- Whoever photographs a code can join within 24 hours. Members see them in the list, and the owner can remove them.
- Without notifications, an invitation is noticed only when Plaza is opened.
- Group chats can follow: a group has real members now.
