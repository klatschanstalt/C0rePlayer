// Desktop-Zwilling von :core:data: Quellen-Sync (M3U, Xtream, Plex, Jellyfin, Emby, Stremio, XMLTV), Profile,
// Backup, Trakt – kompiliert aus den Quellen von :core:data ohne WorkManager/Hilt-Android-Dateien.
// Zeitplanung und Verdrahtung übernimmt :app-desktop.
plugins {
    alias(libs.plugins.c0re.jvm.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.c0re.jvm.androidstrings)
}

androidStrings {
    resDir.set(rootProject.layout.projectDirectory.dir("core/data/src/main/res"))
    packageName.set("com.c0replayer.core.data")
}

sourceSets.named("main") {
    kotlin.srcDir(rootProject.file("core/data/src/main/java"))
    kotlin.exclude(
        "com/c0replayer/core/data/sync/SyncScheduler.kt",
        "com/c0replayer/core/data/sync/SyncNotifications.kt",
        "com/c0replayer/core/data/sync/SourceSyncWorker.kt",
        "com/c0replayer/core/data/sync/AndroidLocalContentOpener.kt",
        "com/c0replayer/core/data/storage/AndroidAppFilesDir.kt",
        "com/c0replayer/core/data/di/**",
        "com/c0replayer/core/data/backup/BackupModule.kt",
    )
}

dependencies {
    api(project(":core:model"))
    api(project(":core:foundation"))
    api(project(":core:database-jvm"))
    api(project(":core:datastore-jvm"))
    api(project(":core:network"))
    api(project(":core:parsers"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kxml2)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
