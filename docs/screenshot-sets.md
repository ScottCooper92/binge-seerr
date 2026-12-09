# Screenshot sets

A pull request validates a small set of the screenshot cells. A push to `main` and the nightly validate all of them (#3094).

## The two copies

`app/src/screenshotMatrices/full/…/SeerrPreviewMatrices.kt` has every cell. `app/src/screenshotMatrices/pr/…` has the same
annotation names with fewer `@Preview` lines. `-Pscreenshots.set=pr|full` chooses which copy the `screenshots` suite compiles.
The default is `full`, and any other value fails the build.

The `pr` copy keeps the worst-case cell of each annotation: the dark theme, the largest font scale, the tablet and the TV. It
drops the light theme of components and `phone-light` on a section root.

## Nightly-only frames

Some frames exist to look at a second locale or a small font scale: Spanish, font 1.3, TV Spanish and TV font 1.5. Their
annotations have no `@Preview` in the `pr` copy, so a pull request does not render them. The plugin fails a frame with no
`@Preview`, so `app/build.gradle.kts` leaves those frames out of a pull request run. It finds them from the `pr` copy itself,
through `buildSrc/src/main/kotlin/ScreenshotSets.kt`.

`ScreenshotSetsTest` holds the rest:

- both copies name the same annotations, and the `pr` cells are a subset of the `full` ones;
- every frame has a cell in the `pr` copy, unless its annotations are in `NIGHTLY_ONLY`;
- `NIGHTLY_ONLY` is exactly the annotations the `pr` copy leaves empty.

Adding a name to `NIGHTLY_ONLY` is a decision a reviewer sees. Do it only for a second locale or a small font scale.

## Changing a cell

Change both copies. Record with `./gradlew updateDebugScreenshotsDefaultTestSuite`, which uses the `full` set, so every
reference PNG is recorded. Validation ignores a reference that nothing produces, so a cell left out of the `pr` copy needs no
deleted PNG.

## CI

`ci.yml` passes `-Pscreenshots.set=pr` on `pull_request` and `full` otherwise. The nightly has a report job of its own for the
screenshots, "Nightly screenshot frames are failing". It closes on the next green run. The record workflow and
`consumer-canary.yml` stay on the `full` set.
