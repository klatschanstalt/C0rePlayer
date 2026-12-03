// Reines JVM-Modul (M3U, XMLTV, Catch-up, Klassifizierung) – gemeinsam für Android und Windows-Desktop.
plugins {
    alias(libs.plugins.c0re.jvm.library)
    alias(libs.plugins.c0re.jvm.hilt)
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:foundation"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.xz)
    // XmlPull-API: auf Android Teil der Plattform, Desktop bringt kxml2 mit.
    compileOnly(libs.xmlpull)
    testImplementation(libs.kxml2)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.truth)
}
