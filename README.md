**Deutsch** · [English](README.en.md)

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/hero-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/brand/hero-light.svg">
    <img src="docs/brand/hero-dark.svg" width="100%" alt="C0rePlayer-Logo auf einem Liquid-Glass-Banner">
  </picture>
</p>

# C0rePlayer

**Dein Live-TV, deine Filme und deine Serien an einem Ort.**

Verbinde deine IPTV-Playlists und Medienserver in einer App. Durchsuche deine Bibliothek, finde die nächste Sendung im Programmguide und öffne deine Favoriten per Fernbedienung auf Android TV.

**Kostenlos, quelloffen und werbefrei.** Für Smartphone, Tablet, Foldable und Android TV ab Android 10, auch als Desktop-App für Windows 10 und 11 sowie Linux (Debian, Ubuntu, Arch und Derivate). Die App erfordert kein Konto und nutzt keine eigene Nutzungsanalyse.

**[Neueste APK herunterladen](https://github.com/klatschanstalt/C0rePlayer/releases/latest)** · **[Windows-Version herunterladen](https://github.com/klatschanstalt/C0rePlayer/releases/latest)** · **[Linux-Version herunterladen](https://github.com/klatschanstalt/C0rePlayer/releases/latest)**  
[Downloads ansehen](#download) · [In drei Schritten starten](#schnellstart)

<p align="center">
  <img src="docs/brand/devices.png" width="100%" alt="C0rePlayer auf Smartphone, Fernseher und Laptop mit der Desktop-App">
</p>

> [!IMPORTANT]
> **Du bringst deine Inhalte mit.** Die App startet mit einer leeren Bibliothek. Füge eigene Playlists oder Dienste hinzu, die du nutzen darfst. C0rePlayer stellt keine Sender, Playlist-Abos oder Streams bereit und umgeht keinen Kopierschutz.

## Was du mit C0rePlayer machen kannst

- **Live-TV planen.** Sieh im zweidimensionalen TV-Guide, was gerade läuft und was als Nächstes kommt. Lege Erinnerungen an, speichere Lieblingssender und greife bei kompatiblen Quellen auf bereits ausgestrahlte Sendungen zu.
- **Deine Quellen gemeinsam durchsuchen.** Finde Sender, TV-Sendungen, Filme und Serien über die Volltextsuche. Nutze alle Quellen in einer Ansicht oder schränke die Bibliothek auf eine Playlist ein.
- **Mehrere Streams im Blick behalten.** Zeige mit Multi-View bis zu vier kompatible Streams gleichzeitig an. Für Nebenbei-Wiedergabe stehen je nach Gerät Bild-in-Bild, ein In-App-Miniplayer und Hintergrundton zur Verfügung.
- **Kompatibilität mit deinem Anbieter einstellen.** Wähle für jede Quelle oder als Standard einen oder mehrere gängige User-Agents (oder trage einen eigenen ein). Lehnt der Server den ersten ab, probiert die App automatisch den nächsten.
- **Auf dem Fernseher mit der Fernbedienung navigieren.** Die Oberfläche passt sich an verschiedene Bildschirmgrößen an. Auf Android TV und Google TV lässt sie sich per Steuerkreuz bedienen. Auf mobilen Geräten stehen Touch, Hoch- und Querformat sowie Split-Screen zur Verfügung.

## So sieht die App aus

<p align="center">
  <img src="docs/screenshots/phone-home-dark.png" width="300" alt="Startseite im dunklen Design mit Weiterschauen, Favoriten und TV-Guide">
</p>

**Startseite auf dem Smartphone.** Favoriten, zuletzt angesehene Inhalte und das laufende TV-Programm sind direkt erreichbar.

![TV-Guide mit Zeitachse und Sendungsblöcken auf einem Tablet](docs/screenshots/tablet-epg.png)

**TV-Guide auf dem Tablet.** Die Programmübersicht zeigt Sender und Sendezeiten gleichzeitig.

<p align="center">
  <img src="docs/brand/desktop.png" width="100%" alt="Desktop-App mit TV-Guide auf einem Laptop">
</p>

**Desktop-App für Windows und Linux.** Dieselben Quellentypen wie auf Android, mit Live-TV und TV-Guide (Programmraster), Filmen, Serien, Suche, Favoriten und Fortsetzen. Dazu kommen Multi-View mit bis zu vier Streams, ein Miniplayer, der immer im Vordergrund bleibt, Downloads (auch HLS-Filme und -Serien ohne DRM), Aufnahme ungeschützter Live-Streams, Google Cast, Profile mit Kinder-PIN und verschlüsselte Backups, die mit der Android-App kompatibel sind. Das Video läuft über libmpv, per GPU oder im Kompatibilitätsmodus (Software) mit automatischem Rückfall.

<details>
<summary>Weitere Ansichten ansehen</summary>

<p align="center">
  <img src="docs/screenshots/phone-player.png" width="300" alt="Videoplayer mit Wiedergabesteuerung auf dem Smartphone">
</p>

**Player auf dem Smartphone.** Wiedergabesteuerung und Player-Einstellungen liegen direkt am Video.

![Live-TV-Ansicht mit Senderliste auf Android TV](docs/screenshots/tv-livetv.png)

**Live-TV auf Android TV.** Sender und Kategorien sind per Fernbedienung erreichbar.

[Heller Modus](docs/screenshots/phone-home-light.png) · [Filme und Serien](docs/screenshots/phone-vod.png) · [Suche](docs/screenshots/phone-search.png)

</details>

Die Screenshots stammen aus UI-Tests der App und zeigen Beispieldaten.

## Quellen und Formate

- **M3U und M3U8.** Importiere eigene Playlists. Die App verarbeitet große Listen schrittweise, erkennt die Zeichenkodierung und unterstützt `.xz`-Dateien.
- **Xtream Codes.** Füge den Zugang eines eigenen Anbieters für Live-TV, Filme oder Serien hinzu.
- **Plex, Jellyfin und Emby.** Verbinde deine Medienserver. Für Stremio kannst du kompatible Add-ons als Quelle hinzufügen.
- **XMLTV.** Ergänze eine TV-Programmquelle, auch als `.xz`. Bei abweichenden Sendezeiten kannst du einen Zeitversatz einstellen.
- **Quellen verwalten.** Prüfe erkannte Duplikate im Importbericht, übertrage Quellen per QR-Code wahlweise ohne Zugangsdaten und stelle die automatische Synchronisierung etwa auf WLAN-Betrieb ein.

## Funktionen im Detail

### Live-TV und Programmguide

- Programmübersicht mit Markierung der aktuellen Uhrzeit, Erinnerungen und aus dem TV-Guide zusammengestellten Sport- und Eventansichten.
- Senderfavoriten sowie Kategorien, die du umbenennen, sortieren, ausblenden oder mit einer PIN schützen kannst.
- Catch-up und Timeshift bei passenden Xtream-, Flussonic- und Shift-Quellen sowie lokale Aufnahmen ungeschützter Streams (HLS, DASH mit fMP4, MPEG-TS, UDP/RTP; RTSP nur auf Windows und Linux).

### Filme und Serien

- Eigene Ansichten für Filme und Serien mit Details, Staffeln und Episoden.
- Wiedergabefortschritt pro Profil und Offline-Downloads für geeignete Inhalte.
- Optionale Trakt-Anbindung für den Wiedergabeverlauf, mit eigenem API-Schlüssel.

### Wiedergabe

- Media3/ExoPlayer mit Gesten für Helligkeit, Lautstärke und Spulen, Doppeltipp zum Springen und Auswahl von Tonspuren und Untertiteln.
- Wiedergabegeschwindigkeit, Zoommodi, Sleep-Timer und Audioverzögerung von −2 bis +2 Sekunden.
- Automatischer Neuaufbau unterbrochener Verbindungen mit steigenden Wartezeiten und Unterstützung für alternative Stream-URLs.
- Technische Stream-Statistiken, eingebettete Untertitel und optionale Untertitelsuche über OpenSubtitles mit eigenem API-Schlüssel.
- Windows und Linux: Startseite, Player-Optionen (Geschwindigkeit, Sleep-Timer, Zoom, Qualität, OpenSubtitles, Senderwechsel) und Sendungs-Erinnerungen wie auf Android.
- Windows und Linux: Audiogerät, Passthrough zum AV-Receiver, Lautstärke angleichen, Qualitätsprofile, Tone-Mapping und Spurmenü mit externen Untertiteln.
- Windows und Linux: adaptive Wiedergabe mit alternativen Decoder-Einstellungen bei Decoder- oder Ausgabeproblemen sowie optionale Übergabe an externe Player wie VLC oder mpv (nur nach Rückfrage).
- Systemdiagnose unter Einstellungen → Wiedergabe mit bereinigtem Export; die [Kompatibilitätsübersicht](docs/compatibility.de.md) zeigt, welche Codecs und Container automatisch getestet sind.
- HDR, Dolby Vision, Anpassung der Bildwiederholrate, UDP/RTP-Multicast (auch quellenspezifisch, z. B. `udp://quelle@gruppe:port`) sowie Google Cast abhängig von Gerät, Quelle, Netzwerkberechtigungen oder Google-Diensten auf dem Gerät. Bei Multi-View bestimmt unter anderem die verfügbare Decoderleistung die Anzahl gleichzeitiger Streams.

### Oberfläche und Profile

- Liquid-Glass-Oberfläche in Blau, Schwarz und Weiß mit hellem, dunklem und OLED-Design sowie reduzierbaren Animationen.
- Deutsche und englische App-Oberfläche, anpassbare Layouts sowie Bedienung per Touch, Steuerkreuz oder Tastatur.
- Profile mit individueller Weiterschauen-Liste und Kinderprofil, das sich per PIN verlassen lässt.
- Favoriten-Widget, App-Verknüpfungen und Deep Links für den direkten Einstieg.
- Gleiches Design und gleiche Einstellungen auf Android, Windows und Linux.

### Updates

- Eingebauter Updater für Installationen von GitHub: Die App vergleicht ihre Version mit dem neuesten Release (automatisch höchstens einmal am Tag, abschaltbar). Ein neues Release lädst du direkt herunter und installierst es über die vorhandene Version. Vor der Installation prüft die App die SHA-256-Prüfsumme; bei Desktop-Updates zusätzlich die OpenPGP-Signatur von `SHA256SUMS` (`SHA256SUMS.asc`).
- Die App wird ausschließlich über GitHub Releases verteilt. Unter Linux kann die signierte Paketquelle die Updates übernehmen.

## Download

Öffne **[GitHub Releases](https://github.com/klatschanstalt/C0rePlayer/releases/latest)** und wähle unter **Assets** die Datei für dein System.

### Android

- **`C0rePlayer-android.apk`.** Die eine Android-APK für Smartphone, Tablet und Android TV, mit Google Cast und zusätzlichen FFmpeg-Softwaredecodern für AC‑3, E‑AC‑3, DTS und MP2. Auf Geräten ohne Google-Dienste läuft sie ohne Cast.
- **`C0rePlayer-android-foss.apk`.** Byte-identische Übergangskopie derselben APK: Installationen der früheren foss-Variante (bis 2.19.x) fragen beim Update diesen Dateinamen an. Neu installierst du `C0rePlayer-android.apk`.

Die APK verwendet die Paket-ID `com.c0replayer.mobile` und dasselbe Signaturzertifikat wie alle früheren Versionen. Ein kompatibles Update kannst du über die vorhandene App installieren, damit Quellen und Einstellungen erhalten bleiben. Der eingebaute Updater (Einstellungen → Updates) erledigt das auf Wunsch automatisch.

### Windows 10 und 11 (x64)

Wähle `C0rePlayer-windows-x64.msi` zum Installieren (pro Benutzer, ohne Administratorrechte) oder `C0rePlayer-windows-x64-portable.zip` zum Entpacken und Starten von `C0rePlayer.exe`. Die Dateien sind nicht signiert: Zeigt Windows SmartScreen „Der Computer wurde durch Windows geschützt“, wähle **Weitere Informationen → Trotzdem ausführen**. Prüfe die Datei vorher wie unten beschrieben.

### Linux (x86_64)

Die Wiedergabe nutzt libmpv aus deiner Distribution (Hardware-Decoding über VA-API/NVDEC):

**Empfohlen: signierte Paketquelle** (Updates kommen mit dem normalen Systemupdate, apt bzw. pacman prüfen die Signatur jedes Pakets). Fingerabdruck des Signaturschlüssels: `FF840C31127D19B79FA58540AA680D5E0E4B9FF5`.

<details>
<summary>Paketquelle für Debian, Ubuntu und Derivate einrichten</summary>

```bash
sudo install -d -m 0755 /etc/apt/keyrings
curl -fsSL https://raw.githubusercontent.com/klatschanstalt/C0rePlayer/main/packaging/linux/c0replayer-archive-keyring.gpg | sudo tee /etc/apt/keyrings/c0replayer.gpg > /dev/null
printf 'Types: deb\nURIs: https://github.com/klatschanstalt/C0rePlayer/releases/latest/download\nSuites: ./\nSigned-By: /etc/apt/keyrings/c0replayer.gpg\n' | sudo tee /etc/apt/sources.list.d/c0replayer.sources
sudo apt update && sudo apt install c0replayer
```

</details>

<details>
<summary>Paketquelle für Arch Linux und Derivate einrichten</summary>

```bash
curl -fsSLo /tmp/c0replayer.asc https://raw.githubusercontent.com/klatschanstalt/C0rePlayer/main/packaging/linux/c0replayer-archive-keyring.asc
sudo pacman-key --add /tmp/c0replayer.asc
sudo pacman-key --lsign-key FF840C31127D19B79FA58540AA680D5E0E4B9FF5
printf '\n[c0replayer]\nSigLevel = Required DatabaseRequired\nServer = https://github.com/klatschanstalt/C0rePlayer/releases/latest/download\n' | sudo tee -a /etc/pacman.conf
sudo pacman -Syu c0replayer-bin
```

</details>

Alternativ einzelne Paketdateien:


- **Debian 12+, Ubuntu 22.04+ und Derivate** (z. B. Linux Mint, Pop!_OS, elementary OS): `C0rePlayer-linux-amd64.deb` herunterladen und mit `sudo apt install ./C0rePlayer-linux-amd64.deb` installieren. Abhängigkeiten wie libmpv installiert apt automatisch.
- **Arch Linux und Derivate** (z. B. Manjaro, EndeavourOS): `C0rePlayer-linux-x86_64.pkg.tar.zst` herunterladen und mit `sudo pacman -U C0rePlayer-linux-x86_64.pkg.tar.zst` installieren. Das PKGBUILD liegt unter [`packaging/arch`](packaging/arch).

Danach startest du C0rePlayer über das Anwendungsmenü oder mit `c0replayer`.

[Projektwebsite](https://c0re.pw/)

<details>
<summary>Downloads und Build-Herkunft prüfen</summary>

Lade die gewünschte Datei (APK, MSI, ZIP, DEB oder Arch-Paket) und `SHA256SUMS` aus demselben Release in einen Ordner. Prüfe die vorhandenen Dateien mit GNU Coreutils, unter Windows zum Beispiel in Git Bash oder mit `Get-FileHash` in PowerShell. Den zweiten Befehl führst du optional mit GitHub CLI aus. Setze dort für andere Systeme den entsprechenden Dateinamen ein.

```bash
sha256sum -c --ignore-missing SHA256SUMS
gh attestation verify C0rePlayer-android.apk \
  --repo klatschanstalt/C0rePlayer
```

[Öffentlicher Fingerabdruck des Signaturzertifikats](release/signing-cert.sha256) · [Release-Workflow](.github/workflows/release.yml)

</details>

## Schnellstart

1. **Installieren.** Lade die gewünschte APK herunter und öffne sie auf deinem Android-Gerät. Falls Android danach fragt, erlaube die Installation für die App, mit der du die Datei geöffnet hast. Unter Windows startest du die MSI-Datei oder entpackst das ZIP, unter Linux installierst du das Paket wie oben beschrieben.
2. **Quelle hinzufügen.** Folge dem Einrichtungsdialog oder öffne **Einstellungen → Quellen**. Hinterlege eine Playlist, einen unterstützten Medienserver oder ein Add-on. Für Live-TV kannst du zusätzlich einen XMLTV-Guide verbinden.
3. **Wiedergabe starten.** Wähle einen Sender, einen Film oder eine Episode. Über die Suche findest du Inhalte aus deinen eingerichteten Quellen.

## Datenschutz und Sicherheit

Zugangsdaten und API-Schlüssel werden auf dem Gerät verschlüsselt gespeichert. Für Sicherung und Wiederherstellung stehen verschlüsselte Backups zur Verfügung; sie enthalten neben Quellen und Einstellungen auch Kindersicherungs-PIN (als Hash), OpenSubtitles- und Trakt-Zugang sowie den Wiedergabefortschritt. Beim Abruf deiner Inhalte oder bei optionalen Integrationen wie Trakt und OpenSubtitles kommuniziert die App mit den jeweils eingerichteten Diensten. Für die Update-Prüfung fragt sie bei GitHub die neueste Version ab, ohne persönliche Daten zu senden; die automatische Prüfung lässt sich abschalten.

[Datenschutzerklärung](https://c0re.pw/privacy/) · [Sicherheitsrichtlinie](SECURITY.md) · [Sicherheitsproblem privat melden](https://github.com/klatschanstalt/C0rePlayer/security/advisories/new)

## FAQ

<details>
<summary>Warum ist meine Bibliothek nach der Installation leer?</summary>

Füge zuerst deine eigene Playlist, deinen Medienserver oder eine andere unterstützte Quelle hinzu. Ein XMLTV-Guide liefert Programmdaten zu vorhandenen Sendern.

</details>

<details>
<summary>Welche APK brauche ich für Android TV oder Google TV?</summary>

Dieselbe APK (`C0rePlayer-android.apk`) enthält einen TV-Launcher-Eintrag und unterstützt die Navigation per Fernbedienung. Google Cast setzt ein kompatibles Gerät mit Google-Diensten voraus. Streams mit eigenem User-Agent oder Referrer überträgt ein lokales Relay der App (nur während der Sitzung, nur im lokalen Netz); unter Windows kann die Firewall eingehende Verbindungen blockieren.

</details>

<details>
<summary>Warum warnt Windows beim Start?</summary>

Die Windows-Dateien sind nicht signiert. Zeigt SmartScreen eine Warnung, wähle **Weitere Informationen → Trotzdem ausführen**. Prüfe die Datei vorher mit `SHA256SUMS` und der Build-Attestation.

</details>

<details>
<summary>Welche Linux-Distributionen werden unterstützt?</summary>

Es gibt Pakete für x86_64: ein DEB für Debian 12+, Ubuntu 22.04+ und Derivate sowie ein Arch-Paket für Arch und Derivate. Libmpv wird aus deiner Distribution verwendet.

</details>

<details>
<summary>Warum fehlen Catch-up, HDR oder ein weiterer Multi-View-Stream?</summary>

Catch-up setzt ein Archivangebot deiner Quelle voraus. HDR und die Anzahl gleichzeitiger Streams hängen von der Kompatibilität und Decoderleistung deines Geräts ab.

</details>

<details>
<summary>Gibt es ein Abo oder kostenpflichtige Funktionen?</summary>

Die App ist kostenlos. Für einen separat bezogenen Mediendienst oder IPTV-Zugang gelten die Konditionen des jeweiligen Anbieters.

</details>

## Support und Mitmachen

- **Fragen und Ideen:** [GitHub Discussions](https://github.com/klatschanstalt/C0rePlayer/discussions)
- **Fehler und Funktionswünsche:** [GitHub Issues](https://github.com/klatschanstalt/C0rePlayer/issues). Gib App-Version, Gerät und Android-Version bzw. Betriebssystem/Distribution und Schritte zum Nachstellen an. Entferne Zugangsdaten und private Playlist-URLs aus Texten, Screenshots und Logs.
- **Code, Übersetzungen und Dokumentation:** [Mitwirken](CONTRIBUTING.md) · [Architektur](docs/architecture.md) · [Weitere Hilfe](SUPPORT.md)

Wenn du C0rePlayer gern nutzt, kannst du das Projekt mit einem Stern auf GitHub unterstützen oder es weiterempfehlen. [Projekt auf GitHub](https://github.com/klatschanstalt/C0rePlayer)

## Lizenz

C0rePlayer steht unter der [MIT-Lizenz](LICENSE). Die Android-App nutzt für zusätzliche Audioformate die separat gebaute Media3-FFmpeg-Erweiterung unter der LGPL. [FFmpeg-Build-Workflow](.github/workflows/ffmpeg-extension.yml) Die Windows-Pakete enthalten libmpv als separate Bibliothek in einem eigenen LGPL-Build ([Build-Workflow](.github/workflows/libmpv-windows-lgpl.yml)). Drittkomponenten, Lizenztexte und das Quellangebot: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) und [licenses/](licenses/); in den Apps unter „Open-Source-Lizenzen“ (Desktop: Einstellungen → Über, Android: Einstellungen → Datenschutz). Zu jedem Release gehören CycloneDX-SBOMs (Android play/foss, Desktop).
