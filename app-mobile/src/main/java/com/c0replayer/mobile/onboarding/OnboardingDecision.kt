package com.c0replayer.mobile.onboarding

/** Ergebnis der Onboarding-Entscheidung. */
enum class OnboardingState {
    /** Gesehen-Status oder Quellen noch nicht geladen – nichts anzeigen, App normal starten. */
    Loading,
    Show,
    Hidden,
}

/** Reine Entscheidungslogik (JVM-testbar). `null` = noch nicht geladen. */
object OnboardingDecision {
    /**
     * Onboarding nur beim ersten Start ohne Quellen: bereits gesehen → nie wieder; vorhandene Quellen
     * (Bestandsnutzer nach Update) → nicht zeigen.
     */
    fun decide(seen: Boolean?, sourceCount: Int?): OnboardingState = when {
        seen == true -> OnboardingState.Hidden
        seen == null || sourceCount == null -> OnboardingState.Loading
        sourceCount > 0 -> OnboardingState.Hidden
        else -> OnboardingState.Show
    }

    /**
     * Bestandsnutzer mit Quellen werden still als „gesehen“ markiert, damit das Onboarding auch nach dem
     * späteren Löschen aller Quellen nicht mehr erscheint.
     */
    fun shouldMarkSeenSilently(seen: Boolean?, sourceCount: Int?): Boolean =
        seen == false && sourceCount != null && sourceCount > 0
}
