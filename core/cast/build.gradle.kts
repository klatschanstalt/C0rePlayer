plugins {
    alias(libs.plugins.c0re.android.library)
    alias(libs.plugins.c0re.android.hilt)
}

// Google-Cast-Implementierung von CastController. Einziges Modul mit media3-cast/play-services-cast;
// nur die App-Variante "play" bindet es ein (siehe app-mobile/build.gradle.kts), "foss" bleibt GMS-frei.
android {
    namespace = "com.c0replayer.core.cast"
}

dependencies {
    implementation(project(":core:player"))
    api(libs.media3.cast)
    api(libs.play.services.cast)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
