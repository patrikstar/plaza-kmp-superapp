# ADR-035: Chat between real accounts

- **Status:** Accepted
- **Date:** 2026-12-22
- **Refines:** [ADR-031](ADR-031-chat-outbox-and-simulated-people.md) (the other side is real, the simulated people are gone),
  [ADR-034](ADR-034-app-session-with-the-server.md) (the first data that comes back after a sign-out),
  [ADR-032](ADR-032-server-foundation.md) (a second feature module, `server/chat`)
- **Amended by:** [ADR-036](ADR-036-banking-on-the-server.md): the live connection also carries other features' signals,
  and the app shares one between them (`LiveConnection`);
  [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): money in direct chats is back;
  [ADR-050](ADR-050-marketplace.md): a conversation can start with a person's id, and only whoever typed an email sees it

## Context
Accounts exist (ADR-033), so two people can write to each other. The app must keep what ADR-031 gave it: screens read only
the database, and sending works offline. The server is the source of truth: a signed-out phone is empty, and the next
sign-in brings everything back.

### Finding a person
1. A list of all users: anybody could read who has an account.
2. **By the exact email** — chosen. It does tell whether an email has an account, which signing in never does (ADR-033);
   accepted, because without it nobody can be added. Limited to 20 tries in 10 minutes per user.
3. Invitations to accept: safer against strangers, but another flow on both sides. Can be added in front of this.

### How changes reach the phone
1. Asking every few seconds: slow, and mostly for nothing.
2. Messages inside the WebSocket: two ways to receive a message (live, and after being offline), and a lost frame is a
   lost message.
3. **The WebSocket only says that a conversation changed; the app fetches what it lacks over REST** — chosen. There is one
   way to receive, the same after a second or a month offline, and losing a signal loses nothing.

### What "what it lacks" means
1. By time: clocks differ, and an edit or a reaction has no new time.
2. **A version per conversation, one higher with every change** — chosen. A message keeps the version it last changed at; the
   app remembers the version it has seen and asks for messages changed after it.

## Decision
- **API** (`feature/chat/contract`, `/v1/chat`): the conversations, adding a person, a conversation's changes in pages, and
  `PUT` / `DELETE` for messages, reactions and "read up to". Ids of messages come from the app, and every write can be
  repeated: the second one changes nothing. `live` is the WebSocket.
- **Signals**: `connected`, `changed` (conversation, version), `typing`. The app fetches everything once *before*
  connecting (that also renews an expired token) and again on `connected`, so nothing falls between the two.
- **Order**: the server's time orders a conversation, and is unique in it. Until a message is accepted it has the phone's.
- **Not sent yet wins**: while the outbox holds my edit or reaction, a sync doesn't overwrite it. A deletion is final on both
  sides.
- **Outbox** (changes ADR-031): messages wait for the connection as long as it takes, not 15 seconds. That limit was made
  for a simulation; the server recognizes a repeated message, so waiting has no risk. *Not sent* now means that the server refused.
  "Read" goes through the outbox too, one entry per conversation.
- **Reconnecting**: after 1 second, then twice as long each time, up to 15. The screens say "Waiting for the connection…".
- **Sign-out**: a sync checks inside its transaction who is signed in. The session ends before the data is erased, so a late
  answer can't put old messages into the next user's database.
- **Contacts**: whoever I added, and whoever wrote to me. The added person sees the conversation with its first message.
- **No made-up data on the server**: the demo account is gone; registration works with any address, thanks to Mailpit.
- **Deleting an account** deletes its conversations for the other person too.
- **Hidden until their mini-apps sync**: money in a chat (`Conversation.canUseMoney`), because the payment would exist on one
  phone only, and chats of Split groups, whose members are only names. Their cards, and showing groups, stay in the code;
  `SplitMembersSource` and `OpenGroupChat` were removed and come back with Split's sync.

## Consequences
- **Messages arrive only while the app runs.** Push notifications are the next step for Chat.
- **One server instance**: signals go to the connections of the same process. Several need PostgreSQL's `LISTEN/NOTIFY` or
  a broker; the data is ready for it.
- Anybody who knows my email can write to me. Blocking is not there yet.
- What still waits in the outbox is lost on sign-out; the dialog says so.
- The database changed at version 1 (ADR-027): an installed debug app needs its data cleared.
- iOS-Compose gets the same through shared code; not run while iOS is paused.
