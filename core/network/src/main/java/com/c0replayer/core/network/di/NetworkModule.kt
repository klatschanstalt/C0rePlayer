package com.c0replayer.core.network.di

import com.c0replayer.core.network.http.SafeRedirectPolicy
import com.c0replayer.core.network.http.UrlRedactor
import com.c0replayer.core.network.http.UserAgentInterceptor
import com.c0replayer.core.network.json.C0reNetworkJson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

/**
 * Ob HTTP-Anfragen (redigiert) geloggt werden. Die App stellt den Wert bereit (Android: `BuildConfig.DEBUG`),
 * damit dieses Modul plattformunabhängig bleibt.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class HttpDebugLogging

/** Qualifier für die nachsichtige Netzwerk-JSON-Instanz. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class NetworkJson

/**
 * Stellt den geteilten [OkHttpClient] und die JSON-Konfiguration bereit.
 * Alle Clients (Xtream, Plex, Jellyfin/Emby, Stremio, OpenSubtitles, Trakt) werden per `@Inject constructor` erzeugt.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    @NetworkJson
    fun provideJson(): Json = C0reNetworkJson.default

    @Provides
    @Singleton
    fun provideOkHttpClient(@HttpDebugLogging debug: Boolean): OkHttpClient = HttpClientFactory.create(debug = debug)
}

/** Fabrik für den App-weiten [OkHttpClient]; separat, damit die Konfiguration testbar bleibt. */
object HttpClientFactory {
    const val USER_AGENT = "C0rePlayer/1.0 (Android)"

    /** Header, die in Logs niemals im Klartext erscheinen dürfen. */
    val SENSITIVE_HEADERS = listOf(
        "Authorization",
        "X-Plex-Token",
        "Api-Key",
        "trakt-api-key",
        "X-Emby-Authorization",
        "X-Emby-Token",
    )

    fun create(debug: Boolean): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            // Redirects folgt ausschliesslich SafeRedirectPolicy (HTTPS->HTTP-Schutz, Header-Stripping, Limit).
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(UserAgentInterceptor(USER_AGENT))
            .addInterceptor(SafeRedirectPolicy)
        if (debug) {
            val logging = HttpLoggingInterceptor { message ->
                HttpLoggingInterceptor.Logger.DEFAULT.log(UrlRedactor.redact(message))
            }.apply {
                level = HttpLoggingInterceptor.Level.BASIC
                SENSITIVE_HEADERS.forEach { redactHeader(it) }
            }
            builder.addInterceptor(logging)
        }
        return builder.build()
    }
}
