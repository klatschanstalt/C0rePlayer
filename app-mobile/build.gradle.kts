plugins {
    alias(libs.plugins.c0re.android.application)
    alias(libs.plugins.c0re.android.compose)
    alias(libs.plugins.c0re.android.hilt)
    alias(libs.plugins.kotlin.serialization)
    // Screenshot-Tests (Shell, Onboarding); Bilder nur mit recordRoborazziPlayDebug.
    alias(libs.plugins.roborazzi)
}

/**
 * Release-Signierung ausschließlich über Umgebungsvariablen (in CI aus den Repository-Secrets befüllt).
 * Fehlt eine davon, bleibt die Release-APK unsigniert – im Repository liegen nie Schlüssel oder Passwörter.
 */
val releaseSigning: Map<String, String>? = listOf(
    "C0RE_KEYSTORE_FILE",
    "C0RE_KEYSTORE_PASSWORD",
    "C0RE_KEY_ALIAS",
    "C0RE_KEY_PASSWORD",
).associateWith { System.getenv(it).orEmpty() }
    .takeIf { env -> env.values.all { it.isNotBlank() } && file(env.getValue("C0RE_KEYSTORE_FILE")).isFile }
    // -Pc0re.unsigned=true erzwingt eine unsignierte Release-APK (reproduzierbarer Build, reproducible.yml).
    ?.takeUnless { providers.gradleProperty("c0re.unsigned").orNull == "true" }

android {
    namespace = "com.c0replayer.mobile"

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = file(releaseSigning.getValue("C0RE_KEYSTORE_FILE"))
                storePassword = releaseSigning.getValue("C0RE_KEYSTORE_PASSWORD")
                keyAlias = releaseSigning.getValue("C0RE_KEY_ALIAS")
                keyPassword = releaseSigning.getValue("C0RE_KEY_PASSWORD")
            }
        }
    }

    defaultConfig {
        applicationId = "com.c0replayer.mobile"
        versionCode = 31
        versionName = "2.16.0"
        // Nur für den Updater-Ende-zu-Ende-Test (android-update-e2e.yml). Die beiden Zeilen oben bleiben Literale, weil
        // Desktop-Build, build-msi.ps1 und release.yml die Version per Regex daraus lesen.
        providers.gradleProperty("c0re.versionCodeOverride").orNull?.toIntOrNull()?.let { versionCode = it }
        providers.gradleProperty("c0re.versionNameOverride").orNull?.takeIf { it.isNotBlank() }?.let { versionName = it }
    }

    // Reproduzierbarkeit (F-Droid): Der Google-verschluesselte Abhaengigkeits-Block (DEPENDENCY_INFO) ist nicht
    // deterministisch und wird von F-Droid abgelehnt; die DSL gilt variantenuebergreifend (auch fuer das Play-AAB).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // Verteilungsvarianten (gleiche Paket-ID/Signatur, versionNameSuffix leer):
    // - play: GitHub-/Play-Variante mit Google Cast (:core:cast) und vorgebauter FFmpeg-AAR.
    // - foss: ohne Google-Play-Dienste (kein :core:cast/GMS), FFmpeg nur über -Pc0re.ffmpegAar=<Pfad>.
    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            dimension = "distribution"
            buildConfigField("String", "DISTRIBUTION", "\"play\"")
        }
        create("foss") {
            dimension = "distribution"
            buildConfigField("String", "DISTRIBUTION", "\"foss\"")
        }
    }

    // Play-Bundle (bundlePlayRelease): ABI- und Dichte-Splits fuer kleinere Downloads. Kein Sprach-Split,
    // damit die In-App-Sprachwahl alle Ressourcen behaelt. Native Bibliotheken bleiben fuer 16-KB-Seiten
    // unkomprimiert/ausgerichtet (AGP-Standard, geprueft durch scripts/check-16kb.sh).
    bundle {
        abi { enableSplit = true }
        density { enableSplit = true }
        language { enableSplit = false }
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        // Robolectric/Roborazzi brauchen die Ressourcen (Strings, Drawables) im Unit-Test.
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        // Prüft auch alle Bibliotheksmodule; Altlasten stehen in der Baseline, neue Funde brechen den Build.
        checkDependencies = true
        baseline = file("lint-baseline.xml")
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = false
    }

    buildTypes {
        // Eigene Paket-ID: Die Debug-Variante lässt sich parallel zur installierten Release-Version testen.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Keine Git-Metadaten (version-control-info.textproto) im APK: haengt vom Checkout ab.
            vcsInfo { include = false }
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // Release-ähnlich (R8 an, nicht debuggable), debug-signiert: Messungen in perf.yml und :baselineprofile.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            // <profileable android:shell="true">: Perfetto/Macrobenchmark sehen App-Slices; Release bleibt unverändert.
            isProfileable = true
            matchingFallbacks += listOf("release")
            proguardFiles("benchmark-rules.pro")
        }
    }
}

