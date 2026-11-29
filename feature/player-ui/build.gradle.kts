plugins {
    alias(libs.plugins.c0re.android.feature)
}

android {
    namespace = "com.c0replayer.feature.playerui"
}

dependencies {
    implementation(project(":core:player"))
    implementation(project(":core:network"))
    implementation(project(":core:datastore"))
}
