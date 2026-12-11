# Tasks — agent-fork

Nothing here builds yet. The clean app is frozen by the owner's decision (*"we use the app as is"*), so this
change sequences the work that comes after it, starting with the server contract the agent build needs.

## Card 1 — Freeze the clean app, open the agent branch

- [ ] 1.1 Land the strategy: clean app = upstream and the Tool Library candidate; agent build = long-lived
      branch of the same repository.
- [ ] 1.2 Create the agent branch from the clean app's tip and record in `AGENTS.md` how the two stay in
      sync (merge clean → agent, never the reverse).
- [ ] 1.3 Add a build flag that selects the network adapter, so both builds come from one source tree.

## Card 2 — The server's nutrition surface for the phone

Runs in HealthForge, not here. Decides the contract before the phone code is written.

- [ ] 2.1 Enumerate what the phone needs: today's plan, the day's entries, add/update/delete an entry, the
      day's water and weight, and the targets in force.
- [ ] 2.2 Expose those as authenticated REST endpoints alongside the existing MCP tools, with the same
      validation; no workout data on this surface.
- [ ] 2.3 Write the contract into `docs/` and into a shared schema the phone can read.

## Card 3 — The agent build's sync

- [ ] 3.1 A network adapter in the agent build holding the token, with the clean build compiled without it.
- [ ] 3.2 Pull: today's plan and the day's targets on open, with the offline state visibly named.
- [ ] 3.3 Push: an entry logged on the phone reaches the server; a failure is retried once and then shown as
      pending, never silently dropped.
- [ ] 3.4 Failure of every kind degrades to the clean app's behaviour — the diary still reads and writes
      locally.

## Card 4 — The plan in the diary

- [ ] 4.1 A plan selector in the diary's day header (agent build only) showing the active plan and its meals.
- [ ] 4.2 Entries visible against the plan's meals, with the plain meal list still reachable.
- [ ] 4.3 The clean build draws none of it.

## Card 5 — The workout app

- [ ] 5.1 A separate clean app built to the same standard: sessions, sets, and the day's work, no plan, no
      server.
- [ ] 5.2 Its own agent branch against the workout side of HealthForge, once the clean app is finished.

## Gates

Every card: the app's own gates (`./gradlew :tool:testDebugUnitTest :tool:assembleDebug`,
`lightSdkValidateDependencies`), `openspec validate agent-fork --strict`, and a device check on the emulator
before the phone.

## Open decisions

- Which HealthForge identity the phone authenticates as, and whether the token is per-device.
- Whether the agent build syncs continuously or only on open.
