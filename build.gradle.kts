// Root build file — plugin declarations only, matching Binge's layout. Configuration lives
// in the module that needs it: :app and the modules under it.
plugins {
    // binge-ci's comparison of this catalog's grpc with binge-companions'.
    id("binge.gates.grpc-alignment")
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.aboutlibraries.android) apply false
    // Declared and never applied: this is what puts Kotlin 2.4.21 on the build classpath for AGP's
    // built-in Kotlin support to use. See the note on `kotlin` in libs.versions.toml.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    // Applied by :app only when a google-services.json is present; see the note there.
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
}

// The module map (buildSrc/src/main/kotlin/ModuleRules.kt): what each module may depend on, checked against the resolved
// classpaths so a library that arrives through another one is caught too. Every module gets the check, so a module with no row in
// the map fails the build, and it runs in that module's `check`, which `./gradlew build` carries.
subprojects {
    val module = this
    // `include(":core:testing")` also creates `:core`, an empty parent with no build file and nothing to check.
    if (!module.buildFile.exists()) return@subprojects
    module.afterEvaluate {
        val check =
            module.tasks.register<CheckModuleRulesTask>("checkModuleRules") {
                group = "verification"
                description = "Checks this module's dependencies against the module map."
                this.module.set(module.path)
                // An Android module's classpaths are those of its debug and release variants; a plain JVM module's have no variant in
                // the name. This list is the scope of the check: test classpaths are not looked at, so test libraries are free.
                listOf(
                    "debugCompileClasspath",
                    "debugRuntimeClasspath",
                    "releaseCompileClasspath",
                    "releaseRuntimeClasspath",
                    "compileClasspath",
                    "runtimeClasspath",
                ).forEach { name ->
                    module.configurations.findByName(name)?.let { configuration ->
                        graphs.add(configuration.incoming.resolutionResult.rootComponent.map { ModuleGraph(module.path, name, it) })
                    }
                }
            }
        module.tasks.findByName("check")?.dependsOn(check)
    }
}

// The catalog's grpc must be the one binge-companions' build compiles the stubs with (#702): the SDK brings grpc-binder at that
// version, so a bump here without a submodule bump moves nothing. :app's `checkGrpcResolved` holds what the APK and the unit tests
// actually resolve, which this comparison of the two catalogs cannot see.
grpcAlignment {
    contractsCatalog = layout.settingsDirectory.file("binge-companions/gradle/libs.versions.toml")
    // The catalog is at the repository root, not under gradle/ (see CLAUDE.md).
    catalog = layout.settingsDirectory.file("libs.versions.toml")
}
