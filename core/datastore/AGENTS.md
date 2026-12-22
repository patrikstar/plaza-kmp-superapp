# core/datastore

Typed DataStore for small app data (ADR-025), used only by `data` modules.
- One file per feature: `directory.protoDataStore(fileName, serializer, scope)`, bound as a Koin `single` (DataStore
  fails if two instances open one file).
- Stored classes are `@Serializable` with `@ProtoNumber` on every field and defaults for all of them: numbers are
  the file format, never reuse or renumber one. Enums are stored by an explicit stable value, not by ordinal or name.
- `DataStoreDirectory` comes from each assembler: `filesDir` on Android, `iosDataStoreDirectory()` on iOS.
- A file with secrets: `serializer.encrypted(deviceFileCipher(keyName))` (ADR-034). The key name is never changed.
- Tests use `FakeFileSystem` (okio-fakefilesystem).
