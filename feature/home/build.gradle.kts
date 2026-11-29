plugins {
    alias(libs.plugins.c0re.android.feature)
}

android {
    namespace = "com.c0replayer.feature.home"
}

dependencies {
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
}
