plugins {
    alias(libs.plugins.android.test)
}

// Wird nur mit -Pc0re.perf=true konfiguriert (siehe settings.gradle.kts); Gerät/Emulator nötig.
android {
    namespace = "com.c0replayer.baselineprofile"
    compileSdk = 37
    compileSdkMinor = 2

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        minSdk = 29
        targetSdk = 37
        // :app-mobile hat die Dimension "distribution"; gemessen wird die Variante play.
        missingDimensionStrategy("distribution", "play")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app-mobile"

    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.junit)
}
