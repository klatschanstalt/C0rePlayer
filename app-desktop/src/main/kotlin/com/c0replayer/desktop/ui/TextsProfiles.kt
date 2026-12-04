package com.c0replayer.desktop.ui

// Texte für Profile, Kindersicherung und Backup (Paket "Profile & Backup").

val Texts.profilesTitle: String get() = t("Profile", "Profiles")
val Texts.profileActive: String get() = t("aktiv", "active")
val Texts.profileKids: String get() = t("Kinderprofil", "Kids profile")
val Texts.profileName: String get() = t("Name", "Name")
val Texts.profileAdd: String get() = t("Profil anlegen", "Add profile")
val Texts.profileRename: String get() = t("Bearbeiten", "Edit")
val Texts.profileDelete: String get() = t("Löschen", "Delete")
val Texts.profileSwitch: String get() = t("Wechseln", "Switch")
val Texts.profileDeleteConfirm: String get() = t("Profil samt Favoriten und Fortschritt löschen?", "Delete profile including favourites and progress?")
val Texts.profileInvalidName: String get() = t("Bitte einen Namen eingeben.", "Please enter a name.")
val Texts.profileDuplicate: String get() = t("Dieser Name ist bereits vergeben.", "This name is already taken.")
val Texts.profileNotFound: String get() = t("Profil nicht gefunden.", "Profile not found.")
val Texts.profileCannotDeleteDefault: String get() = t("Das Standardprofil kann nicht gelöscht werden.", "The default profile cannot be deleted.")
val Texts.profilePinNeeded: String get() = t("Zum Verlassen des Kinderprofils ist die Eltern-PIN nötig.", "The parental PIN is required to leave the kids profile.")

val Texts.parentalTitle: String get() = t("Kindersicherung", "Parental control")
val Texts.pinLabel: String get() = t("PIN", "PIN")
val Texts.pinCurrent: String get() = t("Aktuelle PIN", "Current PIN")
val Texts.pinNew: String get() = t("Neue PIN (4–8 Ziffern)", "New PIN (4–8 digits)")
val Texts.pinRepeat: String get() = t("PIN wiederholen", "Repeat PIN")
val Texts.pinSet: String get() = t("PIN festlegen", "Set PIN")
val Texts.pinChange: String get() = t("PIN ändern", "Change PIN")
val Texts.pinRemove: String get() = t("PIN entfernen", "Remove PIN")
val Texts.pinStatusSet: String get() = t("Eine PIN ist gesetzt.", "A PIN is set.")
val Texts.pinStatusNone: String get() = t("Keine PIN gesetzt.", "No PIN set.")
val Texts.pinInvalid: String get() = t("Die PIN muss aus 4 bis 8 Ziffern bestehen.", "The PIN must have 4 to 8 digits.")
val Texts.pinMismatch: String get() = t("Die PINs stimmen nicht überein.", "The PINs do not match.")
val Texts.pinSaved: String get() = t("PIN gespeichert.", "PIN saved.")
val Texts.pinRemoved: String get() = t("PIN entfernt.", "PIN removed.")
fun Texts.pinWrong(remaining: Int): String = t("Falsche PIN. Noch $remaining Versuche bis zur Sperre.", "Wrong PIN. $remaining attempts left before lockout.")
fun Texts.pinLockedUntil(time: String): String = t("Zu viele Fehlversuche. Gesperrt bis $time.", "Too many attempts. Locked until $time.")
val Texts.lockedCategories: String get() = t("Gesperrte Kategorien", "Locked categories")
val Texts.lockedCategoriesHint: String get() = t(
    "Gesperrte Kategorien sind in Kinderprofilen in Live-TV, Filmen, Serien und Suche unsichtbar.",
    "Locked categories are invisible in kids profiles in Live TV, Movies, Series and Search.",
)
val Texts.noCategories: String get() = t("Keine Kategorien vorhanden.", "No categories available.")
val Texts.confirm: String get() = t("OK", "OK")
val Texts.cancel: String get() = t("Abbrechen", "Cancel")

