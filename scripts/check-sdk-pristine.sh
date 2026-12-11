#!/usr/bin/env bash
# sdk/, plugin/, lint-rules/ and builder/ are upstream v0.4.2 code. Light's build server uses its
# own copy of them, so a local patch compiles here and fails there. Fail loudly instead.
set -euo pipefail
cd "$(dirname "$0")/.."
git rev-parse -q --verify upstream-v0.4.2 >/dev/null || {
  echo "check-sdk-pristine: missing the upstream-v0.4.2 tag; run:" >&2
  echo "  git remote add upstream https://github.com/lightphone/light-sdk" >&2
  echo "  git fetch upstream refs/tags/v0.4.2:refs/tags/upstream-v0.4.2" >&2
  exit 2
}
changed="$(git diff --name-only upstream-v0.4.2 -- sdk/ plugin/ lint-rules/ builder/)"
if [ -n "$changed" ]; then
  echo "check-sdk-pristine: SDK code was modified; their builder will not see it:" >&2
  echo "$changed" >&2
  exit 1
fi
echo "check-sdk-pristine: sdk/ plugin/ lint-rules/ builder/ match upstream v0.4.2"
