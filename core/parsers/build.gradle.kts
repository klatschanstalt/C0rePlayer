plugins {
    alias(libs.plugins.c0re.android.library)
    alias(libs.plugins.c0re.android.hilt)
}

android {
    namespace = "com.c0replayer.core.parsers"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.xz)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.truth)
}
