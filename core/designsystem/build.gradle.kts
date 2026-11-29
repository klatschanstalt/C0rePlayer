plugins {
    alias(libs.plugins.c0re.android.library)
    alias(libs.plugins.c0re.android.compose)
    // Screenshot-Galerie. Ohne -Proborazzi.test.record/verify/compare laufen die Tests nur durch (keine Bilder, kein Vergleich).
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.c0replayer.core.designsystem"
}

dependencies {
    // Glas-Unschärfe ist vollständig in glass/HazeGlass.kt gekapselt; Haze-Typen erscheinen nicht in der öffentlichen API.
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.coil.compose)
    implementation(libs.androidx.core.ktx)

    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.truth)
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
