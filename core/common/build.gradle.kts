plugins {
    alias(libs.plugins.c0re.android.library)
    alias(libs.plugins.c0re.android.hilt)
}

android {
    namespace = "com.c0replayer.core.common"
}

dependencies {
    api(project(":core:foundation"))
    api(libs.kotlinx.coroutines.android)
}
