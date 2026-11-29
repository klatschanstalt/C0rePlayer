plugins {
    alias(libs.plugins.c0re.android.feature)
}

android {
    namespace = "com.c0replayer.feature.search"
}

dependencies {
    implementation(project(":core:database"))
}
