import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

/**
 * Hilt für reine JVM-Module (`hilt-core`): erzeugt Factories der `@Inject`-Konstruktoren und die
 * Aggregationsdaten der `@InstallIn`-Module im Modul selbst, sodass die Android-App sie wie bisher findet.
 * Die Windows-Desktop-App nutzt dieselben Klassen ohne Hilt (manuelle Verdrahtung).
 */
class JvmHiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.google.devtools.ksp")
            val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
            alignKotlinMetadataWithKotlin(libs)
            dependencies {
                add("implementation", libs.findLibrary("hilt-core").get())
                add("ksp", libs.findLibrary("hilt-compiler").get())
            }
        }
    }
}
