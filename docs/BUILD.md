# Build and gate commands

These are the commands that actually work in this repo. The gate block inside `AGENTS.md` is stale on
one point: **do not pass `-PlightSdk.path=`**. The SDK is in-tree and listed directly in
`settings.gradle.kts`; that property belongs to repositories that keep the SDK in a separate checkout.

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21

./gradlew :tool:testDebugUnitTest                 # JVM domain tests
./gradlew :tool:assembleDebug                     # APK at tool/build/outputs/apk/debug/
./gradlew :tool:lightSdkValidateDependencies      # dependency allowlist + import policy
npx -y @fission-ai/openspec@latest validate add-lightfare-mvp --strict
```

Notes:

- First build downloads Gradle and dependencies; allow several minutes and never report a gate as
  green without the exit code.
- `:tool:lightSdkValidateDependencies` is the policy gate: it fails on any dependency outside the
  SDK's allowlist and on blocked imports (`android.app.*`, `android.content.Context`, reflection,
  `getSystemService(`, `startActivity(`, …).
- The debug build is signed with the SDK's dev keystore (`sdk/keys/lightsdk-dev.jks`), which is what
  the owner installs for testing.
