# CI triage

Maps a red CI run to its correct fix. `author-ci-fix.yml` reads this file from
`main` and works from the table below; it gets exactly one repair attempt per
commit, so a guess is expensive and stopping is cheap.

CI runs the tasks of `./gradlew build` as four jobs in parallel. A fifth checks the
submodule pins on a PR, and a sixth lints the workflow files. A last job aggregates them
all. `.github/workflows/ci.yml` is the source of truth for the split:

| Job | Runs |
| --- | --- |
| `submodule-pins` | On a PR only: binge-ci's shared check that every submodule pin is merged upstream, unless the PR carries `hold` |
| `changes` | On a PR: decides from the changed paths which of `checks`, `tests`, `screenshots` and `release` can be affected (`.github/scripts/classify-changes.sh`), and tests that script and the shard script first. A skipped job is a decision, not a failure; the diff is in the job's summary. A push to `main` and the nightly run everything |
| `actionlint` | Not on the nightly: binge-ci's shared actionlint step over `.github/workflows/`, with shellcheck at warning severity |
| `checks` | `./gradlew build` minus the tasks the next three jobs own — Kotlin compile, `ktlintCheck`, `detekt`, `checkBaselineStaleness`, Android `lint`, `checkTranslationStaleness`, `checkTvMaterialSeparation`, `checkGrpcAlignment`, `checkGrpcResolved`, the debug assemble |
| `tests` | `testDebugUnitTest` and `koverVerify`, in every module (`:app`, `:data`, `:core:testing`) |
| `screenshots` | `:app:testDebugScreenshotsDefaultTestSuite`, as a matrix of three shards (`screenshots (0)`, `(1)` and `(2)`). `.github/scripts/shard-screenshots.sh` gives each shard its test classes, and every class is in exactly one. The job's result is the shards' together, so one red shard is a red `screenshots`. Each shard uploads its own `build-reports-screenshots-<n>` |
| `release` | `assembleRelease`, in every module — R8 with this app's keep rules, and lint-vital. On a PR only when a build file, the version catalog, `gradle/`, `gradle.properties`, a keep rule or `.pro` file, the manifest, `res/xml`, `res/raw`, assets, the release source set, `.gitmodules`, a submodule pin or a workflow file changes; always on a push to `main` |
| `build` | Nothing of its own. Waits on the other seven, and is green only if each ran or was skipped exactly as `changes` said. The pin check passes by being skipped outside a PR, and `actionlint` by being skipped on the nightly. It merges the four Gradle jobs' reports into the one `build-reports` artifact |

`build` is the check branch protection requires, and the one `author-ci-fix.yml` reads.
Its log only says which of the jobs failed. Read the failing job's log, not
`build`'s: that is where the error is. For `screenshots`, that is the failing shard's log, not the other two. The reports in `build-reports` come from
whichever jobs failed.

`checks` excludes tasks rather than listing them, so a gate added to `check` later
lands there. A red run whose log ends in a report you did not expect is still one of
these jobs, not a second gate that appeared from somewhere.

There is a coverage floor (`koverVerify`: 84% of the lines of `:app` and `:data` together, and 70% for `:data` on its own tests) and a screenshot
suite (`testDebugScreenshotsDefaultTestSuite`), and both are real, gating checks. There is
no `buf` here. `koverVerify` has no row below: raising coverage means writing a
real test, which is a judgment call about what to test, not a mechanical repair, so
a coverage-floor miss is a **stop** like any other failure the table does not name.
If the log shows a failure that is not in the table below, that is a **stop**, not
an invitation to improvise.

## The table

