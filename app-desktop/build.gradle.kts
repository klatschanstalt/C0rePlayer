import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Windows-Desktop-Version (Vorschau, Spike W0): Compose Desktop + libmpv über JNA.
// Unabhängig von den Android-Modulen; die gemeinsame Codebasis folgt in späteren Paketen (KMP).
// Eine Versionsnummer für Android und Windows: versionName aus :app-mobile.
val appVersion: String = Regex("""versionName\s*=\s*"([0-9]+\.[0-9]+\.[0-9]+)"""")
    .find(rootProject.file("app-mobile/build.gradle.kts").readText())!!.groupValues[1]

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.compose.mp.ui)
    implementation(libs.compose.mp.foundation)
    implementation(libs.compose.mp.material3)
    implementation(libs.jna)
    implementation(libs.jna.platform)
    implementation(libs.jmdns)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(project(":core:data-jvm"))
    implementation(project(":core:designsystem-jvm"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.paging.common)
    // XmlPull-Implementierung für den XMLTV-Parser (auf Android Teil der Plattform).
    runtimeOnly(libs.kxml2)
    // QR-Code für „Quelle per QR teilen“ (gleiche Bibliothek wie Android, reine Java-Bibliothek).
    implementation(libs.zxing.core)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    testImplementation(kotlin("test"))
    testImplementation(libs.compose.mp.ui.test)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
}

// Tests schreiben nie ins Benutzerprofil: Datenordner im Build-Verzeichnis.
// Version für „Über“ (Manifest Implementation-Version).
tasks.named<Jar>("jar") {
    manifest { attributes("Implementation-Version" to appVersion, "Implementation-Title" to "C0rePlayer") }
}

tasks.withType<Test>().configureEach {
    systemProperty("c0re.dataDir", layout.buildDirectory.dir("test-data").get().asFile.absolutePath)
    providers.gradleProperty("c0re.brandShots").orNull?.let { systemProperty("c0re.brandShots", it) }
}

// Lizenzdateien (LICENSE, THIRD-PARTY-NOTICES.md, licenses/): einmal als Ressourcen im Jar (Einstellungen -> Über ->
// Open-Source-Lizenzen) und einmal im App-Verzeichnis der Pakete (MSI, ZIP, deb, Arch: <App>/resources/legal).
fun Sync.legalFiles() {
    from(rootProject.file("LICENSE"))
    from(rootProject.file("THIRD-PARTY-NOTICES.md"))
    from(rootProject.file("licenses")) { into("licenses") }
}
val syncLegalJarResources = tasks.register<Sync>("syncLegalJarResources") {
    destinationDir = layout.buildDirectory.dir("generated/legal-resources/legal").get().asFile
    legalFiles()
}
val syncLegalAppResources = tasks.register<Sync>("syncLegalAppResources") {
    destinationDir = project.layout.projectDirectory.dir("resources/common/legal").asFile
    legalFiles()
}
sourceSets.named("main") {
    resources.srcDir(layout.buildDirectory.dir("generated/legal-resources"))
}
tasks.named("processResources") { dependsOn(syncLegalJarResources) }
tasks.matching { it.name != "syncLegalAppResources" && (it.name.contains("AppResources", ignoreCase = true) || it.name == "createDistributable") }
    .configureEach { dependsOn(syncLegalAppResources) }

compose.desktop {
    application {
        mainClass = "com.c0replayer.desktop.MainKt"
        // Linux: Java2D-XRender aus – beim Schließen eines eingebetteten mpv-Fensters gab XRender eine ungültige
        // Ressource frei (RenderBadPicture), und Xlib beendet den Prozess. Compose zeichnet ohnehin über Skia.
        jvmArgs += listOf("-Xmx768m", "-Dsun.java2d.d3d=true", "-Dsun.java2d.xrender=false")

        nativeDistributions {
            // Der MSI-Installer wird mit eigener WiX-Definition gebaut (app-desktop/installer, scripts/build-msi.ps1).
            targetFormats(TargetFormat.Msi)
            packageName = "C0rePlayer"
            packageVersion = appVersion
            description = "C0rePlayer – IPTV and media player"
            vendor = "klatschanstalt"
            copyright = "MIT License"
            licenseFile.set(rootProject.file("LICENSE"))
            // Native Bibliotheken (libmpv-2.dll) liegen in app-desktop/resources/windows, geladen über
            // System.getProperty("compose.application.resources.dir"); CI lädt sie mit SHA-256-Prüfung.
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))
            modules("java.instrument", "jdk.unsupported", "java.sql", "java.naming", "jdk.crypto.ec", "jdk.httpserver")

            windows {
                iconFile.set(project.file("icons/c0replayer.ico"))
                menuGroup = "C0rePlayer"
                perUserInstall = true
                // Kein Ordnerwahl-Dialog: jpackage bräuchte dafür eine Custom-Action-DLL (wixhelper.dll), die die
                // Visual-C++-Laufzeit voraussetzt und ohne sie mit Fehler 1723 abbricht. Installation pro Benutzer ohne Nachfrage.
                dirChooser = false
                shortcut = true
                menu = true
                // Fest: ermöglicht Upgrades über neuere MSI-Versionen.
                upgradeUuid = "116f7171-cc5b-4643-af11-91caae431757"
            }
        }
    }
}
