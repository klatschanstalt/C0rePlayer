package com.c0replayer.mobile.onboarding

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Eigener, unverschlüsselter Preferences-DataStore nur für den Onboarding-Status (keine sensiblen Daten).
 * Bewusst getrennt vom verschlüsselten DataStore in `:core:datastore`, dessen Schlüssel unverändert bleiben.
 */
private val Context.onboardingDataStore: DataStore<Preferences> by preferencesDataStore(name = "c0re_onboarding")

@Singleton
class OnboardingStore @Inject constructor(@ApplicationContext private val context: Context) {

    val seen: Flow<Boolean> = context.onboardingDataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[KEY_SEEN] ?: false }
        .distinctUntilChanged()

    suspend fun markSeen() {
        context.onboardingDataStore.edit { it[KEY_SEEN] = true }
    }

    private companion object {
        val KEY_SEEN = booleanPreferencesKey("onboarding_seen")
    }
}
