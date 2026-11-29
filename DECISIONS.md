# DECISIONS – Technische Entscheidungen

Format: Datum · Entscheidung · Begründung · Konsequenz. Nur wesentliche Entscheidungen.

## 2026-11-29 · Verifikation nur über CI
Lokale Gradle-Builds haben den Produktivserver zum Absturz gebracht. Alle Builds/Tests laufen in GitHub Actions (öffentliches Repo, kostenlos). Konsequenz: jede Änderung als Branch + PR; längere Feedback-Zyklen.

## 2026-11-29 · Android TV in derselben APK
Eine App für Phone/Tablet/Foldable/TV statt eigenem `:app-tv`-Modul. Begründung: eine Codebasis, gleiche Paket-ID/Signatur, Compose-Screens werden adaptiv. Konsequenz: D-Pad-Fokus und 10-Fuß-Layouts in allen Screens; CLAUDE.md §1 angepasst.

## 2026-11-29 · Regex nur ICU-kompatibel
Android kompiliert Regex mit ICU (strenger als java.util.regex, z. B. unmaskierte `}`). `IcuRegexCompatibilityTest` prüft alle Regex-Literale statisch. Anlass: Absturz jeder Wiedergabe in v1.0.0.

## 2026-11-29 · Lesbare Stacktraces im Release
`-dontobfuscate` + `SourceFile,LineNumberTable` bleiben, solange Diagnose ohne Mapping-Upload erfolgt (In-App-Absturzbericht). Shrinking/Optimierung bleiben aktiv.

## 2026-11-29 · minSdk 29 bleibt
Keine technische Notwendigkeit für eine Anhebung. Effekte ab API 31 (RenderEffect-Blur) erhalten Fallbacks.

## 2026-11-29 · Toolchain Ende 2026 (Paket 2)
Gradle 9.9.3, AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.14, Compose BOM 2026.11.01, Media3 1.11.1, Room 2.8.5, Hilt 2.60.1, OkHttp 5.5.1, Retrofit 3.0.0 – jeweils neueste stabile Version laut Maven-Metadaten (2026-11-29).
- **Eingebautes Kotlin (AGP 9):** `org.jetbrains.kotlin.android` wird nicht mehr angewendet; KGP 2.4.21 liegt nur über `apply false` im Root auf dem Classpath.
- **build-logic kompiliert gegen KGP 2.2.10** (`kotlinBuildLogic`): Gradles eingebettetes Kotlin kann keine 2.4-Metadaten lesen; die genutzte API (`compilerOptions`, `JvmTarget`) ist identisch.
- **compileSdk 37.2, targetSdk 36:** AndroidX 2026 (Compose 1.13, core 1.19) verlangt compileSdk ≥ 37.1. targetSdk bleibt 36, um das Android-17-Laufzeitverhalten (u. a. Local-Network-Berechtigung für LAN-Server wie Plex/Jellyfin) bewusst in einem eigenen Schritt zu übernehmen.
- **hiltViewModel** aus `hilt-lifecycle-viewmodel-compose` (Nachfolger von `hilt-navigation-compose`).
- **Lint** über alle Module mit Baseline (`app-mobile/lint-baseline.xml`); neue Funde brechen die CI.
- **OSV-Abhängigkeitsscan** nach Paket 12 verschoben: braucht Gradle-Dependency-Locking.
