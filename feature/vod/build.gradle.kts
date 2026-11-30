plugins {
    alias(libs.plugins.c0re.android.feature)
    // Screenshot-Tests der Haupt-Screens. Ohne -Proborazzi.test.record/verify/compare wird nur gerendert.
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.c0replayer.feature.vod"
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    implementation(project(":core:player"))
    implementation(libs.androidx.paging.compose)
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
