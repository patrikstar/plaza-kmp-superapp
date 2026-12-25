# ADR-031: Chat mini-app: an outbox, simulated people, Split group chats

- **Status:** Accepted
- **Date:** 2026-12-21
- **Amended by:** [ADR-035](ADR-035-chat-between-accounts.md): real people instead of simulated ones, no giving up after
  15 seconds; money and Split groups are hidden until their mini-apps sync. `IncomingPayments` is gone with
  [ADR-036](ADR-036-banking-on-the-server.md);
  [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): money through `transfers:api`, a message has only its id
- **Refines:** [ADR-027](ADR-027-one-app-database-and-split-on-room.md) (seven more tables in `plaza.db`),
  [ADR-029](ADR-029-banking-ledger-cards-and-paging.md) (keyset paging, now for a list that changes while it is read),
  [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md) (a number on a tile),
  [ADR-004](ADR-004-module-map.md) (`split:api` and `banking:api` grow),
  [ADR-030](ADR-030-banking-payments-to-other-people.md) (payments made for Chat, and money from other people)

## Context
The super-app gets a messenger: direct chats and a chat for every Split group. There is no server yet (M6), so nobody
is on the other side. The parts that are hard in a real messenger (sending offline, order, no duplicates, unread
counts) should be real now, and the server should replace only what is simulated.

### Sending
1. Call the other side from the screen and store the message on success: nothing works offline, and leaving the
   screen loses the message.
2. **Store the message and queue it in one transaction; a sender that lives as long as the app empties the queue** —
   chosen. The screen only writes to the database. A message has a client-made UUID, so a repeated send is
   recognized as the same message.
3. WorkManager: survives a killed process, but is Android-only and brings nothing without a server.

### The other side
1. Replies written straight into the database: the simulation would be spread over the repository.
2. **An interface `ChatRemote` (send, events, connection) with `SimulatedPeople` behind it** — chosen. A WebSocket
   client takes its place in `ChatDataModule`; tables, repository and screens stay.

### Who I can write to
1. Split's people directly: they are only names inside a group.
2. **Chat's own contacts, linked to Split members** — chosen. A contact is what a server's user is matched with later.
   A person in two user-made groups is two contacts, since Split doesn't know they are the same; the picker shows the
   group next to the name.

### Money
1. Chat has its own payment form: Banking's account choice, limits and one-time code would exist twice.
2. **Chat only asks how much; Banking's send screen does the rest, and the card in the chat follows the payment** —
   chosen. Banking stays the only owner of money; a card can't say something else than the account does.

How the card learns about its payment:
1. `CompletedPaymentHandler` (ADR-030) reports completed payments only; a card also shows ones on their way and
   rejected ones.
2. **Chat reads Banking's payments with its own reference, as a list it can read again at any time** — chosen. There
   is nothing to deliver or to miss: a payment settled while Chat wasn't running gets to its card on the next start.

## Decision
- **Storage**: `chat_contact`, `chat_conversation`, `chat_participant`, `chat_message`, `chat_reaction`,
  `chat_outbox`, `chat_demo_seed`. A conversation's id comes from what it is with (`direct:<contact>`,
  `group:<split group>`), so it can't be created twice. `sent_at` always grows within a conversation, even when the device's clock goes back.
- **Outbox**: one message at a time, in the order written. No connection: tried every 2 seconds, and at once when it
  comes back; after 15 seconds the message is *not sent* and waits for a tap. A refusal fails at once and doesn't
  block the next message. A retried message moves to the end, where the others will see it.
- **Quotes, edits, deletion, reactions**: a long press opens them. An outbox entry says only what kind of change it is;
  the content is read from the message when it is sent, so the other side gets the latest and a message deleted while
  offline never goes out. These entries wait for the connection as long as it takes; only a message is given up on, and
  whatever was queued for it goes with it. A quote shows the message as it is now: edited or deleted too. Only my own
  messages can be changed, at any time. A deleted one stays as "Message deleted", because the others saw it; one that
  was never sent just disappears. A person has one reaction to a message, out of six offered.
- **Statuses**: sending, sent, read, not sent. "Read" can arrive before the answer to the send and is never undone.
- **Simulated people**: read a message, write for a moment, answer with a scripted line by topic, in English or
  Ukrainian, and sometimes with a reaction; in a group they quote what they answer. They don't edit or delete.
  Several messages in a row get one answer. An answer on its way is lost when the app is closed. The chat
  list's menu switches the connection off and on, to show all of the above.
- **Money**: in direct chats only; in a group it wouldn't be clear who pays. "+" next to the field: an amount in UAH or
  EUR, then *send* or *ask for it*. A message carries the card (payment or request, amount, status: not paid yet, on its
  way, paid, came back). Money can't be edited or deleted, and a payment's card is never "not sent": the money has
  moved, so it waits for the connection as long as it takes. A request that came back can be paid again.
- **Money and Banking**: `PaymentReference` (`chat:transfer:<message>:<conversation>`, `chat:request:<message>`) goes
  with the payment, and `PayFromChat`, implemented in `app:graph`, opens the send screen with it. `banking:api` gets
  `ReferencedPaymentsSource` (payments by the start of their reference) and `IncomingPayments` (money from a person,
  once per id: `chat:incoming:<message>`). Demo contacts have a made-up card number, which takes any currency; for
  people from Split the number is typed.
- **Simulated people and money**: they pay what I ask for after a few seconds, thank for what arrived, say when it came
  back, and ask me for money when I ask what I owe. A payment they were about to make is lost when the app is closed;
  the request then stays unpaid.
- **Split groups**: `SplitMembersSource` in `split:api`; Chat follows it while the app lives. A removed member can't
  write any more, their messages stay. Split opens the chat through `OpenGroupChat`, implemented in `app:graph`.
- **Paging**: as in ADR-029, newest first, drawn from the bottom. A chat reloads with every message and status, so a
  reload asks for as many messages as were loaded; with only the first page, someone reading older messages would be
  thrown to the newest.
- **Unread**: a message is read when the conversation is on screen (resumed), not when its ViewModel exists. The
  total is a `MiniAppBadge` in `core:navigation`, which Home shows on the tile
  (since [ADR-045](ADR-045-tabs-and-account-page.md) the number on its tab).
- **Design system**: `CountBadge`; `PlazaScreenScaffold` gets a small app bar with a subtitle and a bottom bar.

## Consequences
- The schema changed while `plaza.db` stays at version 1 (no migrations before release, ADR-027): an installed debug
  app needs its data cleared.
- Messages go out only while the app's process lives. A server needs push notifications and a background send.
- Room's `@Upsert` isn't used: it recognizes a conflict by the text of Android's `SQLException`, which host tests
  don't have. Insert-or-ignore, then update.
- iOS-SwiftUI got its chat screens in the SwiftUI catch-up (Amendment 1); iOS-Compose shows them through the shared UI.

## Amendment 1 (2026-12-24): the conversation in SwiftUI
- The messages come through `PagedItems` (ADR-029 Amendment 1). Kotlin has them newest first; the screen turns the rows around and starts at
  the bottom (`defaultScrollAnchor`). **Rejected:** a list flipped upside down, as `reverseLayout` does it in Compose: in SwiftUI it is a trick
  that mixes up VoiceOver and the insets of the bars.
- The menu of a message is a sheet, as on Android, and not the system's context menu, which can't show a row of reactions. A choice goes to
  Kotlin once the sheet is gone: iOS can't show the question about deleting while a sheet is still closing.
- The text field has its own text and compares it with what Kotlin has at that moment, not with the last state it was given: that one comes
  a moment later and would take a letter back.
