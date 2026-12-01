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
  Optional baut der Job `reproducible-ffmpeg` (nur `workflow_dispatch` mit Input `with_ffmpeg: true`, lange Laufzeit)
  die FFmpeg-AAR zweimal nacheinander im gleichen Pfad (wie F-Droid), vergleicht AAR und `.so` per sha256 (bei
  Abweichung Diagnose) und baut danach die foss-APK mit der AAR. **Verifiziert:** Lauf 46594329202 – foss-APK und
  FFmpeg-AAR bit-identisch.
- Das Skript nutzt `SOURCE_DATE_EPOCH` (FFmpeg-Commit-Datum), `-ffile-prefix-map`/`-fdebug-prefix-map`, `ARFLAGS=rcD`,
  `--build-id=none` und Gradle ohne Build-Cache. Für den JNI-Wrapper (Media3-CMake) werden die Flags direkt in die
  `CMakeLists.txt` des Media3-Checkouts geschrieben, da AGP-CMake Umgebungs-Flags ignoriert.

## srclibs
Die Vorlage bezieht die Quellen als `srclibs` (`FFmpeg@<Commit>`, `media3@1.11.1`); `scripts/build-ffmpeg-extension.sh`
bekommt sie über `FFMPEG_SRC_DIR`/`MEDIA3_SRC_DIR` (`$$FFmpeg$$`/`$$media3$$`), klont dann nichts und prüft die Commits
(`git rev-parse HEAD`). Ohne diese Variablen klont das Skript wie bisher. Die Bezeichner sind nicht extern geprüft:
`FFmpeg` existiert vermutlich in fdroiddata; `media3` ggf. neu als `srclibs/media3.yml` anlegen (Vorlage:
`metadata/srclibs/media3.yml`). Das Skript verlinkt das FFmpeg-srclib nach `jni/ffmpeg` im Media3-Checkout und
schreibt dort Build-Artefakte (srclib-Verzeichnisse müssen beschreibbar sein).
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
