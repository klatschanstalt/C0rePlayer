import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Windows-Desktop-Version (Vorschau, Spike W0): Compose Desktop + libmpv über JNA.
// Unabhängig von den Android-Modulen; die gemeinsame Codebasis folgt in späteren Paketen (KMP).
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
    implementation(libs.kotlinx.coroutines.swing)
    implementation(project(":core:data-jvm"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.paging.common)
    // XmlPull-Implementierung für den XMLTV-Parser (auf Android Teil der Plattform).
    runtimeOnly(libs.kxml2)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    testImplementation(kotlin("test"))
}

// Tests schreiben nie ins Benutzerprofil: Datenordner im Build-Verzeichnis.
tasks.withType<Test>().configureEach {
    systemProperty("c0re.dataDir", layout.buildDirectory.dir("test-data").get().asFile.absolutePath)
}

compose.desktop {
    application {
        mainClass = "com.c0replayer.desktop.MainKt"
        jvmArgs += listOf("-Xmx768m", "-Dsun.java2d.d3d=true")

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "C0rePlayer"
            packageVersion = "2.8.0"
            description = "C0rePlayer – IPTV and media player (Windows preview)"
            vendor = "klatschanstalt"
            copyright = "MIT License"
            licenseFile.set(rootProject.file("LICENSE"))
            // Native Bibliotheken (libmpv-2.dll) liegen in app-desktop/resources/windows, geladen über
            // System.getProperty("compose.application.resources.dir"); CI lädt sie mit SHA-256-Prüfung.
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))
            modules("java.instrument", "jdk.unsupported", "java.sql", "java.naming", "jdk.crypto.ec")

            windows {
                menuGroup = "C0rePlayer"
                perUserInstall = true
                dirChooser = true
                shortcut = true
                menu = true
                // Fest: ermöglicht Upgrades über neuere MSI-Versionen.
                upgradeUuid = "116f7171-cc5b-4643-af11-91caae431757"
            }
        }
    }
}
