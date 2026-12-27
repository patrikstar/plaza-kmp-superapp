# core/testing

Shared helpers for `commonTest` of presentation modules: `MainDispatcherTest` (extend it in every ViewModel test)
`FakeMoneyFormatter`, and `uah(minor)` / `eur(minor)`. Only `commonTest.dependencies` may use this module. A fake of one feature's repository
stays in that feature's `testing/Fakes.kt`.