val Texts.backupTitle: String get() = t("Backup", "Backup")
val Texts.backupHint: String get() = t(
    "Verschlüsseltes Backup (kompatibel zur Android-App) mit Quellen, Zugangsdaten, Profilen, Favoriten und Einstellungen. Zusätzlich Kindersicherungs-PIN (als Hash), OpenSubtitles-/Trakt-Zugang und Wiedergabefortschritt. Nicht enthalten: Inhalte, Catch-up-Fortschritt.",
    "Encrypted backup (compatible with the Android app) with sources, credentials, profiles, favourites and settings. Also parental-control PIN (as a hash), OpenSubtitles/Trakt access and watch progress. Not included: content, catch-up progress.",
)
val Texts.backupExport: String get() = t("Backup exportieren", "Export backup")
val Texts.backupImport: String get() = t("Backup importieren", "Import backup")
val Texts.backupPassword: String get() = t("Passwort", "Password")
val Texts.backupPasswordRepeat: String get() = t("Passwort wiederholen", "Repeat password")
val Texts.backupPasswordShort: String get() = t("Das Passwort braucht mindestens 8 Zeichen.", "The password needs at least 8 characters.")
val Texts.backupPasswordMismatch: String get() = t("Die Passwörter stimmen nicht überein.", "The passwords do not match.")
val Texts.backupExportDialog: String get() = t("Backup speichern", "Save backup")
val Texts.backupImportDialog: String get() = t("Backup auswählen", "Choose backup")
val Texts.backupExported: String get() = t("Backup gespeichert.", "Backup saved.")
val Texts.backupWorking: String get() = t("Bitte warten …", "Please wait …")
val Texts.backupWrongPassword: String get() = t("Falsches Passwort oder beschädigte Datei.", "Wrong password or damaged file.")
val Texts.backupInvalid: String get() = t("Keine gültige C0rePlayer-Backup-Datei.", "Not a valid C0rePlayer backup file.")
val Texts.backupUnsupported: String get() = t("Backup stammt aus einer neueren App-Version.", "Backup was created by a newer app version.")
val Texts.backupFailed: String get() = t("Vorgang fehlgeschlagen.", "Operation failed.")
val Texts.backupRestoreFailedRolledBack: String get() = t("Import fehlgeschlagen, der vorherige Stand wurde wiederhergestellt.", "Import failed, the previous state was restored.")
val Texts.backupRestoreFailed: String get() = t("Import fehlgeschlagen.", "Import failed.")
val Texts.backupReplaceTitle: String get() = t("Bestehende Daten ersetzen?", "Replace existing data?")
fun Texts.backupReplaceText(sources: Int, profiles: Int, categories: Int, favorites: Int, extrasDe: String = "", extrasEn: String = ""): String = t(
    "Das Backup enthält $sources Quellen, $profiles Profile, $categories Kategorie-Anpassungen und $favorites Favoriten$extrasDe. Aktuelle Quellen, Profile und Einstellungen werden ersetzt.",
    "The backup contains $sources sources, $profiles profiles, $categories category customisations and $favorites favourites$extrasEn. Current sources, profiles and settings will be replaced.",
)

/** Zusatzangaben (Fortschritt, PIN, Zugänge) für [backupReplaceText]; leer, wenn nichts davon enthalten ist. */
fun backupExtras(progress: Int, pin: Boolean, openSubtitles: Boolean, trakt: Boolean): Pair<String, String> {
    val de = buildList {
        if (progress > 0) add("$progress Fortschrittseinträge")
        if (pin) add("Kindersicherungs-PIN")
        if (openSubtitles) add("OpenSubtitles-Zugang")
        if (trakt) add("Trakt-Zugang")
    }
    val en = buildList {
        if (progress > 0) add("$progress watch progress entries")
        if (pin) add("parental-control PIN")
        if (openSubtitles) add("OpenSubtitles access")
        if (trakt) add("Trakt access")
    }
    return (if (de.isEmpty()) "" else " sowie " + de.joinToString(", ")) to (if (en.isEmpty()) "" else " and " + en.joinToString(", "))
}
val Texts.backupReplace: String get() = t("Ersetzen", "Replace")
fun Texts.backupImported(failedSyncs: Int): String =
    if (failedSyncs == 0) t("Backup importiert.", "Backup imported.")
    else t("Backup importiert, bei $failedSyncs Quellen schlug der Abgleich fehl.", "Backup imported, sync failed for $failedSyncs sources.")
