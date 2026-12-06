import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog

/**
 * Hilt/Dagger liest Kotlin-Metadaten mit `kotlin-metadata-jvm`, das nur Metadaten bis zur eigenen
 * Version + 1 versteht. Der Dagger-Compiler bringt eine ältere Version mit; damit die Annotation-
 * Verarbeitung neuere Kotlin-Versionen lesen kann, wird die Bibliothek auf die Kotlin-Version angehoben.
 */
internal fun Project.alignKotlinMetadataWithKotlin(libs: VersionCatalog) {
    val kotlinVersion = libs.findVersion("kotlin").get().requiredVersion
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
                useVersion(kotlinVersion)
                because("Hilt muss Metadaten der verwendeten Kotlin-Version lesen können")
            }
        }
    }
}
