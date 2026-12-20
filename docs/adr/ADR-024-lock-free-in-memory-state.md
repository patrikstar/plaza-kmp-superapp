# ADR-024: Lock-free in-memory state

- **Status:** Accepted (Split's repository moved to the database, [ADR-027](ADR-027-one-app-database-and-split-on-room.md); Auth keeps this pattern)
- **Date:** 2026-12-19
- **Amends:** [ADR-020](ADR-020-split-groups-members-balances.md) (writes were serialized with a `Mutex`)
- **Refines:** [ADR-021](ADR-021-sign-in-email-password-otp.md), [ADR-023](ADR-023-exchange-rates-and-network-client.md)

## Context
The in-memory stand-ins for the backend (`InMemoryGroupRepository`, `InMemoryAuthRepository`) read, change and
publish their whole state on every write, so two concurrent writes could lose one. They serialized writes with a
`Mutex` and kept id counters in a `var` beside the state. The rates cache (ADR-023) already did without a lock.

Options:
1. **One immutable `State` in a `MutableStateFlow`, changed with compare-and-set (`update`)** — chosen. No locks,
   no suspension, the state and its id counters change together or not at all.
2. `Mutex` around every write — correct, but a lock to reason about, and the counter `var` stays outside the state.
3. `@Volatile` / `synchronized` / atomics per field — several fields can't change atomically together.

## Decision
- Mutable shared state in client code is one immutable value (a `data class State`, id counters included) in a
  `MutableStateFlow`. No `Mutex`, `@Volatile` or `synchronized` unless an ADR says why.
- Writes go through `update { }`, or `updateAndReturn { }` (`core:common`) when the write has a result (a new id).
  The lambda may run again when another write gets in first, so it is pure: no I/O, no randomness, no writes
  elsewhere. Randomness and I/O happen before or after it (a new one-time code is drawn before the update).
- A validation inside the lambda throws: nothing is written, and `outcomeOf` turns the error into `Outcome.Failure`.
  A failure that must still write (a wrong one-time code counts an attempt) returns the error from the lambda and
  throws it after the write.
- Values outside `State` (the auth `Session`) are set with one plain assignment after the write succeeded.

## Consequences
- Ids come from the counter in `State`, so a retried write can't use up ids twice; they stay unique for the life
  of the repository.
- A test with real threads (`Dispatchers.Default`) checks that concurrent Split writes all land.
- Under heavy contention a write may run its lambda several times; with in-memory data that is cheap.
