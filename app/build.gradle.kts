import org.gradle.api.attributes.Attribute
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.aboutlibraries.android)
    alias(libs.plugins.ktlint)
    id("binge.gates.detekt")
    id("binge.gates.baseline-staleness")
    alias(libs.plugins.kover)
    id("binge.gates.translation-staleness")
    id("binge.gates.tv-material-separation")
}

// Assets the app bundles that are not a library, such as the demo picture's film artwork, are credited on the Open-source licences
// page through entries of their own here, as ASSETS.md records them.
aboutLibraries {
    collect {
        configPath = file("config/aboutlibraries")
    }
}

// Crash reporting needs this app's own Firebase project, whose google-services.json is never
// committed: release.yml writes it from a secret. Without it neither plugin is applied, so a fork
// or a local build still builds, and crash reporting is simply off (the Crashlytics adapters in the shared `app-services-firebase` module do nothing without a Firebase app).
if (file("google-services.json").exists()) {
    apply(
        plugin =
            libs.plugins.google.services
                .get()
                .pluginId,
    )
    apply(
        plugin =
            libs.plugins.firebase.crashlytics
                .get()
                .pluginId,
    )
}

// PostHog's project key, from local.properties or the environment; blank means analytics is off.
val localProperties =
    Properties().apply {
        val file = rootDir.resolve("local.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }

// Blank is unset: a workflow passes a secret that was never set as an empty string, not a missing one,
// and an empty host would otherwise win over the default.
fun telemetryValue(
    key: String,
    default: String = "",
): String =
    localProperties.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: System.getenv(key)?.takeIf { it.isNotBlank() }
        ?: default

android {
    namespace = "com.cooper.binge.companion.seerr"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    // The screenshots test suite: the frames in src/screenshots and their references. The suite DSL needs both flags in
    // gradle.properties, or the frames compile nowhere and the tasks do not exist. Its name cannot be `screenshotTest`.
    testOptions {
        screenshotTests.create("screenshots") {
            engineVersion = libs.versions.screenshot.get()
            targetVariants.add("debug")
            // The frames render against the same Compose the app ships, and the validation API is what @PreviewTest resolves to.
            dependencies {
                implementation(project.dependencies.platform(libs.compose.bom))
                implementation(libs.compose.ui.tooling)
                implementation(libs.screenshot.validation.api)
            }
        }
    }

    defaultConfig {
        applicationId = "com.cooper.binge.companion.seerr"
        minSdk = 26
        targetSdk = 36
        // release.yml overrides both from the tag it builds; a local build keeps the placeholders.
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("VERSION_NAME") ?: "0.1.0"
        // The device lane's tests take the object graph from Hilt, so the runner swaps in Hilt's test
        // Application; it is the only instrumentation this app runs.
        testInstrumentationRunner = "com.cooper.binge.companion.seerr.SeerrHiltTestRunner"
        buildConfigField("String", "POSTHOG_API_KEY", "\"${telemetryValue("POSTHOG_API_KEY")}\"")
        buildConfigField("String", "POSTHOG_HOST", "\"${telemetryValue("POSTHOG_HOST", "https://eu.i.posthog.com")}\"")
    }

    // BuildConfig.DEBUG selects the caller policy: any caller on a debug build, the pinned Binge
    // certificate on release. A flag a user could flip must never make that choice.
    buildFeatures {
        buildConfig = true
        compose = true
    }

    // Generates the locale config from the values-<lang> directories present, so Android 13+ offers
    // this app in the per-app language picker and adding a locale is one directory.
    androidResources { generateLocaleConfig = true }

    // A locale is complete or it does not exist: the alternative is not English, it is Android's
    // per-string fallback rendering half a screen in each. Adding an English string means adding
    // its translation in the same change.
    //
    // UnusedResources is pinned too (#468): without it, a removed call site can leave its string
    // (and Spanish translation, and translation-hashes.txt entry) behind with a still-green build.
    lint {
        error +=
            setOf(
                "MissingTranslation",
                "ExtraTranslation",
                "MissingQuantity",
                "UnusedQuantity",
                "StringFormatMatches",
                "StringFormatCount",
                "UnusedResources",
            )
    }

    // The release keystore is never in the repository: the values come from keystore.properties at
    // the root (gitignored) for a local signed build, or from the environment in release.yml.
    // Without them the release build type gets no signing config at all, so it still builds
    // everywhere, but the output is an unsigned APK/bundle rather than a debug-signed one.
    val keystoreProperties =
        Properties().apply {
            val file = rootDir.resolve("keystore.properties")
            if (file.exists()) file.inputStream().use { load(it) }
        }

    fun signingValue(key: String): String? = keystoreProperties.getProperty(key) ?: System.getenv(key)
    val releaseStoreFile = signingValue("RELEASE_STORE_FILE")

    signingConfigs {
        // Committed rather than left to AGP's implicit debug config, which auto-generates
        // ~/.android/debug.keystore on first build if none exists: every machine (and every CI
        // runner with no persistent ~/.android) would then sign debug builds with a different key,
        // and installing one over an existing debug build signed by an earlier key fails as a
        // signature mismatch rather than updating it. Standard AOSP debug credentials
        // (alias/password androiddebugkey/android) — there's nothing secret in a debug key, that's
        // the whole reason it's shareable.
        getByName("debug") {
            storeFile = rootDir.resolve("app/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = rootDir.resolve(releaseStoreFile)
                storePassword = signingValue("RELEASE_STORE_PASSWORD")
                keyAlias = signingValue("RELEASE_KEY_ALIAS")
                keyPassword = signingValue("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // A package of its own, so a debug build installs beside a release one instead of over it:
            // the two are signed with different keys, and replacing one with the other means an
            // uninstall that takes the saved server connection with it. Binge does the same.
            applicationIdSuffix = ".debug"
            // en-XA lengthens and accents every string, ar-XB mirrors the layout: truncation and RTL
            // bugs found with no translation written. Debug only; they must never ship.
            isPseudoLocalesEnabled = true
            // Opt-in (`-PminifyDebug`) minified debug build: the one the device lane runs, so a keep
            // rule that goes stale fails there rather than on a user. BuildConfig.DEBUG stays true, which
            // is what lets the smoke test bind as a caller. Off by default: it would slow the dev loop.
            if (project.hasProperty("minifyDebug")) {
                optimization { enable = true }
            }
        }
        release {
            // One switch for code shrinking, resource shrinking and the default Android keep rules;
            // this app's own rules are the `keepRules` source set. Must stay identical to the
            // minifyDebug block above, or the lane stops proving what release ships.
            optimization { enable = true }
            if (releaseStoreFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    testOptions {
        // The TV focus tests drive a real D-pad through Robolectric on the JVM, against screens built
        // out of dimensionResource and stringResource, so they need the merged resources on the
        // unit-test classpath.
        unitTests.isIncludeAndroidResources = true

        managedDevices {
            localDevices {
                // The device lane's emulator (#86), driven by device-smoke.yml and never by ci.yml.
                // aosp-atd is headless and carries no Google APIs, which the smoke does not need.
                create("smokeAtdApi34") {
                    device = "Pixel 6"
                    apiLevel = 34
                    systemImageSource = "aosp-atd"
                }
            }
        }
    }
}

// A reworded English string is the one translation drift lint cannot see, so the hash of every
// translated source string is committed at the repo root and `check` fails when one moves. Fix or
// re-read the translation it names, then re-stamp with `updateTranslationHashes`. The gate is
// binge-ci's; it reads this module's strings, :core:ui's, :feature:discover's and :feature:admin's, since the included builds check their own.
translationStaleness {
    includes.set(
        listOf(
            "app/src/*/res/values/strings.xml",
            "app/src/*/res/values-*/strings.xml",
            "core/ui/src/*/res/values/strings.xml",
            "core/ui/src/*/res/values-*/strings.xml",
            "feature/discover/src/*/res/values/strings.xml",
            "feature/discover/src/*/res/values-*/strings.xml",
            "feature/admin/src/*/res/values/strings.xml",
            "feature/admin/src/*/res/values-*/strings.xml",
        ),
    )
}

// Material 3 and tv-material each ship a MaterialTheme under the same simple name, so the wrong import
// compiles and renders subtly wrong. binge-ci's gate keeps `ui/tv` on tv-material and everything else off
// it. SeerrTheme.kt, in :core:ui, is the one crossing: it projects this app's colour schemes into tv-material's.
tvMaterialSeparation {
    sources.from(fileTree("src") { include("**/*.kt") })
    themeTypeNames.addAll("SeerrDarkColorScheme", "SeerrLightColorScheme")
}

// The catalog's grpc must be what both the APK and the unit tests actually run (#702). binge-ci's root checkGrpcAlignment compares
// two catalogs and cannot see this: the SDK brings grpc-binder at binge-companions' version, so a bump here without a submodule
// bump moves nothing.
val checkGrpcResolved =
    tasks.register<CheckGrpcResolvedTask>("checkGrpcResolved") {
        group = "verification"
        description = "Checks that every io.grpc module resolves to the catalog's grpc version."
        expectedVersion.set(libs.versions.grpc)
        listOf("releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath").forEach { name ->
            graphs.add(configurations.named(name).flatMap { it.incoming.resolutionResult.rootComponent })
        }
    }

// An included build compiles against the versions in its own catalog and runs on what the app resolves. A library on another
// major version in the APK is a NoSuchMethodError that nothing in the build reaches (#3067).
val includedCatalogs =
    listOf(
        rootProject.file("design-system/libs.versions.toml"),
        rootProject.file("homelab-core/libs.versions.toml"),
        rootProject.file("binge-companions/gradle/libs.versions.toml"),
    )
val checkIncludedBuildAlignment =
    tasks.register<CheckIncludedBuildAlignmentTask>("checkIncludedBuildAlignment") {
        group = "verification"
        description = "Checks that no library resolves on another major version than an included build compiled against."
        catalogs.from(includedCatalogs)
        graphs.add(configurations.named("releaseRuntimeClasspath").flatMap { it.incoming.resolutionResult.rootComponent })
        // A library a catalog lists with no version is managed by its BOM (Firebase's, Compose's). The catalog's BOM, at the version
        // the catalog names, is resolved here with the libraries it manages, so that what it picks is compared like a pinned version.
        includedCatalogs.filter { it.isFile }.forEach { catalog ->
            bomPlatforms(catalog.readText()).forEach { platform ->
                val name = "includedBom-${catalog.parentFile.name}-${platform.bom.substringAfter(':')}"
                val bomName = platform.bom.substringAfter(':')
                val catalogPath = catalog.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                val source = "$catalogPath ($bomName ${platform.version})"
                val graph =
                    configurations.register(name) {
                        isCanBeConsumed = false
                        isCanBeResolved = true
                        // The same variant of each library as the APK takes, or Gradle cannot pick between an api and a runtime one.
                        val release = configurations.getByName("releaseRuntimeClasspath")
                        release.attributes.keySet().forEach { key ->
                            @Suppress("UNCHECKED_CAST")
                            attributes.attribute(key as Attribute<Any>, release.attributes.getAttribute(key)!!)
                        }
                        dependencies.add(project.dependencies.platform("${platform.bom}:${platform.version}"))
                        platform.members.forEach { dependencies.add(project.dependencies.create(it)) }
                    }
                bomGraphs.put(source, graph.flatMap { it.incoming.resolutionResult.rootComponent })
            }
        }
        rootDir.set(rootProject.layout.projectDirectory)
    }

tasks.named("check") { dependsOn(checkGrpcResolved, checkIncludedBuildAlignment) }

dependencies {
    implementation(project(":data"))
    implementation(project(":core:ui"))
    implementation(project(":feature:discover"))
    implementation(project(":feature:admin"))
    // The coverage floor below is measured over this module, :data, :core:ui, :feature:discover and :feature:admin together, as it was when they were one.
    kover(project(":data"))
    kover(project(":core:ui"))
    kover(project(":feature:discover"))
    kover(project(":feature:admin"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.binge.companion.sdk)
    implementation(libs.binge.companion.kit)
    implementation(libs.binge.companion.contracts)
    implementation(libs.binge.designsystem)
    // The television surface in ui/tv: tv-material and the phone's Material 3 are never mixed in one
    // file, so that package imports only this module's theme and units.
    implementation(libs.binge.designsystem.tv)
    implementation(libs.homelab.appservices)
    implementation(libs.homelab.server)
    implementation(libs.homelab.presentation)
    implementation(libs.homelab.uiandroid)
    // The shared television consent gate and its page, on binge-design-system's TV layer.
    implementation(libs.homelab.uitv)
    // The vendor adapters behind it: Google Play (the review card and the tip jar), PostHog and Firebase.
    implementation(libs.homelab.appservices.play)
    implementation(libs.homelab.appservices.posthog)
    implementation(libs.homelab.appservices.firebase)
    testImplementation(libs.homelab.testing)
    testImplementation(project(":core:testing"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.material3.adaptive.navigation3)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.datastore.preferences)
    implementation(platform(libs.firebase.bom))
    // Crashlytics stays on the app on purpose: its Gradle plugin instruments this runtime. The adapters over it are the shared
    // `app-services-firebase` module's.
    implementation(libs.firebase.crashlytics)
    // The discovery flag reads Remote Config itself, because the shared flag registry is closed to an app's own flags.
    implementation(libs.firebase.config)
    implementation(libs.posthog.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    // The licences page reads the list the AboutLibraries plugin writes at build time.
    implementation(libs.aboutlibraries.core)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.savedstate)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.credentials)
    implementation(libs.play.services.blockstore)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.paging.runtime)
    implementation(libs.paging.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.paging)
    implementation(libs.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.reorderable)
    implementation(libs.play.services.code.scanner)

    testImplementation(libs.junit)
    testImplementation(testFixtures(libs.binge.designsystem))
    testImplementation(testFixtures(libs.binge.designsystem.tv))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.paging.testing)
    // The generated service is driven over an in-process channel: the whole contract, no device.
    testImplementation(libs.grpc.inprocess)
    // The TV focus tests: Robolectric hosts Compose on the JVM, and the television qualifier makes
    // its 2D focus search behave like a panel's rather than a handset's.
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.android.compiler)

    // The device lane (#86): one instrumentation test that binds the exported Service over a real
    // Binder on the minified build and completes a handshake and a status call against a mock server.
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.android.compiler)
    androidTestImplementation(libs.okhttp.mockwebserver)
}

// detekt is binge-ci's gate: production `src/main` only, *PreviewData.kt dropped as preview tooling,
// type resolution against the debug compilation, and this repository's baseline. Its companion,
// binge.gates.baseline-staleness, fails `check` on a baseline entry the code no longer produces (#283).
// `commentRules` loads the shared binge: comment rules (BannerComment and the other three) and turns them on.
detektGate {
    baselineFile = layout.settingsDirectory.file("detekt-baseline.xml")
    commentRules = true
    // detekt 2.0.0-alpha.6 crashed twice with an array index error in its per-file futures (#2179); one file at a time.
    parallel = false
}

// Stopgap: detekt 2.0.0-alpha.7 renamed the task's `classpath` to `libraries` and reads only the new name, while the shared gate
// still fills `classpath`. Without this the type-resolved rules (the `!!` and `runCatching` bans) silently never fire.
// Remove it once the gate sets `libraries` itself (#3078).
// The script compiles against the gate's detekt, which still has `classpath` only, so `libraries` is reached by name.
tasks.matching { it.javaClass.name.startsWith("dev.detekt.gradle.Detekt") }.configureEach {
    (property("libraries") as ConfigurableFileCollection).from(property("classpath"))
}

/**
 * The exception on a failed test, into the console and so into CI's own log. Gradle's default
 * renderer prints the exception's class and location and not its message, which is the hole
 * binge-ci's author-ci-fix job works around by downloading the reports artifact and extracting the
 * message out of Gradle's HTML.
 */
tasks.withType<Test>().configureEach {
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showExceptions = true
        showCauses = true
        showStackTraces = true
        // On CI each test prints its name as it starts, so a run that stops making progress ends on the test it is stuck in (#2657).
        if (System.getenv("CI") != null) events("started")
    }
    // The screenshot render and validate tasks are Test tasks too, and they discover no JUnit tests:
    // the plugin renders @Preview functions rather than executing test code. The plugin also warns
    // unless it has the fork to itself.
    if (name.endsWith("ScreenshotsDefaultTestSuite")) {
        maxHeapSize = "3g"
        failOnNoDiscoveredTests = false
        maxParallelForks = 1
    } else {
        // Half the cores, at most four: two forks on CI's four-vCPU runner. The Robolectric classes
        // dominate this task, and in one fork they ran one after another. Each fork is its own JVM
        // and Robolectric sandbox, so nothing is shared between them that a single fork did not
        // already reset between classes.
        maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
        // Robolectric fetches its android-all jars itself, at test time, outside Gradle's repositories,
        // so the mirror in settings.gradle.kts does not reach it. Point it at the same mirror: Central
        // answers bursts from shared runners with a 429, and the sandbox dies before any test runs.
        systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
        systemProperty("robolectric.dependency.repo.id", "MavenCentralMirror")
        // Inputs for TvFocusSeedFramesTest, which reads these directories with java.io.File. Gradle
        // cannot see that, so without them a change to a frame alone is an UP-TO-DATE or cached pass.
        inputs
            .dir("src/screenshots/kotlin")
            .withPropertyName("tvFocusSeedFrames")
            .withPathSensitivity(PathSensitivity.RELATIVE)
        // Inputs for ScreenshotSetsTest, which reads the frames and both copies of the multipreviews the same way.
        inputs
            .dir("src/screenshotMatrices")
            .withPropertyName("screenshotMatrices")
            .withPathSensitivity(PathSensitivity.RELATIVE)
        inputs
            .dir("src/main/kotlin/com/cooper/binge/companion/seerr/ui/tv")
            .withPropertyName("tvFocusSeedSources")
            .withPathSensitivity(PathSensitivity.RELATIVE)
        // Where CoroutineLeakReporter writes. Under build/reports/tests so ci.yml's artifact already
        // carries it: a leak reports between tests, which is exactly where Gradle's per-test capture
        // has nowhere to put it (#177).
        val leakLog =
            layout.buildDirectory
                .file("reports/tests/$name/coroutine-leaks.txt")
                .get()
                .asFile
        systemProperty("binge.coroutineLeakLog", leakLog.absolutePath)
        // Gradle does not clear this directory between runs, and a leak file is only written when
        // there is a leak — so without this a clean run still shows the last dirty one's.
        doFirst { leakLog.delete() }
    }
}

// The screenshot plugin does not wire itself into `check` the way ktlint and AGP's lint do, so
// without this `./gradlew build` — which is this repository's whole gate — would carry the frames
// and never compare them. CI runs the comparison in a job of its own (see ci.yml), but it is the same
// task `build` reaches through this line. Named here rather than in ci.yml so a local build and a
// CI build answer the same question (#146).
tasks.named("check") {
    dependsOn("testDebugScreenshotsDefaultTestSuite")
}

// Nothing in `check` compiles the instrumentation tests, so a contract change that broke one was found
// only by the device lane, which runs on `main` (#1692). Compiling them is cheap and needs no device.
tasks.named("check") {
    dependsOn("compileDebugAndroidTestKotlin")
}

// The coroutines test API (runTest, advanceUntilIdle, UnconfinedTestDispatcher, Dispatchers.setMain) is
// experimental, and nearly every test uses it. Opting the test compilations in once keeps the compiler
// log free of that noise, so a warning that matters stands out. Main sources are not opted in: an
// opt-in there should stay a visible, per-site decision.
kotlin.target.compilations.configureEach {
    if (!name.contains("Test")) return@configureEach
    compileTaskProvider.configure { compilerOptions.optIn.add("kotlinx.coroutines.ExperimentalCoroutinesApi") }
}

// The gate measures logic: ViewModels, the Seerr client and its error mapping, the stores, the
// mappers and the exported service. Everything excluded below is either generated or an Android
// entry point with nothing a JVM unit test can reach - never a class that simply lacks tests.
kover {
    reports {
        filters {
            excludes {
                classes(
                    // Hilt's generated graph. The patterns match fully-qualified names, so each
                    // needs a leading `*`, and this app's providers generate `<Module>_<Name>Factory`
                    // rather than a bare `_Factory` - hence the whole `di` package rather than a
                    // name pattern that would silently match none of them. `SeerrModule` itself is
                    // hand-written, but it is wiring: every function returns a constructed object.
                    "*_HiltModules*",
                    "*_MembersInjector*",
                    "*Hilt_*",
                    "hilt_aggregated_deps.*",
                    "com.cooper.binge.companion.seerr.di.*",
                    // Room's generated DAO and database implementations, including the inner
                    // classes it emits for paging sources and open delegates - which is why this
                    // is `*_Impl*` and not `*_Impl`.
                    "*_Impl*",
                    "*ComposableSingletons*",
                    "*PreviewData*",
                    // The Android entry points: an Activity's onCreate and the Application class.
                    // Their content is `setContent { … }` and Hilt's own initialisation.
                    "com.cooper.binge.companion.seerr.MainActivity*",
                    "com.cooper.binge.companion.seerr.SendAddressActivity*",
                    "com.cooper.binge.companion.seerr.ScannedSendAddressActivity*",
                    "com.cooper.binge.companion.seerr.SettingsHandOffActivity*",
                    "com.cooper.binge.companion.seerr.ViewRequestHandOffActivity*",
                    "com.cooper.binge.companion.seerr.SeerrApp",
                )
                annotatedBy("androidx.compose.runtime.Composable")
            }
        }
        // 84, measured: the suite sits at 86.4% today, up from the 80.3% the first floor of 78 was
        // set from (#1054). Chosen rather than inherited - Binge's 70 is derived from its own
        // per-module layout, and this is one module holding ViewModels, the client, the stores and
        // the service together. The ~2 points of headroom are about 300 lines, so a feature landing
        // without tests trips this and a class or two that is genuinely awkward to reach does not.
        // Ratchet it up as ui/state and ui/tv are covered.
        verify {
            rule {
                minBound(84)
            }
        }
    }
}

// ktlint finds the Kotlin to lint through AGP's source sets, and the screenshots suite is not one of them, so the frames would go
// unchecked. They are handed to the debug source set's check and format tasks. The plugin's classes are not on this script's
// classpath, so the tasks are matched by name and `source` is called dynamically.
tasks
    .matching { it.name == "runKtlintCheckOverDebugSourceSet" || it.name == "runKtlintFormatOverDebugSourceSet" }
    .configureEach {
        withGroovyBuilder {
            "source"(fileTree("src/screenshots") { include("**/*.kt") })
            "source"(fileTree("src/screenshotMatrices") { include("**/*.kt") })
        }
    }

// The multipreview annotations the frames wear come in two copies under src/screenshotMatrices: `full` has every cell and `pr` the worst-case ones
// (docs/screenshot-sets.md). The suite's own source directory has no copy of them, so the chosen one is added to its compile task by name,
// dynamically, as ktlint's source is above. A value other than the two fails the build rather than falling back to one of them.
val screenshotSet = providers.gradleProperty("screenshots.set").orElse("full").get()
require(screenshotSet == "full" || screenshotSet == "pr") { "-Pscreenshots.set must be `full` or `pr`, not `$screenshotSet`" }
tasks
    .matching { it.name == "compileDebugScreenshotsKotlin" }
    .configureEach { withGroovyBuilder { "source"(fileTree("src/screenshotMatrices/$screenshotSet/kotlin") { include("**/*.kt") }) } }

// A frame whose only annotations are nightly-only has no cell in the `pr` copy and the plugin fails it, so a pull request run leaves it out.
// The names come from the copy itself, and ScreenshotSetsTest holds that they are the nightly-only list.
if (screenshotSet == "pr") {
    val matrices = layout.projectDirectory.dir("src/screenshotMatrices/pr").asFile
    val frames = layout.projectDirectory.dir("src/screenshots").asFile
    tasks
        .withType<Test>()
        .matching { it.name == "testDebugScreenshotsDefaultTestSuite" }
        .configureEach {
            val unrendered = ScreenshotSets.unrenderedFrames(frames, ScreenshotSets.emptyAnnotations(matrices))
            filter { unrendered.forEach { excludeTestsMatching(it) } }
        }
}
