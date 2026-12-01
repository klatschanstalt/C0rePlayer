# Play-Listing-Checkliste

- [ ] **Paket-ID** `com.c0replayer.mobile`; Upload des signierten AAB `C0rePlayer-play.aab` aus dem Release (Play App Signing aktivieren; Upload-Schlüssel = bisheriges Signaturzertifikat prüfen, Fingerabdruck in `release/signing-cert.sha256`).
- [ ] **Kategorie:** Video-Player und -Editoren (Video Players & Editors).
- [ ] **Preis:** kostenlos, keine Werbung, keine In-App-Käufe (Data-safety/„Enthält Werbung: Nein“).
- [ ] **Altersfreigabe (IARC):** Fragebogen wahrheitsgemäß; Hinweis: App enthält selbst keine Inhalte, kann aber nutzergewählte Inhalte abspielen. Erwartung: niedrige Einstufung, Option „Nutzergenerierte/ externe Inhalte“ prüfen und ggf. höher einstufen.
- [ ] **Zielgruppe:** nur Erwachsene/Jugendliche (nicht Kinder-gerichtet, keine Familienrichtlinie); mindestens 13+ bzw. 18+, nicht „unter 13“.
- [ ] **Datenschutz-URL:** `https://klatschanstalt.github.io/C0rePlayer/privacy` (GitHub Pages, Quelle `docs/privacy-policy.md`).
- [ ] **Data safety:** siehe `data-safety.md`; **Berechtigungen/Foreground-Services:** siehe `permissions.md`.
- [ ] **App-Zugriff / Reviewer:** siehe `review-notes.md` (Platzhalter in der Play Console eintragen).
- [ ] **Store-Texte/Bildmaterial:** über `fastlane/` (separat gepflegt); Screenshots Phone, 7"/10"-Tablet, ggf. TV; Feature-Grafik 1024x500; Icon 512x512; keine Markenrechtsverletzung, kein Hinweis auf bestimmte Sender/Piraterie.
- [ ] **Zielgeräte:** Phone, Tablet, TV (Leanback), 16-KB-Seiten (CI: `scripts/check-16kb.sh`).
- [ ] **Closed Testing:** Bei neuen persönlichen Entwicklerkonten Pflicht: mindestens **12 Tester über 14 Tage durchgehend** (Opt-in) im Closed-Test-Track, danach Produktionszugriff beantragen.
- [ ] **Release-Gate grün** (Emulator-Smoke und Upgrade-Test), Provenance/SHA256SUMS am Release vorhanden, `mapping.txt` in die Play Console hochladen (Debug-Symbole/Deobfuscation).
