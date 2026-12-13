# BrightMarket listing

[BrightMarket](https://brightmarket.gzl.dev/) is the Light Phone III catalogue (gi-os). It has no server
of its own: a GitHub Pages repo, [`gi-os/brightmarket-index`](https://github.com/gi-os/brightmarket-index),
is the whole backend, rebuilt hourly from the GitHub API. The phone app fetches the resulting
`index-v1.json` and installs APKs straight from their release assets.

## The listing

| | |
|---|---|
| package | `dev.loosewire.lightfare` |
| name | Lightfare (the repo's own name — no separate field was submitted) |
| summary | the repo description, verbatim (bounded at 320 characters) |
| category | `health` |
| submission | issue [gi-os/brightmarket-index#185](https://github.com/gi-os/brightmarket-index/issues/185), opened through the portal with GitHub OAuth on 2026-12-13 |
| pull request | [gi-os/brightmarket-index#186](https://github.com/gi-os/brightmarket-index/pull/186) — checks passed; merging is the maintainer's call |

Nothing else has to be sent after that merge. The index follows releases on its own.

## What it reads from this repo

Everything below is read from the **default branch** or the **newest release**, every hour. A change
reaches the catalogue when it is pushed, not when it is announced.

| the catalogue | where it comes from | what it means for us |
|---|---|---|
| the APK | assets of the newest non-draft, non-prerelease release, after `apk_assets.pick_apk` — names containing `debug`, `unsigned`, `androidtest` or `test` are dropped, then exactly one must remain | attach exactly one release APK per tag. Two release-looking APKs refuse the app; a debug APK next to a release APK is fine |
| versionCode | parsed out of the APK's manifest (tag is only a fallback) | `versionCode` in `tool/lighttool.toml` must rise on every release, or the phone refuses the update |
| screenshots | `docs/screenshots/*.png|jpg|jpeg|webp`, **sorted by filename**, on the default branch; `screenshots/` and `.github/screenshots/` are the fallbacks | the numeric prefix is the display order, and `01-diary.png` is the cover |
| icon | `docs/icon.png` in this repo (then an F-Droid fastlane path, then the APK's launcher icon — an SDK tool has none, so without this file the tile draws a letter) | `docs/icon.png` is committed; `docs/icon.svg` is its source. Greyscale, squared and resized to 192 px by the catalogue, so the mark has to survive that |
| name, summary | what the submission asked for, else the repo's name and description | already right; changing the GitHub description changes the listing on the next build |

## What must not drift

- **The signing certificate is pinned.** BrightMarket pins the first certificate it sees
  (`CN=LightSDK Dev`, SHA-256 `b9c33e29b0ccad2bff11acab55f65a3c517ef4bc92cd9c77785366fa353d5f28` for
  0.4.1) and will not offer an update that changes it. Every BrightMarket release has to be signed with
  this key, or the rotation has to be arranged in `scripts/build_index.py` (`HANDOVERS`) before anything
  ships. A Tool Library build signed by Light is a different certificate and would need that handover.
- **`applicationId` is the listing's identity.** `dev.loosewire.lightfare` — never change it; a new id is
  a second app installed alongside, and every user loses their diary.
- **The newest release must stay installable.** The catalogue reads the `latest` release, so a broken APK
  or a two-APK release at the top of the list hides the app from new installs until it is fixed.

## Submitting something else

The portal (`/submit.html`) signs in with GitHub and only lists public repos the account administers. It
validates public + unarchived, a published release with one unambiguous `.apk`, an applicationId that is
not already indexed, and a category from its fixed set (`reading`, `utilities`, `games`, `media`,
`productivity`, `hardware`, `lifestyle`, `entertainment`, `communication`, `travel`, `health`). A pass
opens a PR; a fail comments the reason on the issue.
