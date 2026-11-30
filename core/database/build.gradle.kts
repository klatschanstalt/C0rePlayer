plugins {
    alias(libs.plugins.c0re.android.library)
    alias(libs.plugins.c0re.android.hilt)
}

android {
    namespace = "com.c0replayer.core.database"
    sourceSets {
        // Exportierte Schemata für MigrationTestHelper verfügbar machen.
        getByName("test").assets.directories.add("$projectDir/schemas")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
    api(libs.room.runtime)
    implementation(libs.room.ktx)
    // Paging 3: PagingSource-Abfragen für die VOD-Raster (PagingSource/PagingData erscheinen in der öffentlichen API).
    api(libs.androidx.paging.common)
    implementation(libs.room.paging)
    implementation(libs.kotlinx.coroutines.android)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.room.testing)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.truth)
    testImplementation(libs.sqlite.jdbc)
    testImplementation(libs.androidx.test.core)
}
