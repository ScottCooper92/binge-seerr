import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Runs the task against real resolved graphs from a POM-only Maven repository, so resolution needs no network. */
class CheckIncludedBuildAlignmentTaskTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var repo: File

    @Before
    fun writeRepository() {
        repo = folder.newFolder("repo")
        pom("com.posthog", "posthog-android", "3.76.2")
        pom("com.posthog", "posthog-android", "4.2.3")
        pom("com.squareup.okhttp3", "okhttp", "5.3.0")
        pom("com.squareup.okhttp3", "okhttp", "5.4.1")
    }

    @Test
    fun `fails and names a library resolved on another major than the included build compiled against`() {
        val failure = assertThrows(GradleException::class.java) { check(catalog("3.76.2"), "com.posthog:posthog-android:4.2.3") }

        assertEquals(
            listOf("com.posthog:posthog-android: included/libs.versions.toml compiles against 3.76.2, but the app resolves 4.2.3"),
            failure.message!!.lines().filter { it.startsWith("  - ") }.map { it.removePrefix("  - ") },
        )
    }

    @Test
    fun `passes when only the minor or patch differs`() {
        check(catalog("3.76.2"), "com.posthog:posthog-android:3.76.2")
        check(catalog("5.3.0", module = "com.squareup.okhttp3:okhttp", name = "okhttp"), "com.squareup.okhttp3:okhttp:5.4.1")
    }

    @Test
    fun `does not hold a BOM, which has no classes`() {
        pom("com.google.firebase", "firebase-bom", "34.19.0")
        pom("com.google.firebase", "firebase-bom", "35.2.0")

        check(catalog("34.19.0", module = "com.google.firebase:firebase-bom", name = "firebase-bom"), "com.google.firebase:firebase-bom:35.2.0")
        assertTrue(isBom("com.google.firebase:firebase-bom") && isBom("x:bom") && !isBom("x:bombastic"))
    }

    @Test
    fun `holds a library named with a direct version and with group and name`() {
        val file =
            catalogText(
                """
                [libraries]
                posthog = { group = "com.posthog", name = "posthog-android", version = "3.76.2" }
                """.trimIndent(),
            )

        assertThrows(GradleException::class.java) { check(file, "com.posthog:posthog-android:4.2.3") }
    }

    @Test
    fun `ignores a library the app does not resolve, one with no version, and a missing catalog`() {
        val noVersion = catalogText("[libraries]\nposthog = { module = \"com.posthog:posthog-android\" }", dir = "unversioned")

        check(catalog("3.76.2"), "com.squareup.okhttp3:okhttp:5.4.1")
        check(noVersion, "com.posthog:posthog-android:4.2.3")
        check(File(folder.root, "absent.toml"), "com.posthog:posthog-android:4.2.3")
    }

    @Test
    fun `the parser reads version refs, direct versions and skips comments`() {
        val parsed =
            parseCatalogVersions(
                """
                [versions]
                a = "1.2.3"
                # b = "9"
                [libraries]
                # x = { module = "g:x", version = "9" }
                one = { module = "g:one", version.ref = "a" }
                two = { module = "g:two", version = "2.0" }
                three = { module = "g:three" }
                """.trimIndent(),
            )

        assertEquals(mapOf("g:one" to "1.2.3", "g:two" to "2.0"), parsed)
        assertTrue(major("4.2.3") == 4 && major("v") == null)
    }

    private fun check(
        catalog: File,
        vararg coordinates: String,
    ) {
        val project = project()
        project.configurations.create("runtime")
        coordinates.forEach { project.dependencies.add("runtime", it) }
        project.tasks.register("checkIncludedBuildAlignment", CheckIncludedBuildAlignmentTask::class.java) {
            catalogs.from(catalog)
            graphs.add(project.configurations.getByName("runtime").incoming.resolutionResult.rootComponent)
            rootDir.set(folder.root)
        }.get().check()
    }

    private fun catalog(
        version: String,
        module: String = "com.posthog:posthog-android",
        name: String = "posthog",
    ) = catalogText("[versions]\nv = \"$version\"\n[libraries]\n$name = { module = \"$module\", version.ref = \"v\" }")

    private fun catalogText(
        text: String,
        dir: String = "included",
    ) = File(folder.root, dir).apply { mkdirs() }.resolve("libs.versions.toml").apply { writeText(text) }

    private fun project(): Project =
        ProjectBuilder.builder().withProjectDir(folder.newFolder()).build().also { it.repositories.maven { url = repo.toURI() } }

    private fun pom(
        group: String,
        module: String,
        version: String,
    ) {
        val dir = File(repo, "${group.replace('.', '/')}/$module/$version").apply { mkdirs() }
        File(dir, "$module-$version.pom").writeText(
            "<project xmlns=\"http://maven.apache.org/POM/4.0.0\"><modelVersion>4.0.0</modelVersion>" +
                "<groupId>$group</groupId><artifactId>$module</artifactId><version>$version</version><packaging>pom</packaging></project>",
        )
    }
}
