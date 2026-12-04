package com.c0replayer.mobile.e2e

import android.util.Log
import com.c0replayer.core.network.di.NetworkJson
import com.c0replayer.core.network.update.UpdateChecker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Debug-only: ersetzt die Standard-Bindung des [UpdateChecker] (explizites @Provides hat Vorrang vor @Inject-Konstruktor).
 * Ohne gesetzte/zulässige Property verhält sich der Checker exakt wie im Standard (GitHub-API, https).
 */
@Module
@InstallIn(SingletonComponent::class)
object UpdateE2EModule {
    @Provides
    fun provideUpdateChecker(client: OkHttpClient, @NetworkJson json: Json): UpdateChecker {
        val base = UpdateApiOverride.resolve(UpdateApiOverride.readProperty())
        return if (base != null) {
            Log.i(UpdateE2EActivity.TAG, "API-Override aktiv: $base")
            UpdateChecker.withApiBase(client, json, base)
        } else {
            UpdateChecker(client, json)
        }
    }
}
