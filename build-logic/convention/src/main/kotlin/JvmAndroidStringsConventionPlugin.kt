import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.w3c.dom.Element

/**
 * Macht Android-String-Ressourcen (`values/strings.xml`, `values-de/strings.xml`) in Desktop-Zwillingen nutzbar:
 * erzeugt ein `R`-Objekt mit stabilen Int-IDs (`R.string.x`, `R.plurals.y`) im Android-Paket und legt die XML-
 * Dateien als Klassenpfad-Ressourcen ab (`c0re-strings/<paket>/values[-de]/strings.xml`). Die Desktop-App löst
 * IDs über `R.names` und diese Dateien auf – dieselben Texte wie auf Android, ohne Duplikat.
 */
class JvmAndroidStringsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val ext = extensions.create<AndroidStringsExtension>("androidStrings")
            val outDir = layout.buildDirectory.dir("generated/androidStrings")
            val task = tasks.register<GenerateAndroidStringsTask>("generateAndroidStrings") {
                resDir.set(ext.resDir)
                packageName.set(ext.packageName)
                outputDir.set(outDir)
            }
            pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
                extensions.configure<KotlinJvmProjectExtension> {
                    sourceSets.getByName("main").kotlin.srcDir(task.map { it.outputDir.dir("kotlin") })
                }
                extensions.getByType<SourceSetContainer>().getByName("main")
                    .resources.srcDir(task.map { it.outputDir.dir("resources") })
            }
        }
    }
}

interface AndroidStringsExtension {
    val resDir: DirectoryProperty
    val packageName: Property<String>
}

abstract class GenerateAndroidStringsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resDir: DirectoryProperty

    @get:Input
    abstract val packageName: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val res = resDir.get().asFile
        val pkg = packageName.get()
        val out = outputDir.get().asFile.apply { deleteRecursively() }
        val (strings, plurals) = names(File(res, "values/strings.xml"))
        var nextId = 0x7f000001
        val ids = linkedMapOf<String, Int>()
        val code = buildString {
            appendLine("// Generiert aus ${res.name}/values/strings.xml – nicht bearbeiten.")
            appendLine("package $pkg")
            appendLine()
            appendLine("@Suppress(\"ClassName\", \"ObjectPropertyName\")")
            appendLine("object R {")
            appendLine("    object string {")
            strings.forEach { appendLine("        const val $it = ${nextId.also { id -> ids["string/$it"] = id }}"); nextId++ }
            appendLine("    }")
            appendLine("    object plurals {")
            plurals.forEach { appendLine("        const val $it = ${nextId.also { id -> ids["plurals/$it"] = id }}"); nextId++ }
            appendLine("    }")
            appendLine("    /** ID → `string/<name>` bzw. `plurals/<name>`. */")
            appendLine("    val names: Map<Int, String> = mapOf(")
            ids.forEach { (name, id) -> appendLine("        $id to \"$name\",") }
            appendLine("    )")
            appendLine("    const val RESOURCE_DIR = \"c0re-strings/$pkg\"")
            appendLine("}")
        }
        File(out, "kotlin/${pkg.replace('.', '/')}/R.kt").apply { parentFile.mkdirs() }.writeText(code)
        res.listFiles { f -> f.isDirectory && f.name.startsWith("values") }.orEmpty().forEach { dir ->
            val xml = File(dir, "strings.xml")
            if (xml.isFile) xml.copyTo(File(out, "resources/c0re-strings/$pkg/${dir.name}/strings.xml"), overwrite = true)
        }
    }

    private fun names(file: File): Pair<List<String>, List<String>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        fun collect(tag: String) = doc.getElementsByTagName(tag).let { nodes ->
            (0 until nodes.length).map { (nodes.item(it) as Element).getAttribute("name") }
        }
        return collect("string") to collect("plurals")
    }
}
