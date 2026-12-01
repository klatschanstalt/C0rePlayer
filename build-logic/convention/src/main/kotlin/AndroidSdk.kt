import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/** Zentrale SDK-/JVM-Vorgaben für alle Module. */
object AndroidSdk {
    // AndroidX (Compose 1.13, core 1.19, lifecycle 2.11) verlangt compileSdk 37; Laufzeitverhalten folgt TARGET.
    const val COMPILE = 37
    const val COMPILE_MINOR = 2
    const val TARGET = 37

    /** Android 10 – siehe DECISIONS.md (keine Anhebung ohne technische Notwendigkeit). */
    const val MIN = 29
    val JAVA = JavaVersion.VERSION_17
}

internal fun Project.configureKotlinJvmTarget() {
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    // Gradle 9 bricht ab, wenn ein Modul nur generierte Testquellen (KSP/Hilt) ohne eigene Tests hat.
    tasks.withType<Test>().configureEach {
        failOnNoDiscoveredTests.set(false)
    }
}
