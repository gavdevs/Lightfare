#!/usr/bin/env bash
# Cut a Lightfare release from merged main: build, checksum, tag, publish.
#
#   scripts/release.sh 0.1.0-alpha.1
#
# Refuses on a dirty tree, a branch that is not main, or a tag that already exists.
# The APK is the SDK-dev-signed release build (minified), not a debug build.
set -euo pipefail

VERSION="${1:?usage: scripts/release.sh <version, e.g. 0.1.0-alpha.1>}"
TAG="v${VERSION}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/.local/share/light-tern-toolchain/android-sdk}"
export JAVA_HOME="${JAVA_HOME:-$HOME/.local/opt/temurin21}"

[ "$(git rev-parse --abbrev-ref HEAD)" = "main" ] || { echo "not on main" >&2; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "working tree is dirty" >&2; exit 1; }
git rev-parse -q --verify "refs/tags/${TAG}" >/dev/null && { echo "tag ${TAG} exists" >&2; exit 1; }
git fetch -q origin main
[ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || { echo "main is not pushed" >&2; exit 1; }

COMMIT="$(git rev-parse --short HEAD)"
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies :tool:assembleRelease

APK="$(find tool/build/outputs/apk/release -name '*.apk' -print -quit)"
[ -n "$APK" ] || { echo "no release APK produced" >&2; exit 1; }

mkdir -p dist
OUT="dist/lightfare-${VERSION}.apk"
cp "$APK" "$OUT"
( cd dist && sha256sum "lightfare-${VERSION}.apk" > "lightfare-${VERSION}.apk.sha256" )

NOTES="$(mktemp)"
cat > "$NOTES" <<EOF
Lightfare ${VERSION} — MVP, built from main at ${COMMIT}.

Nutrition diary for the Light Phone III: calories, macros and 12 micros on one panel,
meals by day with copy-forward, water, intermittent fasting, and a food database that
ships in the app (USDA SR Legacy, 7,793 foods). No account, no key, no network.

Install: copy the APK to the phone and open it, LocalSend it, or add it to BrightMarket.

- APK: \`lightfare-${VERSION}.apk\`
- SHA-256: see \`lightfare-${VERSION}.apk.sha256\`
- Signed with the Light SDK dev keystore (debug certificate) — this is a personal build, not a
  Tool Library submission.
EOF

git tag -a "$TAG" -m "Lightfare ${VERSION}"
git push -q origin "$TAG"
gh release create "$TAG" \
  "dist/lightfare-${VERSION}.apk" "dist/lightfare-${VERSION}.apk.sha256" \
  --title "Lightfare ${VERSION}" --notes-file "$NOTES" --prerelease

echo "released: $(gh release view "$TAG" --json url -q .url)"
echo "sha256:   $(cut -d' ' -f1 "dist/lightfare-${VERSION}.apk.sha256")"
