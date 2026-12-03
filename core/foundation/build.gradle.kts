// Plattformunabhängiger Kern von :core:common (AppResult/AppError, Text-/URL-/Zeit-Helfer, Redaktion,
// Dispatcher-Qualifier). Reines JVM-Modul, gemeinsam für Android und die Windows-Desktop-App.
plugins {
    alias(libs.plugins.c0re.jvm.library)
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.javax.inject)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.truth)
}
