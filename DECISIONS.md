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
