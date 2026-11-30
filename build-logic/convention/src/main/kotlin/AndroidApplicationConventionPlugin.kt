import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** App-Modul. Kotlin ist seit AGP 9 eingebaut – `org.jetbrains.kotlin.android` wird nicht mehr angewendet. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")

            extensions.configure<ApplicationExtension> {
                compileSdk = AndroidSdk.COMPILE
                compileSdkMinor = AndroidSdk.COMPILE_MINOR
                defaultConfig {
                    minSdk = AndroidSdk.MIN
                    targetSdk = AndroidSdk.TARGET
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }
                compileOptions {
                    sourceCompatibility = AndroidSdk.JAVA
                    targetCompatibility = AndroidSdk.JAVA
                }
            }
            configureKotlinJvmTarget()
        }
    }
}
