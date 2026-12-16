# CLAUDE.md

Conventions for this repository. The agent workflows in `.github/workflows/` read
this file from `main` and treat it as the source of truth; so should you.

## What this repository is

An Android client and admin console for a Seerr, Jellyseerr or Overseerr server, and the reference
companion app for [Binge](https://github.com/ScottCooper92). Those are its two jobs, in that
order for the person installing it and in the other order for the person reading it.

As a client and console, it works with the server the user already runs. It manages requests,
issues, users, the blocklist, the server's settings pages and its notifications, on a phone and on
Android TV. It is also becoming a discovery client on the phone: Movies and TV hubs, title search,
and title, person and collection pages, with requesting as the primary action on every title page.
Seerr's API is the only data source for it. An earlier decision said browsing for titles was
Binge's job or the server's web client's (#26, and the closed #34). That decision was reversed on
purpose, because this app is used more than Binge is; the epic is #2039. Discovery is always on,
so a first run shows it. The user's own Discovery setting turns it off, and the app is then exactly
as it was.

As a companion, it is what Binge talks to. Binge ships as a plain TMDB client with zero
bundled providers; a companion app is a separate APK that exports a bound Android Service
implementing a contract from
[binge-companions](https://github.com/ScottCooper92/binge-companions). This one implements
REQUEST v1 against the connected server, including the advanced-request options (server, profile and
folder) that Binge renders itself over the same service.

The contracts live in that repository and are authoritative there. **Nothing in this
repository defines a contract.** A change to the wire format is a PR against
binge-companions, and this repository consumes the result.

Status is pre-alpha, at contract parity: the exported Service serves every REQUEST v1
operation against the connected server, the capability set is derived from the signed-in
user's permissions and the server's profile, the console covers the server end to end, release
builds are shrunk and signed from a tag, and the app ships in English and Spanish. The device lane
runs a minified debug build, not the release variant, so it proves the release keep rules hold
across a real Binder and nothing more (`docs/device-smoke.md`). A release build admits Binge through
its published Play App Signing certificate. Versions are tagged, attached to GitHub Releases and
uploaded to Play's internal testing track; moving one on is done in the Play Console. The Play listing
under `docs/listing/` waits on its screenshots.

The contracts, the SDK and the companion kit are consumed as source: `binge-companions/` is a git
submodule of the binge-companions repository, and `settings.gradle.kts` includes it as a composite build. So is the
shared design system, `design-system/` (binge-design-system): the screens are built
from its theme and components, which is what makes this app read as part of Binge's
family without depending on it. The brand deliberately does not follow — `theme/SeerrTheme.kt`
passes the design system's `BingeExpressiveTheme`/`BingeTvTheme` this app's own indigo
`BingeBrand` in place of Binge's amber (#281), so the two apps share every component and
still read as two products at a glance. `.gitmodules` is an agent-governed path, so an author
bot's commit can revert a change to it — bump a submodule in a commit of its own,
and check every pin after any bot push.

A third included build, `homelab-core/`, is private: it provides `com.cooper.homelab:app-services` (the bug-report link,
the shake filter, the review prompt and the tip billing) and `com.cooper.homelab:testing` for tests. CI fetches it through a minted read-only token, and a checkout without access to it fails to build.

This app is all rights reserved (`LICENSE`): no licence is granted to copy, modify or distribute its code, name or
artwork (`ASSETS.md`, `TRADEMARKS.md`). Versions released earlier stay under the licence they shipped with. Third-party
libraries keep their own licences, listed on the app's Open-source licences page. The contracts in binge-companions stay
Apache-2.0.

## The one rule everything else serves

**This app is the reference implementation of a companion, and it behaves like any other.**

The repository is all rights reserved, whether or not it is public: it grants no licence to copy it. It is still
called the reference companion, because the contract in binge-companions is public and this
app is the worked example the contract is checked against. That makes "it works" insufficient
on its own — the question is whether this is the implementation you would point to as the right one.

The practical consequence: no shortcut that depends on being first-party. This
companion has no privileged relationship with Binge, gets no special-cased
behaviour, and must work through the same public contract and the same handshake as
anyone else's. If something here only works because both ends share an author, it
is a bug in the contract or a bug in this app, and it needs to be one of those two
rather than a private arrangement.

## Talking to the host

- **Feature detection never uses version numbers.** A peer discovers what the other
  end can do from the handshake's capability set, and ignores enum values it does
  not know. Version numbers answer "can we parse each other?" and nothing else.
- **Errors are gRPC status codes**, never fields on a response message. Map Seerr's
  failures onto the codes the contract documents rather than inventing a shape.
- **Page every list, and send artwork as a URL rather than bytes.** The Binder
  transaction limit is about 1 MB and it is a hard ceiling, not a guideline. This is
  the constraint most easily forgotten on a small test library and most reliably hit
  on a real one.
- **Media is identified as media type + TMDB id (+ season/episode).** Translating
  that into Seerr's own id space is this app's job. That translation is the single
  most interesting thing this repository demonstrates, so it belongs in one clearly
  named place rather than spread across call sites.
- The exported Service is the attack surface. Whatever guards it — the handshake, a
  `SecurityPolicy` — is load-bearing and is not something to loosen to make a test
  pass.

## Talking to the server

Three servers share one API and not one feature set, and a user's account decides what they may
change, so **every feature is gated on three things, and a screen reads the gate rather than the
raw facts behind it** (`docs/server-compatibility.md` has the full list):

1. **Lineage and version**, from `GET /status` into `SeerrServerProfile`: which endpoints exist.
   Overseerr stopped at 1.x; Jellyseerr and Seerr are one lineage that kept adding.
2. **The signed-in user's permissions**, from `GET /auth/me` into `SeerrPermissions`: what the
   server would let this user do. `ADMIN` implies everything.
3. **The server's public settings**, from `GET /settings/public`: what the administrator turned on.

A feature that ignores a gate is a screen that shows a control the server will refuse, which is
the bug users report as "it does not work". This is a different rule from the host's
"capabilities, never versions": the host contract is versioned by capability because it is ours
to design; the server's API is versioned by release because it is not.

## Modules

`:app` is the application. `:data` is an Android library under it that holds the Seerr client (`seerr/`), the connection and its
credential stores (`auth/`), the demo's transport and fixtures (`demo/`), the Room cache and its stores (`data/`), the discovery repositories (`discover/`), and the request
models, and the request and slider mappings, that those stores and repositories import. It has no Compose, Activity, Hilt or vendor SDK, so `di/` stays in `:app` and builds its classes by hand.
Its packages keep the names they had as one module, so a file's package does not say which module it is in.

`internal` stops at the module boundary. Declare something `internal` in `:data` unless `:app` calls it, and a test in `:app` that
needs an internal of `:data` belongs in `:data`. What tests in both modules share, such as the fake server and the ciphers, is in
`:core:testing`, which `:app` and `:data` take as `testImplementation`. It is test support only: it has no detekt gate and is in no coverage figure. The Room schemas are in `data/schemas`, committed.

`:core:ui` holds what every screen shares: `ui/state` (the skeletons, message dialogs, sheets and scaffolds), the theme, the route types and the shell's tabs, and the small helpers that more than one feature calls. It depends on `:data` and the design system, and has no Hilt, Dagger or vendor SDK. `:feature:discover` holds discovery on the phone (the hubs, grids, title search, and the title, series, person and collection pages with the request sheet). `:feature:admin` holds the admin console: requests, issues, users, the blocklist and the server's settings pages. A feature depends on `:data` and `:core:ui` and never on another feature, and may use Hilt, because its view models are injected. What one feature needs from another arrives through a route type in `:core:ui` or a composition local that `:app` fills (`LocalRequestDetail` is the example). `:app` keeps the nav host, every route's entry (`*Entries.kt`), the Home hub, the settings hub and the settings search, the television surface, the exported Service and the Hilt graph.

The frames and the unit tests of the screens in these modules stay in `:app`, whose `screenshots` suite and `test` source set compile against its whole classpath, so a declaration a test or a frame uses is public. Moving a feature's tests and frames into its module is a separate step of #2163. A module's strings live in its own `res/`, and `:app` reads one through an import alias (`UiR`, `DiscoverR`, `AdminR`). A string two features read belongs in `:core:ui`. A PR that adds a module also updates this section.

What each module may depend on is the table in `buildSrc/src/main/kotlin/ModuleRules.kt`, and `checkModuleRules` holds the build to it. A new module gets
a row in the same PR, with what it may depend on and why. A row changes when the design of the modules does, not to get a build green.

## Kotlin, Gradle and Android

- Kotlin via AGP's built-in support, `jvmTarget` 17, built and tested on JDK 21. The JDK runs the
  build; `jvmTarget` decides the bytecode, so moving one does not move the other.
- `compileSdk` 37, `minSdk` 26, `targetSdk` 36, and the AGP in `libs.versions.toml` — matching
  Binge, so the extraction is a code move rather than a toolchain negotiation.
- The `org.jetbrains.kotlin.android` plugin is declared `apply false` in the root
  build and never applied. AGP 9 has built-in Kotlin support and rejects the plugin
  being applied, but compiles with whichever Kotlin Gradle plugin is on the build
  classpath, and the declaration is what puts 2.4.21 there — never older than the version the included
  binge-companions build compiles the contracts and SDK with. See the comment in
  `libs.versions.toml`.
- The version catalog is `libs.versions.toml` at the repository root, not under
  `gradle/`, matching Binge so a version bump applies the same way to both.
- Tests are JUnit 4, matching what the extracted code brings with it. Scope Gradle
  to a module (`:app:test`, `:data:test`) rather than running the whole tree when you are checking
  one thing.
- A Robolectric test needs no `@Config` for the SDK: each module with Robolectric tests carries its own
  `src/test/resources/robolectric.properties` (`:app` and `:data`), which pins `sdk=34` and a plain `Application`
  for the whole module, and a `RobolectricDefaultsTest` in that module asserts it. Do not pin them per class again. `@Config` is for what a test genuinely
  varies — a `qualifiers` string, say. The pin matters because the fallback is `targetSdk`
  36, whose sandbox requires Java 21: unpinned, a test passes on JDK 21 and dies on a JDK 17
  machine before its body runs.

## Screens and ViewModels

The code was ported with these conventions and mostly keeps them. They are written down here
because this file is what the bots read, and an unwritten convention is one the next screen drifts
from without anyone noticing.

**State.** Every screen's state is a sealed interface: `Loading`, a data variant, and `Error` where
the screen can hard-fail. Never a flat class with `isLoading`-style flags. A screen's state is
its own type, and its data variant is named `Ready`. There is no shared generic `UiState<T>` here,
unlike Binge.

A flat data class is allowed for a screen whose top level is always interactive, with loading kept
elsewhere — and it carries a KDoc saying so. `LogsUiState` and `BlocklistDetailUiState` are the two. `LogsUiState` holds only the query, while
loading and failure belong to the paging flow. `BlocklistDetailUiState` starts from a row the user
already has, so the page is interactive at once and the best-effort lookup fills in after.

**Streams.** A ViewModel exposes **one** `StateFlow` for its state. Two other public flows are
allowed and no more: `Flow<PagingData<T>>`, which has to stay separate because `PagingData` is a
one-shot stream, and one-shot events. Anything else — a version counter, a "deleted" flag, a
refresh tick — is either state or an event, and belongs in one of the two.

Events use a per-screen sealed type, held as a private `MutableSharedFlow(extraBufferCapacity = 1)`
and exposed with `asSharedFlow()`.
Never expose a `MutableStateFlow`. Collect with `collectAsStateWithLifecycle`.

An editor page on the shared library's editor (`SettingsEditorViewModel`, `CommitFormViewModel`) holds its events in a `Channel`
instead, read as one `Flow<PageEvent>`: the library's own events and the page's are one stream, each delivered once to the one
collector, and one that arrives before it is kept for it. It is still one state flow and one event flow.

A page that saves as it is made (`SettingsEditorViewModel`) says how its save is checked: it passes a `ReadBackCheck`, `everything()` where
the server stores what it is sent and `normalised { … }` where it tidies a value, and its `write` returns the record read back from the
server, never the draft it was given. A change the server answered and did not keep is then a failed save (`SaveFailure.NotKept`), not a
"Saved" the next screen contradicts. A test fixture for such a page keeps what it is sent (`keepRecord`), as a real server does.

A screen whose result must outlive a rotation may hold its events in a buffered `Channel` too, read as `receiveAsFlow()`. A
channel hands each event to one collector, so such a screen has exactly one: an entry that also passes the flow to a child
folds both uses into one flow with `onEach`, and never collects it twice.

That flow has no replay, so **a test subscribes before the action, through `awaitEvent`**
(`core/testing/src/main/.../util/AwaitEvent.kt`). `act(); vm.events.first()` is a race the test loses by
hanging, and a plain `async` before the action is the same race with a longer fuse: it is queued on
the test scheduler and has registered nothing yet. `awaitEvent` starts undispatched, so it has
subscribed by the time it returns.

**Sharing.** The policy follows what the screen is:

| Screen | Policy |
| --- | --- |
| Root: home, setup, TV home | `WhileSubscribed(5_000)` |
| List root | `Lazily`, with a `setScreenVisible` hook the entry calls from a `DisposableEffect` |
| Detail keyed on an id | `Lazily` |

A `Lazily` list root without the hook never refreshes on return. And a hook that re-reads
`connection.authenticatedUser()` or `connection.profile()` re-reads nothing: both are cached for the
life of the connection, so a scope that must see a server-side change asks for
`refreshAuthenticatedUser()` or `refreshProfile()` instead. Where a user read up to a minute old will
do, as on returning to the app or opening a Manage sheet, `recentAuthenticatedUser()` saves the round trip.

**Resources.** Every dp comes from `res/values/dimens.xml` through `dimensionResource`; no `.dp`
literals in production code. Every user-visible string comes from `strings.xml`, with its Spanish
in `values-es` — the Gates section covers what happens if it does not.

**Structure.** A screen composable orchestrates and delegates to focused children. About 300 lines
is the signal to split a file by concern, and 400 is too long. Route entries live in `*Entries.kt`
files by area. There is no automated length gate here. Binge's custom detekt rules are not all shared:
binge-ci ships only the four comment rules, and `FileLength` is not among them, so length is held in review. One file is
exempt: `seerr/SeerrApi.kt`, the Retrofit interface. It holds one declaration per Seerr endpoint, so
its length is the server's API. Binge makes the same call with its `FileLength` baseline entry.

**Navigation tests.** Two kinds, and they answer different questions. A stand-in `NavDisplay` with the real
strategy and metadata (`DetailPaneStackTest`, `HomeRootSwapTest`) pins the pane logic on its own, and is cheap.
`RealNavHostRule` hosts the real `SeerrNavHost` under Hilt on Robolectric, with the app's own entries, ViewModels
and stores against a `ScriptedSeerr`; only `DeviceKeysModule` is replaced. Reach for it when the question is
whether the real entries are wired the way the pane logic assumes: a journey across screens, a rotation, a
retry. A rotation there is a real activity recreate, so the back stack comes back through saved state.

**Where a screen's commit goes.** A filled primary button pinned in the footer (`FormActionPlacement.Footer`) when the action is the reason the screen exists and finishes it: connect, send, request, create, report. Editing an existing setting saves as it is made, with no button. A top-bar text "Save" (`FormActionPlacement.TopBar`) is only for a multi-field edit that must apply together, and stays disabled until something changes. A single toggle or choice applies at once. One primary per screen; a top-bar action is a verb, never an icon alone; a destructive action sits in an overflow menu or behind a confirm.

**Messages: a snackbar for a result, a dialog for a cause and a next step.** (The phone. The TV shows results in place and
has no snackbars.) The design system's `docs/messages.md` has the worked example.

- **Snackbar:** the outcome of a tap, one short sentence that reads in full at 1.3x font. It may carry one action
  (Retry, Undo) and goes away by itself.
- **Message dialog** (`BingeMessageDialog`): any message that explains why something failed **and** what the user can do
  about it, however short. A title says what happened, the body gives the cause and the next step, and one OK acknowledges
  it. It does not go away by itself. It is an acknowledgement, not a confirmation, so it has exactly one action; a choice is
  `BingeConfirmDialog`.
- **In place:** a failed load stays an error screen with Retry.
- **A red footer:** the one exception, for a sheet whose pinned primary action failed to send and got no answer. The button
  turns red with a short reason for a few seconds, and a tap in that time opens `BingeConfirmDialog` with the full cause and
  Retry. Use it only for a failed send from a sheet with a pinned primary; everything else keeps the forms above.
- **A snackbar never carries text the user must read to act.** Text the server supplies, such as a rejection's reason, has
  no length bound, so it belongs in a dialog. Do not turn every message into a dialog: a short result, or a refusal with
  nothing to act on, stays a snackbar.

**Where the code does not follow this**, it is an open issue rather than a line here: a list of
departures in this file goes stale faster than it is read. There is no standing exception to the
stream rule: an editor's pickers' choices are its state's extras (`EditorState` or `CommitState`).

## The demo

**Try the demo** on the sign-in screen runs the whole app on canned data with no server, so a reviewer with none can use
every part of it (`docs/listing/app-access.md`). It is the `demo` package: `DemoTransport` answers every call to the reserved
address `demo.seerr.invalid` from an in-memory `DemoModel`, before the network, in every client `SeerrApiFactory` builds. The
screens and the exported Service call the real `SeerrApi` and cannot tell. Rules that keep it honest:

- **The data is hand-authored from the app's own DTOs.** None of it is recorded from a real server, so it holds no real name,
  address or content. A change to a DTO breaks the demo at compile time, which is the point.
- **A write changes a later read**, until the demo is exited or the process ends. Nothing is stored. Exit is Disconnect: it clears
  the model and the credentials.
- **The demo is never carried off the device.** The Block Store carrier skips it, at the save and at every start.
- **An endpoint the demo does not serve says so**: a 501 the screens already show as a server error, and that never counts against
  the connection's health. Add a route when a screen needs one; do not make a screen special-case the demo.
- **Nothing in the app asks "is this the demo"** except to say so: the tag, the exit wording, the Settings rows that make no sense
  without a server, the demo-only "View as" and "Sheet states" rows, the handshake's provider name, and the `demo` property on analytics (`DemoSession`, read in the one `DemoAnalyticsDecorator`, so no call
  site asks). Behaviour does not fork.

## Gates

`./gradlew build` is the whole gate, and everything below turns it red. The list is the checks
`build` pulls in through `check`; `app/build.gradle.kts` is where to confirm it.

CI runs that same set of tasks as four jobs in parallel: `checks` runs `build` minus the tasks the
other three own, and `tests`, `screenshots` and `release` run those. `screenshots` is a matrix of three
shards, each rendering a share of the test classes chosen by `.github/scripts/shard-screenshots.sh`, and its
result is the shards' together. On a PR, `submodule-pins` checks
that every submodule pin is merged upstream, and `actionlint` lints the workflow files. A first job, `changes`,
decides which of the four a PR can affect: a docs-only diff skips every Gradle job, a diff that cannot move a frame
skips `screenshots`, and `release` runs on a PR only when a build file, the version catalog, `gradle/`,
`gradle.properties`, a keep rule or `.pro` file, the manifest, `res/xml`, `res/raw`, assets, the release source set,
`.gitmodules`, a submodule pin or a workflow file changes (Binge builds release only on a tag).
The rules are the lists in `.github/scripts/classify-changes.sh`, tested by `classify-changes.test.sh`. For the Gradle
jobs and `screenshots` a path in no skip list runs the job. `release` is the reverse, an allow-list: a path runs it only
if `release_input` names it, so a new R8 input (a new build file or keep-rule directory) is added there or the PR skips
R8. A push to `main` and the nightly run everything, so a break the filter missed shows right after the merge. A last job,
`build`, waits on all of them and is green only if each ran or was skipped exactly as `changes` said; a skipped job
counts as passed, so branch protection still sees one result. The pin check passes by being skipped
outside a PR, and `actionlint` by being skipped on the nightly. It is the check branch
protection requires, and the one the bots read. `ci.yml` explains the split. A gate added to `check` lands in `checks` without
touching `ci.yml`, because that job excludes tasks rather than listing them.

- Kotlin compilation.
- The unit tests (`test` in every module: `:app`, `:data` and `:core:testing`; the other modules have none of their own yet).
- `ktlintCheck` — the ktlint plugin wires itself into `check`.
- `detekt` — static analysis of the Kotlin itself, which ktlint and Android lint do not do.
- **Android lint** (`:app:lint`) — AGP wires this into `check` too. It is easy to
  forget it is running until it fails, because nothing in the repository names it. The
  translation checks are pinned to error there: a locale is complete or it does not exist, so
  an English string added without its Spanish is a red build.
- `checkTranslationStaleness` — a reworded English string whose translation was not re-read.
  Fix or re-read the translation it names, then `./gradlew updateTranslationHashes`.
- `koverVerify` — line coverage below the floor.
- `testDebugScreenshotsDefaultTestSuite` — a `@PreviewTest` frame that no longer renders like its committed
  PNG. The screenshots test suite is not part of `check` the way ktlint and AGP's lint are, so
  `app/build.gradle.kts` wires it in by hand; a local `build` and a CI build therefore ask the same
  question.
- `compileDebugAndroidTestKotlin` — the instrumentation tests no longer compile against the code and the
  contracts. The device lane runs them on `main`, so without this a break there is found five commits late.
  It compiles them and runs none.
- `checkGrpcAlignment` — the catalog's `grpc` is not the one `binge-companions`' own catalog sets. It compares the two
  catalog files, at the root.
- `checkGrpcResolved` — an `io.grpc` module on the release or unit-test runtime classpath that
  resolved to a version other than the catalog's `grpc`. The SDK brings `grpc-binder` at
  binge-companions' catalog version, so a `grpc` bump here needs the `binge-companions` submodule
  bumped to a revision on the same release, in a commit of its own. This one is this repository's own code, because the
  shared check reads files and not the resolved graph.
- `checkIncludedBuildAlignment` — a library that resolves on `releaseRuntimeClasspath` to a different major version than an
  included build's own catalog compiled against (`design-system`, `homelab-core`, `binge-companions`). The included build's code can
  call methods the resolved version no longer has, and nothing else fails until it runs. A BOM is not held itself, but the libraries it
  manages are: the catalog's BOM is resolved at its own version and its libraries compared like a pinned one. Bump the included
  build's submodule to a revision on the same major, in a commit of its own, before moving the version here.
- `checkModuleRules` — a module that depends on what its row in `buildSrc/src/main/kotlin/ModuleRules.kt` does not
  allow: another module off its list, or a forbidden library anywhere on its resolved classpath (for `:data`: Compose,
  Activity, navigation, the design system, Hilt, Dagger or a vendor SDK). A module with no row fails too. It runs in
  every module's `check`, and the failure names the dependency to remove. This is this repository's own code: binge-ci's
  `binge.gates.module-rules` resolves every project's classpaths from the root, which fails under `org.gradle.parallel`.
- `checkBaselineStaleness` — an entry in `detekt-baseline.xml` that the code no longer produces.
  An orphaned entry reads as debt still owed and absorbs the next real finding of that rule in
  that file. Delete the entry.
- `checkTvMaterialSeparation` — a Material 3 import under `ui/tv`, or a tv-material import anywhere
  else. The two libraries share simple names, so the wrong import compiles. `theme/SeerrTheme.kt`, in
  `:core:ui`, which runs the gate itself, is the one allowed crossing: it projects the colour schemes into tv-material's.

Five of these are binge-ci's shared gates rather than this repository's own code: the detekt wiring (comment rules
included), `checkTranslationStaleness`, `checkBaselineStaleness`, `checkTvMaterialSeparation` and `checkGrpcAlignment`. They come from
`binge-ci/gradle-plugins`, a submodule pinned to the same binge-ci release as the workflows, and
the build files only configure them. Move the submodule and the workflow pins together.

`build` depends on `check`, which is what pulls everything after the compile and the tests in.
The device lane (`device-smoke.yml`) is not part of it: it runs on `main`, weekly and on request,
and proves the release keep rules across a real Binder.

There is no `buf` in this repository, so do not look for one and do not report a finding as though
one had caught it.

### Screenshot frames

Frames live in `app/src/screenshots/kotlin/…`, each a `@Composable` carrying both `@PreviewTest`
and one of the multipreviews in `SeerrPreviewMatrices.kt` (two copies, below); the PNGs are committed under
`app/src/screenshotsDefaultDebug/reference/…`. When a change is meant to alter a frame, re-record with
`./gradlew updateDebugScreenshotsDefaultTestSuite`, look at the regenerated PNGs, and commit them in the same
commit as the code. That is the only way to accept a change; there is no override flag.

**The frames pin the locale, and the design system's cells do it for them.** This app is one module, and
its `debug` variant is both what the frames render and what carries the AAPT2 pseudolocales.
`values-en-XA` is a closer match for a bare `en` than the untagged default folder, so an unpinned frame
records every string accented and bracketed. The design system's cells pin `SOURCE_LOCALE`, and
`SeerrPreviewMatrices.kt` builds this app's annotations from its public device specs and that locale. They are
local only because a multipreview binds its theme wrapper by class: the wrappers there subclass the design
system's and set `SeerrBrand`. Keep a cell's spec the design system's own, so its baseline keeps the same name.

**A pull request renders a small set of the cells, and the nightly the rest.** `SeerrPreviewMatrices.kt` has two copies under
`app/src/screenshotMatrices/`, `full` and `pr`, with the same annotation names. `-Pscreenshots.set=pr|full` (default `full`) picks
the one the `screenshots` suite compiles, and `ci.yml` passes `pr` on a pull request only. A push to `main` and the nightly run
`full`. The `pr` copy keeps the worst-case cell of each annotation and leaves the second-locale and small-font annotations with no
`@Preview`; those frames are the nightly's, and a red nightly opens "Nightly screenshot frames are failing". A frame that renders
nothing on a pull request must be in `NIGHTLY_ONLY` in `ScreenshotSetsTest`, or that test fails. When you add or change a cell,
change both copies. `docs/screenshot-sets.md` has the rest, including how to record.

### detekt

Config is the root `detekt.yml`, with `buildUponDefaultConfig = true`, so it records only
deviations from detekt's defaults. It is Binge's config minus everything that does not transfer.
The four comment rules come from binge-ci: `detektGate { commentRules = true }` loads them in every module, and their
thresholds are the shared ones, which `detekt.yml` repeats under `binge:`. `BannerComment` bans ruler comments,
`ConsecutiveInlineComments` caps a run of `//` lines at three, `DeclarationCommentShouldBeKDoc` makes a declaration's doc a
KDoc, and `KDocLength` caps a KDoc at six lines of prose, block tags not counted. A longer explanation belongs in `docs/`. A
change to a rule is made in binge-ci. The community Compose ruleset is tuned per-file to Binge's own composables, so adopting
it is a measurement pass rather than a port.

detekt is 2.x, the version the shared gate applies, so `detekt.yml` and the baseline use 2.x's rule and key names.
It runs on production `src/main` only, and **with type resolution** — `binge.gates.detekt` wires
the compile classpath onto the task. Without that classpath `UnsafeCallOnNullableType`, the `!!` ban,
loads and silently never fires.

Type resolution cannot see what a compiler plugin generates. Write `serializer<Foo>()`, not `Foo.serializer()`: the second is
unresolved in detekt's analysis, and every expression built on it loses its type, so a `!!` or `runCatching` there is not
flagged (#1813). `./gradlew detekt` prints "N compiler errors found during analysis". N is 3 today, the symbols that live in
`src/debug`; a higher number means a rule has gone blind somewhere, and its messages need `detekt { debug = true }` to read.

`runCatching` is banned in `app/src/main` by `ForbiddenMethodCall`: the SDK's `attempt` (`com.binge.companion.sdk`) is the one
idiom, because `runCatching` also catches the cancellation a cancelled scope sends. The rule sees into the stdlib
through the same type resolution.

`detekt-baseline.xml` grandfathers what existed when the ruleset was switched on, so the gate is
**zero new violations** rather than zero total. Do not add to it: a new finding is either fixed or
argued with in review. The baseline should only shrink. Each module has its own: `detekt-baseline.xml` for `:app` and
`data/detekt-baseline.xml` for `:data`, because the staleness check would call an entry stale from the wrong module.
`:core:testing` has no detekt gate and no baseline. Its files were test sources, which detekt never scanned, and running it on them
reported findings in code that was only moved. The reason is also in `core/testing/build.gradle.kts`.

### Coverage

`koverVerify` holds `:app` to **84% of lines**, a number measured (the suite was at 86.4%) rather
than inherited — Binge's 70 comes from its own per-module layout. The figure is measured over `:app`, `:data`, `:core:ui`, `:feature:discover` and `:feature:admin` together
(`kover(project(":data"))` and one line for each other module), the same code it covered when they were one module: ViewModels, the Seerr client, the stores and the
exported service. `:data` also holds itself to **70%** on its own tests, which measured 71.2%; raise it as the stores and the client
gain tests of their own, and do not lower it.

What is excluded is generated code and Android entry points: Hilt's graph and the whole `di`
package, Room's `*_Impl*` including the inner classes it emits, `*ComposableSingletons*`,
`*PreviewData*`, every Activity the manifest declares and the Application class, and every `@Composable` by
annotation — UI appearance is not a line-coverage question. Nothing is excluded for merely lacking
tests, and the patterns match fully-qualified names, so each needs its leading `*`.

`:core:testing` is test support and is in neither figure.

The weak spots the figure is honest about are `ui/state` (now in `:core:ui`) and `ui/tv`. Cover them and raise the
floor; do not lower it.

**Never silence a gate instead of fixing it.** Do not add a ktlint baseline, do not
add `ktlint` disable comments to make a file pass, do not add a `lint-baseline.xml`,
do not set `abortOnError = false`, do not exclude a source set from `check`, do not
add to `detekt-baseline.xml`, and do not edit a row of the module map to let a dependency through.
Formatting failures are the cheapest class of failure to fix properly. A lint
baseline is worse than it looks: it silences the finding permanently and silently,
in a repository that is meant to be the reference implementation.

## Follow-ups

Anything worth doing that does not belong in the diff in front of you becomes a
GitHub issue, not a TODO comment and not a line in a PR description.

The test is **scope, not severity**. A low-severity problem that reaches beyond the
current diff is still an issue; a serious problem inside the diff is a change to
make now. "Worth tracking", "worth confirming" and "shouldn't fall off the backlog"
all describe issues that should have been filed.

Dedupe against the open backlog before filing, and label it using the labels the
repository already has rather than inventing new ones.

## Commits and pull requests

**Open every PR from `.github/pull_request_template.md`** (`gh pr create --body-file` it, then fill it in, or paste its checklist into your body). Tick only the checks you ran locally on the final head, and say what you left to CI and why. The review bot reads the ticks against this PR's earlier CI runs, so a ticked check that failed one of them is a finding.

- Conventional-commit subjects (`feat:`, `fix:`, `docs:`, `chore:`), imperative mood.
- One reviewable idea per PR. A PR that adds a contract call and refactors the build
  is two PRs.
- A PR that changes how this app talks to the host says in its body which contract
  version and which capabilities it relies on.
- Documentation in this repository is written in plain, direct English — short
  sentences, one idea each. Match the surrounding prose rather than introducing a
  different register.

## Agent workflows

`.github/workflows/` holds a review bot and four author bots, adapted from
binge-companions for this repository. They act only on PRs carrying the `agent`
label.

**That label is maintainers-only.** Applying it grants an agent code execution with
this repository's secrets in scope. Do not apply it to a PR you have not read, and
never to one from a fork — the workflows already refuse fork PRs, and that guard is the
control, not a formality, whether the repository is public or private.

**Add `hold` only when a human must do the merging.** `hold` withholds the bot's merge: the PR is
still reviewed and kept current, but a maintainer lands it. Add it alongside `agent` only when the PR
changes how the bots review or merge (`.ai/agents/`, `.github/workflows/`, or these label rules themselves), when it needs a check
on a device first, or when it isn't ready to merge (a stack to land by hand, or a PR waiting on a
decision or another repository). Everything else, including `CLAUDE.md`, skills and docs, takes
`agent` alone and merges once reviewed and green.
