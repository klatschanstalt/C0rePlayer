// Init-Script: exportiert die tatsächlich aufgelösten Runtime-Abhängigkeiten der Release-Varianten als JSON
// (Koordinaten, Artefakt-Datei + SHA-256, Abhängigkeitskanten). Grundlage für scripts/sbom.py (CycloneDX/SPDX).
// Aufruf: scripts/gradle-local.sh --init-script scripts/sbom-deps.gradle.kts :app-mobile:exportReleaseDependencies
// Desktop: ... :app-desktop:exportDesktopDependencies (Ausgabe app-desktop/build/sbom/desktop-runtime.json)
// Ausgabe: app-mobile/build/sbom/<variante>-runtime.json. Configuration-Cache-kompatibel (nur Provider/Inputs).
import groovy.json.JsonOutput
import java.security.MessageDigest
import org.gradle.api.artifacts.component.ComponentArtifactIdentifier
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult

abstract class ExportResolvedDependencies : DefaultTask() {
    @get:Input abstract val variant: Property<String>
    @get:Input abstract val rootComponent: Property<ResolvedComponentResult>
    @get:Input abstract val artifactIds: ListProperty<ComponentArtifactIdentifier>
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val artifactFiles: ConfigurableFileCollection
    /** Datei je Artefakt, gleiche Reihenfolge und Länge wie [artifactIds] (die FileCollection dedupliziert). */
    @get:Internal abstract val artifactPaths: ListProperty<String>
    @get:OutputFile abstract val output: RegularFileProperty

    private fun id(c: ResolvedComponentResult): String = when (val i = c.id) {
        is ModuleComponentIdentifier -> "${i.group}:${i.module}:${i.version}"
        is ProjectComponentIdentifier -> "project:${i.projectPath}"
        else -> i.displayName
    }

    @TaskAction
    fun export() {
        val files = artifactPaths.get().map(::File)
        val ids = artifactIds.get()
        // Artefakt-Dateien je Komponente (gleiche Reihenfolge wie resolvedArtifacts).
        val byComponent = mutableMapOf<String, MutableList<Map<String, String>>>()
        ids.forEachIndexed { index, artifactId ->
            val owner = artifactId.componentIdentifier
            if (owner !is ModuleComponentIdentifier) return@forEachIndexed
            val file = files[index]
            val sha = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
            byComponent.getOrPut("${owner.group}:${owner.module}:${owner.version}") { mutableListOf() }
                .add(mapOf("file" to file.name, "sha256" to sha))
        }
        val components = mutableListOf<Map<String, Any>>()
        val seen = mutableSetOf<String>()
        val queue = ArrayDeque(listOf(rootComponent.get()))
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            val key = id(c)
            if (!seen.add(key)) continue
            val deps = c.dependencies.filterIsInstance<ResolvedDependencyResult>().map { it.selected }
            deps.forEach(queue::add)
            val entry = mutableMapOf<String, Any>("id" to key, "dependsOn" to deps.map(::id).distinct().sorted())
            (c.id as? ModuleComponentIdentifier)?.let {
                entry["group"] = it.group
                entry["name"] = it.module
                entry["version"] = it.version
                entry["artifacts"] = byComponent[key].orEmpty()
            }
            components += entry
        }
        output.get().asFile.apply { parentFile.mkdirs() }
            .writeText(JsonOutput.prettyPrint(JsonOutput.toJson(mapOf("variant" to variant.get(), "root" to id(rootComponent.get()), "components" to components))))
        logger.lifecycle("SBOM-Export ${variant.get()}: ${components.size} Komponenten, ${byComponent.size} mit Artefakten")
    }
}

gradle.allprojects {
    if (path == ":app-desktop") {
        // Desktop: Runtime-Classpath der Anwendung (Windows und Linux teilen dieselben JVM-Abhängigkeiten).
        tasks.register("exportDesktopDependencies", ExportResolvedDependencies::class.java) {
            val cfg = configurations.named("runtimeClasspath")
            variant.set("desktop")
            rootComponent.set(cfg.flatMap { it.incoming.resolutionResult.rootComponent })
            val artifacts = cfg.map { c -> c.incoming.artifactView { isLenient = true }.artifacts }
            artifactIds.set(artifacts.flatMap { a -> a.resolvedArtifacts.map { list -> list.map { it.id } } })
            artifactPaths.set(artifacts.flatMap { a -> a.resolvedArtifacts.map { list -> list.map { it.file.absolutePath } } })
            artifactFiles.from(artifacts.map { it.artifactFiles })
            output.set(layout.buildDirectory.file("sbom/desktop-runtime.json"))
        }
        return@allprojects
    }
    if (path != ":app-mobile") return@allprojects
    val exports = listOf("fossRelease", "playRelease").map { variantName ->
        tasks.register("export${variantName.replaceFirstChar(Char::uppercase)}Dependencies", ExportResolvedDependencies::class.java) {
            val cfg = configurations.named("${variantName}RuntimeClasspath")
            variant.set(variantName)
            rootComponent.set(cfg.flatMap { it.incoming.resolutionResult.rootComponent })
            val artifacts = cfg.map { c ->
                // Ohne Attribut-Umschaltung: die veröffentlichten Artefakte (.aar/.jar) selbst, keine Transform-Ergebnisse.
                c.incoming.artifactView { isLenient = true }.artifacts
            }
            artifactIds.set(artifacts.flatMap { a -> a.resolvedArtifacts.map { list -> list.map { it.id } } })
            artifactPaths.set(artifacts.flatMap { a -> a.resolvedArtifacts.map { list -> list.map { it.file.absolutePath } } })
            artifactFiles.from(artifacts.map { it.artifactFiles })
            output.set(layout.buildDirectory.file("sbom/$variantName-runtime.json"))
        }
    }
    tasks.register("exportReleaseDependencies") { dependsOn(exports) }
}
