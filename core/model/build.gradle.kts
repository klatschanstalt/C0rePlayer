plugins {
    alias(libs.plugins.c0re.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.c0replayer.core.model"
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
}
