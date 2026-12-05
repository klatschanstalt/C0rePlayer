// Init-Script (CI): laedt die POMs aller aufgeloesten Release-Runtime-Abhaengigkeiten samt Parent-Kette
// in den Gradle-Cache. Noetig, weil Gradle bei Artefakten mit .module-Metadaten (Google Maven) das POM
// nicht herunterlaedt. Aufruf: ./gradlew --init-script scripts/resolve-poms.gradle.kts resolveReleasePoms
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import javax.xml.parsers.DocumentBuilderFactory

// Task im App-Modul registrieren: Gradle verlangt, dass eine Konfiguration im eigenen Projekt aufgeloest wird.
gradle.allprojects {
    if (path != ":app-mobile") return@allprojects
    tasks.register("resolveReleasePoms") {
        notCompatibleWithConfigurationCache("Init-Script, nur CI")
        doLast {
            val app = project
            val classpath = app.configurations.getByName("releaseRuntimeClasspath")
            val queue = ArrayDeque<Triple<String, String, String>>()
            classpath.incoming.resolutionResult.allComponents
                .map { it.id }
                .filterIsInstance<ModuleComponentIdentifier>()
                .forEach { queue.add(Triple(it.group, it.module, it.version)) }
            val seen = mutableSetOf<Triple<String, String, String>>()
            var fetched = 0
            while (queue.isNotEmpty()) {
                val gav = queue.removeFirst()
                if (!seen.add(gav)) continue
                val dep = app.dependencies.create("${gav.first}:${gav.second}:${gav.third}@pom")
                val cfg = app.configurations.detachedConfiguration(dep).apply { isTransitive = false }
                val files = cfg.incoming.artifactView { isLenient = true }.files.files
                if (files.isEmpty()) {
                    logger.warn("POM nicht aufloesbar: ${gav.first}:${gav.second}:${gav.third}")
                    continue
                }
                fetched++
                for (f in files) {
                    val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f)
                    val parents = doc.documentElement.childNodes
                    for (i in 0 until parents.length) {
                        val n = parents.item(i)
                        if (n.nodeName != "parent") continue
                        fun text(tag: String) = (0 until n.childNodes.length).map { n.childNodes.item(it) }
                            .firstOrNull { it.nodeName == tag }?.textContent?.trim().orEmpty()
                        val g = text("groupId"); val a = text("artifactId"); val v = text("version")
                        if (g.isNotEmpty() && a.isNotEmpty() && v.isNotEmpty() && !v.startsWith("\${")) queue.add(Triple(g, a, v))
                    }
                }
            }
            val cacheDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1")
            File(app.rootDir, "gradle-cache-dir.txt").writeText(cacheDir.absolutePath)
            println("POMs aufgeloest: $fetched; Cache: $cacheDir")
        }
    }
}