| Failure | Why | Fix |
| --- | --- | --- |
| `actionlint` reports an error in a workflow file | A workflow that does not parse or type-check, or a `run:` script shellcheck flags at warning severity | Fix it in the workflow file actionlint names, at the line it gives. **Never** remove the job from `build`'s `needs` or lower the shellcheck severity |
| `ktlintMainSourceSetCheck` / `ktlintTestSourceSetCheck` reports formatting | Style rule | Fix the formatting. `./gradlew ktlintFormat` fixes most of it mechanically; read the diff it produces rather than committing it blind. **Never** add a baseline or a disable comment |
| `detekt` reports a new finding | Static analysis the ktlint/lint pair does not do, gated at zero new violations against `detekt-baseline.xml` | Fix the code the finding describes, or argue it in review if it is a false positive. **Never** add to `detekt-baseline.xml` to make it pass |
| Android `lint` reports an error-severity issue | AGP's own checks, wired into `check` | Fix the code the issue describes. **Never** add `lint-baseline.xml`, `abortOnError = false`, or a `lintOptions` disable for the rule. A baseline in this repository silently lowers the bar for the reference implementation |
| Android `lint` reports `NewApi` | Code uses an API above `minSdk` 26 | Guard it with a version check or use the AndroidX-compatible call. Raising `minSdk` to make it pass is a **stop** — that is a product decision and it narrows who can install the companion |
| Kotlin compile error | Ordinary | Fix it. If a symbol from the contract stubs "does not exist", the app and the contract version it builds against disagree — fix the app, and if the contract is genuinely wrong that is a PR against binge-companions, not a change here |
| `:app:test` — a unit test fails | Ordinary | Fix the code the test is describing. Changing an assertion to match new behaviour is only correct when the PR deliberately changed that behaviour and says so |
| `testDebugScreenshotsDefaultTestSuite` reports a diff | A `@PreviewTest` frame no longer renders like its committed reference PNG | **Re-record only when every differing frame renders a screen or component this PR's own diff changed** (the gate `author-ci-fix.yml` sets with `rerecord_screenshots`). Run `./gradlew :app:updateDebugScreenshotsDefaultTestSuite --tests '<class pattern>'` scoped to those classes and commit only those PNGs; the workflow posts each frame's before and after for the review bot. **Stop** when a differing frame belongs to a screen the PR did not touch (a regression, or a stale base), and on a render error or an out-of-memory failure, which is not a diff. Leave the working tree clean and name the remedy in a PR comment |
| `checkModuleRules` reports "The module rules are broken in :module" | A module depends on a module or a library its row in `buildSrc/src/main/kotlin/ModuleRules.kt` does not allow, or has no row | Remove the dependency the failure names, or move the code that needs it to the module that may have it. Editing a row, or adding a module to the table to make the build pass, is a **stop**: the table is the design of the modules (#2163) and a person changes it |
| `checkBaselineStaleness` reports an entry `detekt-baseline.xml` holds that the code no longer produces | The failure output names each stale `rule in file` pair | Mechanical: delete the named entries from `detekt-baseline.xml`. **Never** add to the file instead |
| `Failed to apply plugin 'org.jetbrains.kotlin.android'` | AGP 9 has built-in Kotlin support and rejects the plugin being applied to a module | Remove the `apply` from the module that applies it. The root build's own `apply false` declaration is intentional — it puts a compatible Kotlin version on AGP's classpath — and is not the plugin this error is about; do not remove that one. Do not downgrade AGP. See the comment in `libs.versions.toml` |
| Manifest merger failure | Two manifests declare conflicting attributes | Read the merger report it points at. Resolve by making the declarations agree; `tools:replace` is a last resort and needs saying why in the PR |
| Gradle "could not resolve" / dependency failure | Usually transient, or a catalog edit | If the diff touched `libs.versions.toml`, fix that. Otherwise it is infrastructure — **stop** and say so |
| Missing SDK component or unaccepted licence | Runner image lacks a `compileSdk`/build-tools version | **Stop.** Changing `compileSdk` to whatever the runner happens to have is not a repair; it silently changes what the app compiles against |
| AGP requires a newer Gradle, or vice versa | The diff bumped one of the pair | **Stop** unless the diff itself intended the bump. Bumping the other one to match is a real change that deserves its own PR |
| Empty or unreadable log | Nothing to triage from | **Stop.** The workflow already handles this and comments on the PR |

## Verifying

Run only what failed, scoped:

```sh
./gradlew :app:ktlintCheck
./gradlew :app:detekt
./gradlew :app:lintDebug
./gradlew :app:test    # or :data:test, for a failure under data/
```

Do not run the full gate. CI does that on push.

## Never

- Add a ktlint baseline, a `lint-baseline.xml`, an entry to `detekt-baseline.xml`, or a disable comment for any of them.
- Set `abortOnError = false` or otherwise stop lint from failing the build.
- Exclude a source set from `check`.
- Raise `minSdk`, or change `compileSdk`, to make a failure go away.
- Loosen whatever guards the exported Service to make a test pass.

## When in doubt

A red build is not permission to redesign. Leaving the working tree clean and saying
why is a valid and preferred outcome; a wrong guess costs more than stopping.

One thing specific to this repository: it is a **reference** companion, read by
people writing their own. A repair that makes CI green by demonstrating a bad
practice has made things worse even though the build passed.
