import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Bibliotheksmodul. Kotlin ist seit AGP 9 eingebaut – `org.jetbrains.kotlin.android` wird nicht mehr angewendet. */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")

            extensions.configure<LibraryExtension> {
                compileSdk = AndroidSdk.COMPILE
                compileSdkMinor = AndroidSdk.COMPILE_MINOR
                defaultConfig {
                    minSdk = AndroidSdk.MIN
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }
                compileOptions {
                    sourceCompatibility = AndroidSdk.JAVA
                    targetCompatibility = AndroidSdk.JAVA
                }
                testOptions {
                    unitTests.isIncludeAndroidResources = true
                }
            }
            configureKotlinJvmTarget()
        }
    }
}
