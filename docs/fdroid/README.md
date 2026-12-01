# F-Droid (Variante `foss`)

## Aufnahme-Antrag
1. Vorlage `metadata/com.c0replayer.mobile.yml` in einen Fork von `gitlab.com/fdroid/fdroiddata` nach
   `metadata/com.c0replayer.mobile.yml` kopieren und als Merge-Request einreichen (Checkliste des
   fdroiddata-MR-Templates beachten, `fdroid lint` und `fdroid rewritemeta` laufen lassen).
2. Inclusion Policy: nur freie Lizenz (MIT), freie Abhängigkeiten ([licenses.md](licenses.md)), aktive
   Entwicklung (regelmäßige getaggte Releases `vX.Y.Z`), Quellcode öffentlich.
3. Fastlane-Metadaten liegen im Repo (`fastlane/metadata/android/{de-DE,en-US}`), F-Droid liest sie dort.

## AntiFeatures
Keine eingetragen. `NonFreeNet` ist nicht nötig: Die App enthält keine vorinstallierten Dienste (BYOC); Trakt und
OpenSubtitles sind optional und nur mit eigenem Nutzerschlüssel erreichbar, die Server sind
reine Zusatzfunktionen. Empfehlung: Beim MR erwähnen; fordern die Reviewer es, `NonFreeNet` ergänzen.
`NonFreeDep`/`Tracking`/`Ads` entfallen (GMS-frei, geprüft per CI).

## Reproducible Builds und Signatur
- Build ist deterministisch konfiguriert: kein DEPENDENCY_INFO-Block, keine VCS-Info im APK, keine Zeitstempel in
  `BuildConfig`; Repos nur `google()`, `mavenCentral()`, `gradlePluginPortal()`.
- Workflow `.github/workflows/reproducible.yml` (manuell + wöchentlich) baut `assembleFossRelease` unsigniert
  (`-Pc0re.unsigned=true`) zweimal in getrennten Checkouts/Gradle-Homes und vergleicht die APKs. Der Lauf nutzt die
  foss-APK ohne FFmpeg; der F-Droid-Build baut FFmpeg separat (`scripts/build-ffmpeg-extension.sh`, Laufzeit/NDK).
  Die Reproduzierbarkeit der FFmpeg-AAR ist damit NICHT bestätigt (offen).
- Das Release-Signaturzertifikat (`release/signing-cert.sha256`) steht als `AllowedAPKSigningKeys` in der Vorlage.
  Mit `Binaries:` übernimmt F-Droid die Upstream-Signatur, wenn der F-Droid-Build bit-identisch (ohne Signatur) ist.

## Lokaler Test (ohne Docker, nicht in diesem Projekt ausführen)
Voraussetzungen: fdroidserver (pip), JDK 21, Android SDK/NDK r26b, `ANDROID_HOME`.
```
git clone https://gitlab.com/fdroid/fdroiddata && cd fdroiddata
cp <C0rePlayer>/metadata/com.c0replayer.mobile.yml metadata/
fdroid lint com.c0replayer.mobile
fdroid build -v -l com.c0replayer.mobile:12
```
Der Build braucht Netzzugriff (Maven, Git für FFmpeg/Media3) und ist ressourcenintensiv (CI bevorzugen).
