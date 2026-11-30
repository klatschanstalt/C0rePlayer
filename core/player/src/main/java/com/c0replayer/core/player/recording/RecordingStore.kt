package com.c0replayer.core.player.recording

import android.content.Context
import android.os.Environment
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.common.time.Clock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Aufnahmen im app-eigenen Medienordner (`Android/data/<paket>/files/Movies/recordings`, ohne Speicher-
 * berechtigung; wird bei Deinstallation entfernt). Je Aufnahme eine Mediendatei und eine JSON-Datei.
 */
@Singleton
class RecordingStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
    @Dispatcher(C0reDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val mutex = Mutex()
    private val _recordings = MutableStateFlow<List<Recording>>(emptyList())

    /** Alle Aufnahmen, neueste zuerst. Wird nach jeder Änderung und bei [refresh] aktualisiert. */
    val recordings: StateFlow<List<Recording>> = _recordings.asStateFlow()

    val directory: File by lazy {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        File(base, "recordings").apply { mkdirs() }
    }

    fun mediaFile(recording: Recording): File = File(directory, recording.fileName)

    /**
     * Liest alle Aufnahmen neu ein. Einträge im Status „läuft“, die zu keiner aktiven Aufnahme gehören
     * (App wurde beendet), werden abgeschlossen – das bis dahin Aufgenommene bleibt abspielbar.
     */
    suspend fun refresh(activeIds: Set<String> = emptySet()) = mutex.withLock {
        withContext(ioDispatcher) {
            val loaded = directory.listFiles { file -> file.extension == "json" }.orEmpty().mapNotNull { file ->
                val recording = Recording.fromJson(file.readText()) ?: return@mapNotNull null
                if (recording.status == RecordingStatus.RECORDING && recording.id !in activeIds) {
                    val size = mediaFile(recording).length()
                    recording.copy(
                        status = if (size > 0) RecordingStatus.COMPLETED else RecordingStatus.FAILED,
                        sizeBytes = size,
                        endedAt = recording.endedAt ?: file.lastModified(),
                    ).also { write(it) }
                } else {
                    recording
                }
            }
            _recordings.value = loaded.sortedByDescending { it.startedAt }
        }
    }

    suspend fun create(request: RecordingRequest): Recording {
        val id = "${clock.nowMs()}-${UUID.randomUUID().toString().take(8)}"
        val recording = Recording(
            id = id,
            title = request.title,
            channelId = request.channelId,
            startedAt = clock.nowMs(),
            fileName = "$id.part",
            plannedEndAt = request.endAtMs,
        )
        save(recording)
        return recording
    }

    /** Schließt eine Aufnahme ab und benennt die Datei passend zum erkannten Container um. */
    suspend fun finish(recording: Recording, status: RecordingStatus, container: RecordedContainer, error: String? = null): Recording {
        val finished = withContext(ioDispatcher) {
            val part = mediaFile(recording)
            val size = part.length()
            if (status == RecordingStatus.PROTECTED || size == 0L) part.delete()
            val finalName = if (size > 0 && status != RecordingStatus.PROTECTED) "${recording.id}.${container.extension}" else recording.fileName
            if (finalName != recording.fileName) part.renameTo(File(directory, finalName))
            recording.copy(
                status = if (status == RecordingStatus.COMPLETED && size == 0L) RecordingStatus.FAILED else status,
                fileName = finalName,
                sizeBytes = if (status == RecordingStatus.PROTECTED) 0 else size,
                endedAt = clock.nowMs(),
                error = error,
            )
        }
        save(finished)
        return finished
    }

    /** Aktualisiert nur die Größe (Fortschritt) im Speicher; die JSON-Datei wird beim Abschluss geschrieben. */
    fun reportProgress(id: String, sizeBytes: Long) {
        _recordings.value = _recordings.value.map { if (it.id == id) it.copy(sizeBytes = sizeBytes) else it }
    }

    suspend fun get(id: String): Recording? =
        _recordings.value.firstOrNull { it.id == id } ?: withContext(ioDispatcher) {
            File(directory, "$id.json").takeIf { it.exists() }?.readText()?.let(Recording::fromJson)
        }

    suspend fun delete(id: String) = mutex.withLock {
        withContext(ioDispatcher) {
            val recording = File(directory, "$id.json").takeIf { it.exists() }?.readText()?.let(Recording::fromJson)
            recording?.let { mediaFile(it).delete() }
            File(directory, "$id.json").delete()
            _recordings.value = _recordings.value.filterNot { it.id == id }
        }
    }

    private suspend fun save(recording: Recording) = mutex.withLock {
        withContext(ioDispatcher) { write(recording) }
        _recordings.value = (_recordings.value.filterNot { it.id == recording.id } + recording).sortedByDescending { it.startedAt }
    }

    private fun write(recording: Recording) {
        val target = File(directory, "${recording.id}.json")
        val temp = File(directory, "${recording.id}.json.tmp")
        temp.writeText(recording.toJson())
        if (!temp.renameTo(target)) {
            target.delete()
            temp.renameTo(target)
        }
    }
}
