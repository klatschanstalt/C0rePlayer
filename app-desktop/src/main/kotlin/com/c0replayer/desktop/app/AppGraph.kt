package com.c0replayer.desktop.app

import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.data.source.SourceSecrets
import com.c0replayer.core.data.trakt.TraktRepository
import com.c0replayer.core.data.trakt.TraktScrobbler
import com.c0replayer.core.data.sync.EpgImporter
import com.c0replayer.core.data.sync.FileLocalContentOpener
import com.c0replayer.core.data.sync.HttpStreams
import com.c0replayer.core.data.sync.PlaylistImporter
import com.c0replayer.core.data.sync.SourceConnectionTester
import com.c0replayer.core.data.sync.SourceContentResolver
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.data.sync.SourceSyncRepository
import com.c0replayer.core.data.sync.StreamUrlResolver
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.repository.ActiveProfileIdSource
import com.c0replayer.core.database.repository.ActiveSourceIdSource
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.ReminderRepository
import com.c0replayer.core.database.repository.SearchRepository
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.datastore.DesktopBootClock
import com.c0replayer.core.datastore.DesktopDataStores
import com.c0replayer.core.datastore.ParentalControl
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.datastore.crypto.PinHasher
import com.c0replayer.core.model.WidgetUpdater
import com.c0replayer.core.network.di.HttpClientFactory
import com.c0replayer.core.network.json.C0reNetworkJson
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.plex.PlexClient
import com.c0replayer.core.network.stremio.StremioClient
import com.c0replayer.core.network.trakt.TraktClient
import com.c0replayer.core.network.xtream.XtreamClient
import com.c0replayer.core.parsers.m3u.M3uParser
import com.c0replayer.core.parsers.xmltv.SportEventClassifier
import com.c0replayer.core.parsers.xmltv.XmltvParser
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/**
 * Manueller Composition Root der Desktop-App (auf Android übernimmt das Hilt). Alle Klassen stammen unverändert
 * aus den gemeinsamen Modulen; nur Plattformteile (Datenbank-Builder, DataStores, Dateizugriff) sind Desktop-eigen.
 */
class AppGraph(val dataDir: File = AppDirs.data) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val clock: Clock = Clock.System
    val database: C0reDatabase = C0reDatabase.open(File(dataDir, C0reDatabase.NAME))
    private val stores = DesktopDataStores(dataDir)

    val secureStorage = SecureStorage(stores.secure)
    val preferences = UserPreferencesRepository(stores.preferences)
    val parentalControl = ParentalControl(stores.secure, PinHasher(), clock, DesktopBootClock)

    /** Sitzungsweit per PIN entsperrt: gesperrte Kategorien bleiben trotz „Ausblenden“ sichtbar (nur im Speicher, nie persistiert). */
    val lockedCategoriesUnlocked = MutableStateFlow(false)

    val okHttp = HttpClientFactory.create(debug = false)
    private val json = C0reNetworkJson.default
    private val io = Dispatchers.IO
    private val xtream = XtreamClient(okHttp, json, io)
    private val plex = PlexClient(okHttp, json, io)
    private val mediaBrowser = MediaBrowserClient(okHttp, json, io)
    private val stremio = StremioClient(okHttp, json, io)
    private val http = HttpStreams(okHttp)

    val sources = SourceRepository(database.sourceDao())
    val sourceSecrets = SourceSecrets(sources, secureStorage)
    private val sessions = SourceSessions(secureStorage, mediaBrowser)

    val profiles = ProfileRepository(database.profileDao(), database.favoriteDao(), preferences, parentalControl, WidgetUpdater.None)
    private val activeProfile = object : ActiveProfileIdSource {
        override val activeProfileId: Flow<Long> = preferences.activeProfileId
    }

    /** Desktop zeigt immer alle Quellen gemeinsam (keine Quellenauswahl wie auf Android). */
    private val allSources = object : ActiveSourceIdSource {
        override val activeSourceId: Flow<Long?> = flowOf(null)
        override val currentSourceId: Long? = null
    }

    val live = LiveRepository(
        database.categoryDao(), database.channelDao(), database.epgDao(), database.favoriteDao(),
        activeProfile, allSources, WidgetUpdater.None,
    )
    val vod = VodRepository(database.vodDao(), database.watchProgressDao(), allSources)
    val reminders = ReminderRepository(database.reminderDao())
    val search = SearchRepository(database.searchDao(), allSources)

    val sync = SourceSyncRepository(
        localContent = FileLocalContentOpener,
        database = database,
        sources = sources,
        preferences = preferences,
        secureStorage = secureStorage,
        sessions = sessions,
        http = http,
        playlistImporter = PlaylistImporter(database, M3uParser()),
        epgImporter = EpgImporter(database, XmltvParser(), SportEventClassifier()),
        xtream = xtream,
        plex = plex,
        mediaBrowser = mediaBrowser,
        stremio = stremio,
        clock = clock,
    )
    private val traktClient = TraktClient(okHttp, json, io, clock, TraktClient.DEFAULT_BASE_URL)

    /** Trakt-Anmeldung (Geraete-Code) und Scrobbling; Client-ID/Secret stammen vom Nutzer (BYOC). */
    val trakt = TraktRepository(secureStorage, traktClient, clock)
    val traktScrobbler = TraktScrobbler(secureStorage, traktClient, database.vodDao(), clock)

    val connectionTester = SourceConnectionTester(xtream, plex, mediaBrowser, stremio, http)
    val contentResolver = SourceContentResolver(
        sources, database.vodDao(), sessions, xtream, plex, mediaBrowser, stremio,
        StreamUrlResolver(sources, secureStorage, sessions), secureStorage, preferences,
    )

    fun close() {
        database.close()
    }
}
