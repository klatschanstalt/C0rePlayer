plugins {
    `kotlin-dsl`
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.compiler.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "c0re.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "c0re.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "c0re.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "c0re.android.hilt"
            implementationClass = "AndroidHiltConventionPlugin"
        }
        register("jvmLibrary") {
            id = "c0re.jvm.library"
            implementationClass = "JvmLibraryConventionPlugin"
        }
        register("jvmHilt") {
            id = "c0re.jvm.hilt"
            implementationClass = "JvmHiltConventionPlugin"
        }
        register("jvmAndroidStrings") {
            id = "c0re.jvm.androidstrings"
            implementationClass = "JvmAndroidStringsConventionPlugin"
        }
        register("androidFeature") {
            id = "c0re.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
    }
}
