# ADR-031: Chat mini-app: an outbox, simulated people, Split group chats

- **Status:** Accepted
- **Date:** 2026-12-21
- **Refines:** [ADR-027](ADR-027-one-app-database-and-split-on-room.md) (seven more tables in `plaza.db`),
  [ADR-029](ADR-029-banking-ledger-cards-and-paging.md) (keyset paging, now for a list that changes while it is read),
  [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md) (a number on a tile),
  [ADR-004](ADR-004-module-map.md) (`split:api` grows)

## Context
The super-app gets a messenger: direct chats and a chat for every Split group. There is no server yet (M6), so nobody
is on the other side. The parts that are hard in a real messenger (sending offline, order, no duplicates, unread
counts) should be real now, and the server should replace only what is simulated.

This ADR covers text messages and what can be done with them. Money in a chat comes next, on the same outbox.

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

## Decision
- **Storage**: `chat_contact`, `chat_conversation`, `chat_participant`, `chat_message`, `chat_reaction`,
  `chat_outbox`, `chat_demo_seed`. A conversation's id comes from what it is with (`direct:<contact>`, `group:<split group>`), so
  it can't be created twice. `sent_at` always grows within a conversation, even when the device's clock goes back.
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
- **Split groups**: `SplitMembersSource` in `split:api`; Chat follows it while the app lives. A removed member can't
  write any more, their messages stay. Split opens the chat through `OpenGroupChat`, implemented in `app:graph`.
- **Paging**: as in ADR-029, newest first, drawn from the bottom. A chat reloads with every message and status, so a
  reload asks for as many messages as were loaded; with only the first page, someone reading older messages would be
  thrown to the newest.
- **Unread**: a message is read when the conversation is on screen (resumed), not when its ViewModel exists. The
  total is a `MiniAppBadge` in `core:navigation`, which Home shows on the tile.
- **Design system**: `CountBadge`; `PlazaScreenScaffold` gets a small app bar with a subtitle and a bottom bar.

## Consequences
- The schema changed while `plaza.db` stays at version 1 (no migrations before release, ADR-027): an installed debug
  app needs its data cleared.
- Messages go out only while the app's process lives. A server needs push notifications and a background send.
- Room's `@Upsert` isn't used: it recognizes a conflict by the text of Android's `SQLException`, which host tests
  don't have. Insert-or-ignore, then update.
- iOS-SwiftUI gets its chat screens in the SwiftUI catch-up; iOS-Compose shows them through the shared UI.
