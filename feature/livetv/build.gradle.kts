plugins {
    alias(libs.plugins.c0re.android.feature)
    // Screenshot-Tests; Bilder nur mit -Proborazzi.test.record/verify (sonst wird nur gerendert).
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.c0replayer.feature.livetv"
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:parsers"))
    implementation(project(":core:player"))
    implementation(libs.androidx.work.runtime.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.truth)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    // ComponentActivity für createComposeRule() im Unit-Test-Manifest.
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
