// Desktop-Zwilling von :core:datastore: kompiliert dessen Quellen (PIN, Kindersicherung, verschlüsselte
// Einstellungen) ohne die Android-Dateien und ergänzt Desktop-Gegenstücke (DPAPI-geschützter Schlüssel,
// Boot-Uhr, DataStore-Fabrik).
plugins {
    alias(libs.plugins.c0re.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

sourceSets.named("main") {
    kotlin.srcDir(rootProject.file("core/datastore/src/main/java"))
    kotlin.exclude(
        "com/c0replayer/core/datastore/AndroidBootClock.kt",
        "com/c0replayer/core/datastore/crypto/KeystoreValueCipher.kt",
        "com/c0replayer/core/datastore/di/**",
    )
}

// Die (plattformunabhängigen) Tests von :core:datastore laufen hier zusätzlich auf der Desktop-JVM.
sourceSets.named("test") {
    kotlin.srcDir(rootProject.file("core/datastore/src/test/java"))
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:foundation"))
    api(libs.androidx.datastore.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.jna.platform)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
}
