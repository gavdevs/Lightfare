# submission build specification (delta, sdk-pristine)

## ADDED Requirements

### Requirement: The upstream trees stay byte-identical to v0.4.2

`sdk/`, `plugin/`, `lint-rules/` and `builder/` SHALL contain only upstream `v0.4.2` code. No commit
on any branch SHALL modify them. When the tool needs behaviour the SDK does not offer, that behaviour
SHALL live in `tool/`.

`scripts/check-sdk-pristine.sh` SHALL compare all four trees against the `upstream-v0.4.2` tag and
exit non-zero when any file differs, naming the changed paths.

#### Scenario: a local SDK patch is attempted

- **WHEN** any file under `sdk/`, `plugin/`, `lint-rules/` or `builder/` differs from `upstream-v0.4.2`
- **THEN** `scripts/check-sdk-pristine.sh` exits non-zero and prints the changed paths

#### Scenario: the tag is missing

- **WHEN** the `upstream-v0.4.2` tag is not present in the clone
- **THEN** the script exits non-zero and prints the commands that fetch it
- **AND** it does not report the trees as pristine

#### Scenario: a clean tree

- **WHEN** all four trees match upstream `v0.4.2`
- **THEN** the script exits zero and says so

### Requirement: The tool scrolls with its own container

The tool SHALL render a barless panel through `dev.loosewire.lightfare.ui.FareScroll`, a `Column`
with `fillMaxSize` and `verticalScroll` that draws no bar and reserves no gutter. Call sites SHALL
keep their existing `modifier` — padding, weight and width included — so the rendered layout does
not change. The tool SHALL NOT reference `LightScrollBarPosition.None` or any other SDK value absent
from upstream `v0.4.2`.

#### Scenario: a barless panel renders

- **WHEN** a screen that used `LightScrollBarPosition.None` is shown
- **THEN** its content scrolls inside `FareScroll` with no scroll bar and no reserved gutter
- **AND** the same padding, spacing and scroll behaviour as before apply

#### Scenario: no reference to an unpatched SDK value

- **WHEN** `tool/` is compiled against pristine `v0.4.2`
- **THEN** it resolves every SDK symbol it uses

### Requirement: The release gate uses the builder's command

Before any submission the release check SHALL run the Tool Library builder's own configuration:

```
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
```

That build stages the tool module the way their server does and SHALL pass before a tag is created.
`AGENTS.md` SHALL list this command and `scripts/check-sdk-pristine.sh` in its gates.

#### Scenario: a submission candidate

- **WHEN** a version is prepared for the Tool Library
- **THEN** `scripts/check-sdk-pristine.sh` passes
- **AND** the tool-only, unsigned, arm64-v8a release build of `:tool` passes
