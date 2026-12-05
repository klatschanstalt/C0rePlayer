plugins {
    alias(libs.plugins.c0re.android.library)
    alias(libs.plugins.c0re.android.hilt)
}

// Google-Cast-Implementierung von CastController. Einziges Modul mit media3-cast/play-services-cast;
// von :app-mobile eingebunden; ohne Google-Dienste auf dem Gerät bleibt Cast inaktiv.
android {
    namespace = "com.c0replayer.core.cast"
}

dependencies {
    implementation(project(":core:player"))
    implementation(project(":core:network"))
    api(libs.media3.cast)
    api(libs.play.services.cast)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
