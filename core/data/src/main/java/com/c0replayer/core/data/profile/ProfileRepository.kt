package com.c0replayer.core.data.profile

import com.c0replayer.core.database.dao.FavoriteDao
import com.c0replayer.core.database.dao.ProfileDao
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.datastore.ParentalControl
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.WidgetUpdater
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Ergebnis von Profil-Aktionen (Anlegen, Umbenennen, Löschen, Wechseln). */
sealed interface ProfileResult {
    data object Done : ProfileResult
    data object InvalidName : ProfileResult
    data object DuplicateName : ProfileResult
    data object NotFound : ProfileResult
    data object CannotDeleteDefault : ProfileResult

    /** Verlassen eines Kinderprofils: PIN nötig, aber nicht angegeben. */
    data object PinRequired : ProfileResult
    data class WrongPin(val remainingAttempts: Int) : ProfileResult
    data class LockedOut(val untilMs: Long) : ProfileResult
}

/** Reine Namensprüfung (JVM-testbar). */
object ProfileNames {
    fun normalize(name: String): String = name.trim().take(Profile.MAX_NAME_LENGTH)

    fun validate(name: String, existing: List<Profile>, ignoreId: Long? = null): ProfileResult? {
        val n = normalize(name)
        if (n.isEmpty()) return ProfileResult.InvalidName
        if (existing.any { it.id != ignoreId && it.name.equals(n, ignoreCase = true) }) return ProfileResult.DuplicateName
        return null
    }
}

/**
 * Profile: Verwaltung und aktives Profil (DataStore `activeProfileId`). Ein Wechsel weg vom Kinderprofil
 * (auch Löschen/Umstellen des aktiven Kinderprofils) erfordert die Eltern-PIN, sofern eine gesetzt ist.
 */
@Singleton
class ProfileRepository @Inject constructor(
    private val dao: ProfileDao,
    private val favoriteDao: FavoriteDao,
    private val preferences: UserPreferencesRepository,
    private val parentalControl: ParentalControl,
    private val widgetUpdater: WidgetUpdater = WidgetUpdater.None,
) {
    val profiles: Flow<List<Profile>> = dao.observeAll().map { list -> list.map { it.asModel() } }

    /** Aktives Profil; fällt auf das Standardprofil zurück, falls die gespeicherte ID nicht (mehr) existiert. */
    val activeProfile: Flow<Profile> = combine(profiles, preferences.activeProfileId) { all, id ->
        all.firstOrNull { it.id == id } ?: all.firstOrNull { it.isDefault } ?: Profile(Profile.DEFAULT_ID, Profile.DEFAULT_NAME)
    }.distinctUntilChanged()

    suspend fun create(name: String, isKids: Boolean): ProfileResult {
        ProfileNames.validate(name, dao.getAll().map { it.asModel() })?.let { return it }
        dao.insert(ProfileEntity(name = ProfileNames.normalize(name), isKids = isKids))
        return ProfileResult.Done
    }

    suspend fun update(id: Long, name: String, isKids: Boolean, pin: String? = null): ProfileResult {
        val all = dao.getAll().map { it.asModel() }
        val target = all.firstOrNull { it.id == id } ?: return ProfileResult.NotFound
        ProfileNames.validate(name, all, ignoreId = id)?.let { return it }
        // Kinderprofil-Schutz aufheben, solange es aktiv ist = Verlassen des Kinderprofils.
        if (target.isKids && !isKids && isActive(id)) leaveKidsCheck(pin)?.let { return it }
        dao.update(id, ProfileNames.normalize(name), isKids)
        widgetUpdater.favoritesChanged()
        return ProfileResult.Done
    }

    suspend fun delete(id: Long, pin: String? = null): ProfileResult {
        if (id == Profile.DEFAULT_ID) return ProfileResult.CannotDeleteDefault
        val target = dao.getById(id)?.asModel() ?: return ProfileResult.NotFound
        val wasActive = isActive(id)
        if (wasActive && target.isKids) leaveKidsCheck(pin)?.let { return it }
        dao.deleteProgress(id)
        favoriteDao.deleteForProfile(id)
        dao.delete(id)
        if (wasActive) preferences.setActiveProfile(Profile.DEFAULT_ID)
        widgetUpdater.favoritesChanged()
        return ProfileResult.Done
    }

    suspend fun switchTo(id: Long, pin: String? = null): ProfileResult {
        val target = dao.getById(id)?.asModel() ?: return ProfileResult.NotFound
        val current = activeProfile.first()
        if (ProfileFilter.switchRequiresPin(current, target)) leaveKidsCheck(pin)?.let { return it }
        preferences.setActiveProfile(id)
        widgetUpdater.favoritesChanged()
        return ProfileResult.Done
    }

    private suspend fun isActive(id: Long): Boolean = activeProfile.first().id == id

    /** `null` = frei (PIN korrekt oder keine PIN gesetzt), sonst das Fehlerergebnis. */
    private suspend fun leaveKidsCheck(pin: String?): ProfileResult? {
        if (!parentalControl.isPinSet.first()) return null
        if (pin == null) return ProfileResult.PinRequired
        return when (val check = parentalControl.verify(pin)) {
            PinCheck.Success, PinCheck.NoPinSet -> null
            is PinCheck.Wrong -> ProfileResult.WrongPin(check.remainingAttempts)
            is PinCheck.LockedOut -> ProfileResult.LockedOut(check.untilMs)
        }
    }
}
