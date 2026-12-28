# ADR-020: Split groups, members, balances and settlements

- **Status:** Accepted
- **Date:** 2026-12-19
- **Amended by:** [ADR-053](ADR-053-split-sync-and-invitations.md): a group has an owner, leaving a group, deleting a settlement
- **Refines:** [ADR-018](ADR-018-modal-routes-and-add-expense.md) (the first Split write flow),
  [ADR-009](ADR-009-error-handling.md) (Split codes)

## Context
ROADMAP M1 finishes Split while it is still in memory: groups are created in the app, members come and go, expenses
are edited and deleted, and the group shows who owes whom and records settlements. These rules must be identical on
three clients and, later, on the server (ADR-002), so they live in `feature/split/domain` with unit tests.

## Decision
### 1. Creating a group
- "New group" is a sheet (`SplitRoute.CreateGroup : ModalRoute`) opened from the Groups screen: name (required,
  trimmed, ≤ 40 characters), currency (UAH, EUR, USD until the server sends the list), and friends' names.
- The current user joins every group they create, so the form lists only the others; it may be empty.
- `GroupRepository.createGroup(NewGroup): Outcome<GroupId>`. On success the sheet is replaced by the new group's
  screen (`back()` then `navigate(GroupDetails)`).

### 2. Members
- "Add member" is a sheet (`SplitRoute.AddMember(groupId)`); a name already used by a member still in the group is
  rejected (`validation.duplicate`), case-insensitively. My own name is not compared: I show up as "You".
- **Anyone but me can be removed.** Removing myself would be leaving the group, a separate feature; the repository
  refuses it with `split.member.is_me`.
- **Removal is soft:** the member stays in `GroupDetails.members` with `isRemoved = true`, because expenses they paid
  still need their name. They are not counted in `Group.memberCount`, not listed as members and not offered for
  new expenses (`GroupDetails.activeMembers`).
- **The user chooses what happens to the removed member's shares** (`MemberRemoval`):
  - `RedistributeShares` — they leave every expense they share in, so their share is split among the other
    participants of that expense. Expenses they paid stay paid by them, and an expense where they are the only
    participant is unchanged, so their balance may stay non-zero and can still be settled.
  - `KeepShares` — nothing changes in the expenses: their balance stays and can be settled.
- The group screen asks with a `ChoiceDialog` (new design-system component next to `ConfirmDialog`): both options and
  Cancel.

### 3. Editing and deleting an expense
- The Add expense sheet becomes the expense form for both: `SplitRoute.AddExpense(groupId)` and
  `SplitRoute.EditExpense(groupId, expenseId)` implement `SplitRoute.ExpenseForm`, and that route is the
  `@InjectedParam` of `ExpenseFormViewModel` (Koin resolves parameters by type, so the sealed parent works for both).
  A tap on an expense row opens it.
- Editing prefills the form (`AmountParser.toInput` is the inverse of `parse`) and keeps the expense's id and place
  in the list. Removed members who are in the expense stay selectable in it, so saving doesn't drop them silently;
  new expenses offer only members still in the group.
- Delete sits at the bottom of the edit form and asks first (`ConfirmDialog`). Deleting an expense that is already
  gone succeeds; editing one that is gone shows the blocking "not found" dialog.
- `NewExpense` is renamed `ExpenseDraft`: it is what the user entered, for adding or replacing.

### 4. Balances and "who pays whom"
- `balances(members, expenses, currency)` gives every member, removed ones included, what they paid minus their
  shares (`Split.shares`, ADR-019): positive — the group owes them, negative — they owe the group. The sum is zero.
  `myBalance` is my entry of it.
- `simplifyDebts(balances)` is **greedy**: the largest debtor pays the largest creditor the smaller of the two
  amounts, until everyone is at zero; ties go to the member listed first, so the plan is deterministic. It needs at
  most n − 1 transfers. It is not always the true minimum (that is NP-hard: partition into zero-sum subgroups), but
  it is simple, explainable and what Splitwise-like apps do.
- The group screen shows "Who pays whom" (or "Everyone is settled up") and each member's balance.

### 5. Settle up and payment history
- A tap on a "who pays whom" row opens the "Settle up" sheet (`SplitRoute.SettleUp(groupId, fromId, toId)`, the
  route is the ViewModel's `@InjectedParam`: three strings can't be told apart by type). The amount starts with the
  suggested transfer and can be changed: a partial payment is fine, and paying more than owed flips the balance.
- **Simulated:** `GroupRepository.settleUp` records a `Settlement(from, to, amount)`; no money moves. The sheet says so.
- Balances include settlements: the payer gets + the amount, the receiver − the amount, so the sum stays zero and the
  plan is recomputed. A removed member can still settle: that is how their remaining balance is cleared.
- The group screen lists settlements newest first under "Payments". Deleting or editing a settlement is not in M1.

Options considered for removal: removal only of members without activity (simple, but a friend who once paid can
never be removed), hard delete (breaks history and balances), and the soft removal with a choice (chosen).
Options considered for simplification: none (pairwise debts per expense, many transfers), greedy (chosen), exact
minimum by subset search (exponential, hard to explain in the UI).

## Consequences
- The in-memory repository assigns ids from one counter (`group-1`, `member-2`, `expense-3`), unique also after
  deletions; the server assigns real ids later. Writes are lock-free compare-and-set on one immutable state
  (ADR-024; a `Mutex` before).
- A removed member keeps appearing in history and balances until they are settled.
- SwiftUI screens for these flows come with the SwiftUI catch-up (ROADMAP); the ViewModels and the umbrella
  factories are ready.