dependencies {
    // Sicherheits-Untergrenze für transitive Abhängigkeiten (Media3 → Guava 33.3.1): GHSA-xxph-c9ww-hj94 /
    // CVE-2026-102554, behoben in 33.7.2. Constraint statt direkter Abhängigkeit – entfällt, sobald Media3 nachzieht.
    constraints {
        implementation(libs.guava) { because("GHSA-xxph-c9ww-hj94: Speicherallokation bei Deserialisierung") }
    }
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:network"))
    implementation(project(":core:parsers"))
    implementation(project(":core:player"))
    implementation(project(":feature:home"))
    implementation(project(":feature:livetv"))
    implementation(project(":feature:vod"))
    implementation(project(":feature:search"))
    implementation(project(":feature:player-ui"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    // Installiert das Baseline-Profil (src/main/baseline-prof.txt) beim ersten Start.
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.svg)
    implementation(libs.kotlinx.serialization.json)
    // Unverschlüsselter Onboarding-Status (keine sensiblen Daten), getrennt vom verschlüsselten :core:datastore.
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    // Stellt die ComponentActivity für createComposeRule() im Unit-Test-Manifest bereit.
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Google Cast (media3-cast, play-services-cast) nur in der Variante play; foss bleibt GMS-frei
    // (geprüft von scripts/check-foss-deps.sh in ci.yml). Hilt-Bindung je Variante in src/play bzw. src/foss.
    add("playImplementation", project(":core:cast"))

    // FFmpeg-Audio-Erweiterung (AC-3/E-AC-3/DTS/TrueHD/MP2 per Software), siehe docs/fdroid/README.md.
    // Wird von DefaultRenderersFactory (EXTENSION_RENDERER_MODE_ON) per Reflection gefunden. Fehlt das AAR,
    // baut/läuft die App ohne Software-Audio-Decoder.
    // - play: vorgebaute, per SHA-256 geprüfte AAR aus app-mobile/libs (CI lädt sie vom unveränderlichen Release-Tag).
    // - foss: keine vorgebaute AAR; wer aus dem Quellcode baut (z. B. F-Droid, scripts/build-ffmpeg-extension.sh),
    //   übergibt den Pfad per -Pc0re.ffmpegAar=<Pfad zur AAR>.
    val playFfmpegAar = file("libs/media3-decoder-ffmpeg-${libs.versions.media3.get()}.aar")
    if (playFfmpegAar.isFile) {
        add("playImplementation", files(playFfmpegAar))
        add("playImplementation", libs.media3.decoder.get())
    }
    val fossFfmpegAar = providers.gradleProperty("c0re.ffmpegAar").orNull
        ?.takeIf { it.isNotBlank() }
        ?.let { rootProject.file(it) }
    if (fossFfmpegAar != null) {
        require(fossFfmpegAar.isFile) { "c0re.ffmpegAar zeigt auf keine Datei: $fossFfmpegAar" }
        add("fossImplementation", files(fossFfmpegAar))
        add("fossImplementation", libs.media3.decoder.get())
    }
}
