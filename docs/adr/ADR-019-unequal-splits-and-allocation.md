# ADR-019: Unequal splits and deterministic money allocation

- **Status:** Accepted
- **Date:** 2026-12-19
- **Amended by:** [ADR-053](ADR-053-split-sync-and-invitations.md): the odd minor unit goes to the payer, otherwise to the first participant
- **Refines:** [ADR-018](ADR-018-modal-routes-and-add-expense.md) (equal split, remainder to the payer)

## Context
An expense is not always shared equally: a couple pays two shares, one person ordered more, rent is split 60 / 40.
Every way of splitting has to produce amounts in minor units that add up to the expense exactly, and the three
clients (and later the server, ADR-002) must compute the same kopiyka for the same input, or balances disagree.

## Decision
### 1. Allocation lives in `shared:kernel`
`Money.allocate(weights, remainderTo)` (and `allocateUnits` for plain units such as basis points):
- every part is `floor(amount × weight / total)`; the remainder — fewer minor units than there are parts — goes
  **whole to one part**, `remainderTo`, which must have a positive weight;
- integer math only, overflow-free for any `Long` amount: `floor(a·w/W) = (a / W)·w + ((a % W)·w) / W` with the
  total weight capped at `Int.MAX_VALUE` (percent in basis points and share counts are far below it);
- no locale, no floating point, so it gives the same result on JVM, Android and iOS.

### 2. Who gets the remainder: me
The remainder goes to **the current user if they take part**, otherwise to the payer if they take part, otherwise to
the first participant in the split's order. The app's user absorbs the odd kopiyka of their own groups instead of
pushing it onto friends; a fixed order keeps it deterministic. ADR-018's rule (payer first) is replaced.

Options considered: largest remainder (Hamilton: one unit each to the parts with the largest fractions — fairest,
but harder to explain and to reproduce by hand), round-robin by participant order, and everything to one chosen
person (chosen).

### 3. `Split` in the domain
`Expense.split: Split` replaces `participants` (still available as `split.participants`):

| Kind | Input | Rule |
|---|---|---|
| `Equal(participants)` | who takes part | weight 1 each |
| `Exact(amounts)` | an amount per person | each > 0, sum = expense amount (checked by `Expense`); no allocation |
| `Shares(shares)` | whole shares, 1..1 000 | weight = shares |
| `Percent(basisPoints)` | percent with two decimals (25,5 % = 2 550) | each > 0, sum = 10 000; weight = basis points |

`Split.shares(amount, payer, me)` computes the amounts; `myBalance` uses it. `Split.without(member, me)` serves
member removal with redistribution (ADR-020): equal and shares drop the member, percent and exact give the member's
part to the others in proportion to what they had (again with `allocate`, remainder to me).

### 4. The expense form
- A mode selector (Equally / Exact amounts / Shares / Percent) under "Split"; each participant gets a value field in
  the non-equal modes. Switching mode starts from an even split (amounts and percentages allocated like above,
  one share each), so the user only adjusts it. A participant who joins a shares split starts with one share.
- Validation stays in shared Kotlin (`SplitInput`): per-value errors (`SplitValueError` with ADR-009 codes) appear
  once a value was edited or Save was attempted; for exact amounts and percent the form shows what is left to assign
  or how much it is over (`SplitRemainder`), and Save stays disabled until it adds up.
- Each participant's resulting share is shown next to their name (`ParticipantItem.share`), so the user sees who
  gets the extra kopiyka before saving.
- Percent input accepts `,` or `.` and at most two decimals; values are shown back with `.`, like `AmountParser.toInput`.

## Consequences
- Sample data still uses equal splits without remainders, so the sample balances are unchanged.
- A server implementation must use the same allocation and remainder rule; the kernel tests are the reference.
- SwiftUI gets the split modes with the catch-up (ROADMAP).
