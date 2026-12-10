import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.artifacts.result.UnresolvedDependencyResult
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Fails the build when a library resolves in the app to a different major version than an included build compiled against.
 *
 * An included build compiles against the versions in its own catalog, then runs on whatever the app resolves, which is often
 * this repository's catalog version. Across a major version its bytecode can call methods that no longer exist, and nothing
 * fails until that code runs (#3067: PostHog 3 against 4, in code CI never reaches because it has no key).
 *
 * An included build exposes no configurations to this one, so "compiled against" is read from its version catalog: every
 * library entry that names a version, by `version.ref` or directly. The comparison is on the major version only, because a
 * minor or patch bump keeps the API a caller was compiled against. A BOM is not held itself: it carries no bytecode, and its own
 * version number says nothing about its libraries' majors.
 *
 * A library with no version in the catalog is managed by a BOM, and is held through it: [bomGraphs] holds, for each BOM of a
 * catalog, the graph of that BOM at the catalog's version with the libraries it manages there (see [bomPlatforms]). Each library
 * the graph selects is compared with what the app resolves, as a versioned entry is. A BOM that a build script applies without
 * a catalog entry, or a library it manages that has no entry of its own, is not seen.
 */
@DisableCachingByDefault(because = "Reads catalogs and resolved graphs; cheap, and not worth caching.")
abstract class CheckIncludedBuildAlignmentTask : DefaultTask() {
    /** The version catalogs of the included builds. A file that does not exist is skipped. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val catalogs: ConfigurableFileCollection

    /** The root of each runtime classpath to check, from `incoming.resolutionResult.rootComponent`. */
    @get:Input
    abstract val graphs: ListProperty<ResolvedComponentResult>

    /**
     * The graph of each BOM of an included build's catalog, at the version that catalog names, with the libraries the catalog lists
     * for it: the versions the included build compiled against. The key says where it came from, for the failure message.
     */
    @get:Input
    abstract val bomGraphs: MapProperty<String, ResolvedComponentResult>

    /** The directory the catalogs' names in a failure are shown relative to. */
    @get:Internal
    abstract val rootDir: DirectoryProperty

    @TaskAction
    fun check() {
        val resolved = graphs.get().flatMap { it.libraryVersions() }.groupBy({ it.first }, { it.second })
        val root = rootDir.get().asFile
        val breaks =
            catalogs.files.filter { it.isFile }.flatMap { file ->
                parseCatalogVersions(file.readText()).filterKeys { !isBom(it) }.mapNotNull { (module, compiled) ->
                    val drifted = resolved[module].orEmpty().filter { major(it) != null && major(it) != major(compiled) }.distinct()
                    if (major(compiled) == null || drifted.isEmpty()) {
                        null
                    } else {
                        "$module: ${file.relativeToOrSelf(root).invariantSeparatorsPath} compiles against $compiled, " +
                            "but the app resolves ${drifted.sorted().joinToString(" and ")}"
                    }
                }
            }
        val bomBreaks =
            bomGraphs.get().flatMap { (source, graph) ->
                graph.managedLibraries().mapNotNull { (module, compiled) ->
                    val drifted = resolved[module].orEmpty().filter { major(it) != null && major(it) != major(compiled) }.distinct()
                    if (major(compiled) == null || drifted.isEmpty()) {
                        null
                    } else {
                        "$module: $source manages it at $compiled, but the app resolves ${drifted.sorted().joinToString(" and ")}"
                    }
                }
            }
        val unresolved =
            bomGraphs.get().flatMap { (source, graph) ->
                graph.dependencies.filterIsInstance<UnresolvedDependencyResult>().map { "$source: ${it.requested.displayName} did not resolve" }
            }
        if (unresolved.isNotEmpty()) {
            throw GradleException(
                "A BOM or one of its libraries did not resolve, so what it manages cannot be compared:\n" +
                    unresolved.distinct().sorted().joinToString("\n") { "  - $it" } +
                    "\nThe app's repositories cannot serve it at the version the included build's catalog names, or the catalog lists " +
                    "a library in the BOM's group that the BOM does not manage.",
            )
        }
        val all = breaks + bomBreaks
        if (all.isNotEmpty()) {
            throw GradleException(
                "A library resolves on a different major version than an included build compiled against:\n" +
                    all.distinct().sorted().joinToString("\n") { "  - $it" } +
                    "\nThe included build's code can call methods that the resolved version no longer has. Bump the included " +
                    "build's submodule to a revision on the same major, in a commit of its own, before moving the version here.",
            )
        }
    }

    /** The libraries a BOM graph selected for its root's own dependencies, which are the ones the catalog listed, and not the BOM. */
    private fun ResolvedComponentResult.managedLibraries(): List<Pair<String, String>> =
        dependencies.filterIsInstance<ResolvedDependencyResult>().mapNotNull { (it.selected.id as? ModuleComponentIdentifier) }
            .map { "${it.group}:${it.module}" to it.version }
            .filterNot { isBom(it.first) }

    private fun ResolvedComponentResult.libraryVersions(): List<Pair<String, String>> {
        val seen = mutableSetOf<ResolvedComponentResult>()
        val queue = ArrayDeque(listOf(this))
        while (queue.isNotEmpty()) {
            val component = queue.removeFirst()
            if (!seen.add(component)) continue
            component.dependencies.filterIsInstance<ResolvedDependencyResult>().forEach { queue.add(it.selected) }
        }
        return seen.mapNotNull { (it.id as? ModuleComponentIdentifier)?.let { id -> "${id.group}:${id.module}" to id.version } }
    }
}

/** Whether a `group:name` is a bill of materials, which has no classes to call. */
internal fun isBom(module: String): Boolean = module.substringAfter(':').let { it == "bom" || it.endsWith("-bom") }

/** The leading number of a version, or null where it has none. */
internal fun major(version: String): Int? = Regex("^\\d+").find(version)?.value?.toInt()

/** A BOM of a catalog at the version the catalog names, and the libraries the catalog lists with no version of their own in its group. */
class BomPlatform(
    val bom: String,
    val version: String,
    val members: List<String>,
)

/**
 * The BOMs of a version catalog that manage a library the same catalog lists. A library with no version belongs to the BOM whose
 * group it is in, or is a subgroup of: Firebase's artifacts sit in `com.google.firebase`, and Compose's in `androidx.compose.ui`
 * and the like, under `androidx.compose`. One in no BOM's group is left out.
 */
fun bomPlatforms(toml: String): List<BomPlatform> {
    val libraries = parseCatalogLibraries(toml)
    val unversioned = libraries.filterValues { it == null }.keys
    return libraries.mapNotNull { (module, version) ->
        if (version == null || !isBom(module)) return@mapNotNull null
        val group = module.substringBefore(':')
        val members = unversioned.filter { it.substringBefore(':').let { owner -> owner == group || owner.startsWith("$group.") } }
        if (members.isEmpty()) null else BomPlatform(module, version, members)
    }
}

/**
 * The version each library of a version catalog names, as `group:name` to version. It reads the `[versions]` and `[libraries]`
 * tables and the one-line inline form this repository's catalogs use. A library with no version, or a version that is a range, is left out.
 */
internal fun parseCatalogVersions(toml: String): Map<String, String> =
    parseCatalogLibraries(toml).mapNotNull { (module, version) -> version?.let { module to it } }.toMap()

/** Every library of a catalog, as `group:name` to its version, or to null where it names none. */
internal fun parseCatalogLibraries(toml: String): Map<String, String?> {
    val versions = mutableMapOf<String, String>()
    val libraries = mutableListOf<String>()
    var table = ""
    toml.lines().map { it.trim() }.filterNot { it.isEmpty() || it.startsWith("#") }.forEach { line ->
        if (line.startsWith("[")) {
            table = line
        } else if (table == "[versions]") {
            Regex("^([\\w.-]+)\\s*=\\s*\"([^\"]*)\"").find(line)?.let { versions[it.groupValues[1]] = it.groupValues[2] }
        } else if (table == "[libraries]") {
            libraries += line
        }
    }
    return libraries.mapNotNull { line ->
        val body = line.substringAfter("{", "").substringBeforeLast("}", "")
        val module =
            Regex("\\bmodule\\s*=\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
                ?: Regex("\\bgroup\\s*=\\s*\"([^\"]+)\"").find(body)?.let { g ->
                    Regex("\\bname\\s*=\\s*\"([^\"]+)\"").find(body)?.let { "${g.groupValues[1]}:${it.groupValues[1]}" }
                }
        val version =
            Regex("\\bversion\\.ref\\s*=\\s*\"([^\"]+)\"").find(body)?.let { versions[it.groupValues[1]] }
                ?: Regex("\\bversion\\s*=\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
        module?.let { it to version }
    }.toMap()
}
