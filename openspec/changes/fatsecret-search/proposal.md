# Fat Secret search in the app

## Why

Every food in the APK today comes from a bundled USDA catalogue. The owner wants the real
Fat Secret API in the app now, with the credit shown, using his IP-whitelisted access the same
way HealthForge does — this is his personal build, and a proper proxy comes before any toolbox
submission.

## What changes

- The add screen searches Fat Secret when credentials are configured and the network allows,
  falling back to the bundled catalogue when they are not.
- Fat Secret results map into the app's own nutrient model, keep grams canonical through the
  service's servings, and are cached locally so a logged food stays readable offline.
- `POWERED BY FAT SECRET` appears wherever Fat Secret data is shown.

## Impact

- Capability `fatsecret-search` (new). This is the app's **first network path** — `AGENTS.md`'s
  "no network in v1" no longer holds and must be amended by the owner.
- Code: new `data/remote/FatSecretClient.kt`, `data/remote/FatSecretMapping.kt`,
  `data/RemoteFoodCache.kt`, `ui/AddScreen.kt`, `ui/FoodDetailScreen.kt`.
- Credentials never enter git; they are injected at build time from a local file.
- Uses only allowlisted dependencies (okhttp/ktor are already permitted).
