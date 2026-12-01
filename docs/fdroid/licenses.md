# Lizenzen der foss-Variante (direkte Abhängigkeiten)

Quelle: `gradle/libs.versions.toml` und `app-mobile/build.gradle.kts`/Modul-Buildskripte. App-Lizenz: MIT.
Die Variante `foss` enthält weder `:core:cast` noch Google-Play-Dienste (CI: `scripts/check-foss-deps.sh`).
**Maßgeblich ist die CI-Liste:** der CI-Schritt `Lizenzprüfung foss` (`scripts/check-licenses.py`, Allowlist/Ausnahmen in
`docs/licenses-allowlist.txt`) erzeugt aus den aufgelösten POMs das Artefakt `licenses-foss` und die Job-Summary; unbekannte
oder nicht freie Lizenzen brechen den Build ab. Die Tabelle unten ist nur eine manuelle Übersicht.
Stand der Zuordnung: manuell aus den Projekt-Lizenzen; vor dem F-Droid-Antrag gegen die aufgelösten
Maven-POMs gegenprüfen (`./gradlew :app-mobile:dependencies --configuration fossReleaseRuntimeClasspath` in der CI).

| Abhängigkeit | Lizenz | Frei? |
|---|---|---|
| AndroidX (core, lifecycle, activity, navigation, work, glance, datastore, paging, room, profileinstaller, hilt-Integration, Compose, Material3, splashscreen) | Apache-2.0 | ja |
| Media3 (exoplayer, hls, dash, rtsp, datasource-okhttp, session, ui, decoder) | Apache-2.0 | ja |
| Media3-FFmpeg-Erweiterung (selbst gebaut) + FFmpeg (ohne GPL/nonfree) | Apache-2.0 / LGPL-2.1+ | ja |
| Dagger/Hilt | Apache-2.0 | ja |
| OkHttp, Retrofit | Apache-2.0 | ja |
| kotlinx-serialization, kotlinx-coroutines, Kotlin-Stdlib | Apache-2.0 | ja |
| Coil 3 (compose, network-okhttp, svg) | Apache-2.0 | ja |
| Haze (dev.chrisbanes.haze) | Apache-2.0 | ja |
| ZXing core, zxing-android-embedded | Apache-2.0 | ja |
| xz (org.tukaani) | 0BSD / Public Domain | ja |
| Nur Test/Build: JUnit (EPL-1.0), Robolectric (MIT), Truth (Apache-2.0), Roborazzi (Apache-2.0), sqlite-jdbc (Apache-2.0), AGP/KSP (Apache-2.0) | siehe links | nicht Teil der APK |

Nicht frei / ausgeschlossen: `com.google.android.gms:play-services-cast` und `androidx.media3:media3-cast`
(nur Variante `play`, nicht in `foss`). Keine weiteren nicht-freien Abhängigkeiten bekannt.
