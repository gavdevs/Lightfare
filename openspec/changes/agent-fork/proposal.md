# agent-fork

## Why

Lightfare's nutrition diary is in better shape than HealthForge's Light Phone app, so it replaces it: the
phone app becomes Lightfare and HealthForge keeps the backend, the web app and the coach. The owner wants two
things at once that pull in opposite directions:

- *"use the app exactly as it is… the app is really good right now"* — the clean app is finished for now;
- *"connect it to the MCP server as a fork so that I can actually chat with the agents and add the details"*
  — an agent-connected build that can be told what to eat and can report what was eaten.

A single build cannot be both. The app that goes to the Light Tool Library must keep the non-negotiables it
already states (network only to Fat Secret, no accounts, no telemetry). A build that carries a token for the
owner's server and talks to it cannot be submitted.

So: **one codebase, two builds**, and the same shape for the workout app that comes next.

## What changes

- **The clean app is the upstream.** It is what the owner runs today, what the Tool Library gets, and what a
  stranger can install with no server. Nothing about its behaviour changes in this change.
- **The agent build is a fork of the same repository**, not a second app: a long-lived branch that adds one
  network adapter and the surfaces that depend on it. Upstream reaches it by merge, so the UI never diverges
  into two apps.
- **One database, three clients.** The system of record is HealthForge's SQLite database. The web app, the
  MCP tools and the agent build all read and write those same tables through the same services — MCP is not
  a transport the phone carries, and the phone does not get a second store. The transport to the phone is an
  authenticated HTTP surface built on the existing data layer; the identity of an entry is the server's row,
  and the phone's Room database in the agent build is a cache of it, not another source of truth.
- **The plan belongs to the agent build.** In the clean app a diary lists meals and nothing else. In the agent
  build the day's plan arrives from the server and the diary shows it — a plan selector in place of the plain
  meal header — and the app carries no workout information, because workouts get their own app.
- **The workout app follows the same shape**: built clean and finished first, then a fork that talks to the
  workout side of HealthForge. It is the second Tool Library candidate.

## Out of scope

- Submitting anything to the Tool Library.
- Any server-side change to HealthForge beyond a nutrition-only surface for the phone.
- Syncing the clean app's diary anywhere.
