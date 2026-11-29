plugins {
    alias(libs.plugins.c0re.android.library)
    alias(libs.plugins.c0re.android.hilt)
}

android {
    namespace = "com.c0replayer.core.common"
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.truth)
}
