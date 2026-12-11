# Tasks — self-hosted-sync

Sequencing: this change edits `ui/SettingsScreen.kt` and adds a Room migration, both of which the
`ui-choice` card is touching today. It starts only after that card merges.

Two cards, two repos, in this order:

- `healthforge` `add-device-sync` — the server half. Land first: the phone's gate needs a server
  that speaks the contract.
- `lightfare` `self-hosted-sync` — the phone half.

## 1. Contract and docs (this change, done at intake)

- [x] `docs/sync-protocol.md` — transport, versioning, shapes, the three procedures, failure table
- [x] `openspec/changes/self-hosted-sync/{proposal,design}.md` and the `sync` / `settings` deltas
- [ ] `docs/self-hosting.md` — one page, one command (blocked on D1)
- [ ] `AGENTS.md` — amend the network non-negotiable (blocked on owner confirmation of the wording)

## 2. Phone: storage and refs

- [ ] `sync_marks` table + migration in `Databases.kt` (new table only; no `ALTER` on existing entities)
- [ ] `clientRef` assigned in `DiaryRepository.log` and in quick add, stored with the entry
- [ ] every local mutation — log, edit, delete, water, weight — writes or bumps its mark in the same
      transaction, `at` = the row's `clientUpdatedAt`
- [ ] Backfill rule for pre-existing rows: `lf:<id>:<created_at>`, computed on demand, never stored twice
- [ ] `deleteEntry` writes a `tombstone` mark in the same transaction
- [ ] `rejected` state survives a restart and clears when the row is edited
- [ ] Pure JVM tests for ref derivation, pending selection, tombstone pruning, rejected handling

## 3. Phone: client

- [ ] `data/remote/SyncClient.kt` on `HttpURLConnection` — no Ktor, no new dependency
- [ ] `normalizeServerUrl` ported from the LP3 client's proven rule (origin only, no path/query/credentials)
- [ ] `handshake` before the first push; protocol ≠ 1 refuses with the number named
- [ ] `push` with the batch built from queued marks; accepted/stale/rejected applied in one Room transaction
- [ ] `days` pull over the open day + six, merged by the five reconcile rules in the contract
- [ ] `state` read applied to `TargetEntity` with `source = "server"`, cached for offline rendering
- [ ] the two triggers (button, single foreground attempt) and cancellation on `onAppPause`
- [ ] JVM tests over a stub server: accepted, stale, rejected, 401, protocol mismatch, timeout,
      reconcile-adopt, reconcile-delete, local-wins-while-queued

## 4. Phone: Settings

- [ ] `SELF-HOSTED SYNC` section after `FAT SECRET SEARCH`: `SERVER`, `SYNC`, status row
- [ ] Origin entry screen reusing the existing typed-entry screen shape
- [ ] Disclosure panel reusing `FatSecretDisclosure`'s shape and confirming control
- [ ] Failure vocabulary from `docs/sync-protocol.md` § Failure table, on the row only
- [ ] `TARGETS FROM SERVER` on the home target line when the plan comes from the server

## 5. Verification (owner-visible)

- [ ] Emulator against a local HealthForge: log three entries, `SYNC NOW`, web diary shows them
- [ ] `SYNC NOW` twice: count unchanged
- [ ] **Airplane mode**: log two entries, close the app, reopen with no network — both are there and
      counted; restore the network, reopen — both land on the server with no duplicate
- [ ] Edit a pushed entry's grams, sync: the web shows the new grams
- [ ] Delete a synced entry, sync: gone from the web diary
- [ ] Entry added on the web for today, sync: appears on the phone
- [ ] Stop the server: every screen still reads, row says unreachable with the count
- [ ] Device pass on the LP3: layout, wheel focus order, no request while the panel is dark
- [ ] Screenshot **and** `uiautomator` dump for each new screen

## 6. Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
npx -y @fission-ai/openspec@latest validate self-hosted-sync --strict
```

No `versionCode` change in this change; the release bump, listing text and submission stay
owner-only.
