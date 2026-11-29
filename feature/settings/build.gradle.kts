plugins {
    alias(libs.plugins.c0re.android.feature)
}

android {
    namespace = "com.c0replayer.feature.settings"
}

dependencies {
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    implementation(project(":core:parsers"))
}
