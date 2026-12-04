// Desktop-Zwilling von :core:designsystem („C0re Liquid Glass“): kompiliert die Compose-Quellen unverändert aus
// :core:designsystem (Compose Multiplatform, JVM). Android-spezifische Dateien (Geräteprüfung, Theme mit
// dynamischen Farben, Haptik, TV-Erkennung) werden ausgeschlossen und durch *Desktop.kt-Gegenstücke ersetzt;
// Android-Strings kommen über das generierte R (Plugin c0re.jvm.androidstrings, StringResourcesDesktop.kt).
plugins {
    alias(libs.plugins.c0re.jvm.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.c0re.jvm.androidstrings)
}

androidStrings {
    resDir.set(rootProject.layout.projectDirectory.dir("core/designsystem/src/main/res"))
    packageName.set("com.c0replayer.core.designsystem")
}

sourceSets.named("main") {
    kotlin.srcDir(rootProject.file("core/designsystem/src/main/java"))
    kotlin.exclude(
        "com/c0replayer/core/designsystem/glass/GlassCapability.kt",
        "com/c0replayer/core/designsystem/theme/DynamicColor.kt",
        "com/c0replayer/core/designsystem/haptics/C0reHaptics.kt",
        "com/c0replayer/core/designsystem/component/TelevisionUi.kt",
        "com/c0replayer/core/designsystem/component/GlassDialogProperties.kt",
    )
}

dependencies {
    api(libs.compose.mp.ui)
    api(libs.compose.mp.foundation)
    api(libs.compose.mp.material3)
    api(libs.compose.mp.material.icons.extended)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.coil.compose)
    testImplementation(kotlin("test"))
    testImplementation(libs.compose.mp.ui.test)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
