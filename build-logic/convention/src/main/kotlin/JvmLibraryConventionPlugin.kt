import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure

/**
 * Reines Kotlin/JVM-Modul ohne Android-Abhängigkeiten. Wird von den Android-Modulen und von der
 * Windows-Desktop-App (`:app-desktop`) gemeinsam genutzt.
 */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            extensions.configure<JavaPluginExtension> {
                sourceCompatibility = AndroidSdk.JAVA
                targetCompatibility = AndroidSdk.JAVA
            }
            configureKotlinJvmTarget()
        }
    }
}
