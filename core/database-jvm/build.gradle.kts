// Desktop-Zwilling von :core:database. Kompiliert Entitäten, DAOs, Repositories und FTS-Definitionen
// direkt aus den Quellen von :core:database (eine Quelle der Wahrheit) und erzeugt dafür Room-Code für die
// JVM mit gebündeltem SQLite (inkl. FTS5). Android-spezifische Dateien (Builder mit Migrationen,
// SupportSQLite-FTS, Hilt-Modul) werden ausgeschlossen und hier durch Desktop-Gegenstücke ersetzt.
plugins {
    alias(libs.plugins.c0re.jvm.library)
    alias(libs.plugins.ksp)
}

val sharedSources = rootProject.file("core/database/src/main/java")

sourceSets.named("main") {
    kotlin.srcDir(sharedSources)
    kotlin.exclude(
        "com/c0replayer/core/database/C0reDatabase.kt",
        "com/c0replayer/core/database/CredentialUrlMigration.kt",
        "com/c0replayer/core/database/di/**",
        "com/c0replayer/core/database/fts/FtsSchemaAndroid.kt",
        "com/c0replayer/core/database/util/TransactionsAndroid.kt",
    )
}

ksp {
    arg("room.generateKotlin", "true")
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:foundation"))
    api(libs.room.runtime)
    api(libs.androidx.paging.common)
    implementation(libs.room.paging)
    implementation(libs.sqlite.bundled)
    implementation(libs.kotlinx.coroutines.core)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
}
