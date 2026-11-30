plugins {
    alias(libs.plugins.c0re.android.feature)
    // Screenshot-Tests des Player-Overlays; Bilder nur mit -Proborazzi.test.record (recordRoborazziDebug).
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.c0replayer.feature.playerui"
}

dependencies {
    implementation(project(":core:player"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:datastore"))
    implementation(project(":core:database"))
    implementation(project(":core:parsers"))
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)

    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    // Stellt die ComponentActivity für createComposeRule() im Unit-Test-Manifest bereit.
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
