package com.c0replayer.core.model

import kotlinx.serialization.Serializable

/**
 * Benutzerprofil. Das Standardprofil ([DEFAULT_ID]) existiert immer und ist nicht löschbar.
 * Ein Kinderprofil ([isKids]) blendet PIN-gesperrte Kategorien vollständig aus.
 */
@Serializable
data class Profile(
    val id: Long,
    val name: String,
    val isKids: Boolean = false,
) {
    val isDefault: Boolean get() = id == DEFAULT_ID

    companion object {
        const val DEFAULT_ID = 1L

        /** Unlokalisierter Name des Standardprofils in der DB; die UI zeigt dafür einen übersetzten Namen. */
        const val DEFAULT_NAME = "Default"
        const val MAX_NAME_LENGTH = 32
    }
}

/** Reine Profil-Filter (JVM-testbar). */
object ProfileFilter {
    /** Kinderprofil: gesperrte Kategorien verschwinden komplett; sonst unverändert. */
    fun visibleCategories(categories: List<Category>, profile: Profile?): List<Category> =
        if (profile?.isKids == true) categories.filterNot { it.isLocked } else categories

    /** Kinderprofil: gesperrte Kategorie-IDs gelten als unsichtbar (nicht per PIN entsperrbar). */
    fun hiddenCategoryIds(lockedIds: Set<Long>, profile: Profile?): Set<Long> =
        if (profile?.isKids == true) lockedIds else emptySet()

    /** Kinderprofil: Inhalt einer gesperrten Kategorie ist nicht abspielbar (null = unbekannt, nicht blockiert). */
    fun isBlocked(categoryId: Long?, lockedIds: Set<Long>, profile: Profile?): Boolean =
        categoryId != null && categoryId in hiddenCategoryIds(lockedIds, profile)

    /** Wechsel weg vom Kinderprofil (zu einem anderen Profil) erfordert die PIN. */
    fun switchRequiresPin(current: Profile?, target: Profile): Boolean =
        current?.isKids == true && current.id != target.id && !target.isKids
}
