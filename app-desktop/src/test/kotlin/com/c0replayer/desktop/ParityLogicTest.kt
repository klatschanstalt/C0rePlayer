package com.c0replayer.desktop

import com.c0replayer.core.datastore.SyncInterval
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.Reminder
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.desktop.app.DesktopCrashLog
import com.c0replayer.desktop.app.DesktopCrashReportFormatter
import com.c0replayer.desktop.app.ReminderPolicy
import com.c0replayer.desktop.app.SyncPolicy
import com.c0replayer.desktop.ui.CleartextWarning
import com.c0replayer.desktop.ui.HomeFilter
import com.c0replayer.desktop.ui.SourceRules
import com.c0replayer.desktop.ui.qrImage
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParityLogicTest {
    private val hour = 3_600_000L

    @Test
    fun syncIntervalDrivesMaxAge() {
        assertNull(SyncPolicy.maxAgeMs(SyncInterval.OFF))
        assertEquals(6 * hour, SyncPolicy.maxAgeMs(SyncInterval.H6))
        assertEquals(12 * hour, SyncPolicy.maxAgeMs(SyncInterval.H12))
        assertEquals(24 * hour, SyncPolicy.maxAgeMs(SyncInterval.H24))
    }

    @Test
    fun syncDueOnlyWhenOlderThanInterval() {
        val now = 100 * hour
        assertTrue(SyncPolicy.isDue(null, now, 6 * hour))
        assertTrue(SyncPolicy.isDue(now - 7 * hour, now, 6 * hour))
        assertFalse(SyncPolicy.isDue(now - 5 * hour, now, 6 * hour))
        assertFalse(SyncPolicy.isDue(now - 7 * hour, now, 12 * hour))
    }

    private fun reminder(id: Long, start: Long) = Reminder(programId = id, channelId = 1, title = "T$id", channelName = "C", startMs = start)

    @Test
    fun reminderTriggersAtLeadTime() {
        assertEquals(1_000_000L - 5 * 60_000L, ReminderPolicy.triggerAtMs(1_000_000L, 5))
        assertEquals(1_000_000L, ReminderPolicy.triggerAtMs(1_000_000L, 0))
        assertEquals(1_000_000L, ReminderPolicy.triggerAtMs(1_000_000L, -3))
    }

    @Test
    fun dueRemindersRespectLeadTimeGraceAndFired() {
        val start = 10_000_000L
        val lead = 5
        val r = reminder(1, start)
        val trigger = ReminderPolicy.triggerAtMs(start, lead)
        assertTrue(ReminderPolicy.due(listOf(r), trigger - 1, lead, emptySet()).isEmpty())
        assertEquals(listOf(r), ReminderPolicy.due(listOf(r), trigger, lead, emptySet()))
        assertEquals(listOf(r), ReminderPolicy.due(listOf(r), start + ReminderPolicy.GRACE_MS, lead, emptySet()))
        assertTrue(ReminderPolicy.due(listOf(r), start + ReminderPolicy.GRACE_MS + 1, lead, emptySet()).isEmpty())
        assertTrue(ReminderPolicy.due(listOf(r), trigger, lead, setOf(1L)).isEmpty())
    }

    @Test
    fun hiddenCategoriesFollowHideLockedAndUnlock() {
        val locked = setOf(2L, 3L)
        val adult = Profile(1, "Default")
        val kids = Profile(2, "Kids", isKids = true)
        assertEquals(emptySet(), ProfileFilter.hiddenCategoryIds(locked, adult, hideLocked = false, unlocked = false))
        assertEquals(locked, ProfileFilter.hiddenCategoryIds(locked, adult, hideLocked = true, unlocked = false))
        assertEquals(emptySet(), ProfileFilter.hiddenCategoryIds(locked, adult, hideLocked = true, unlocked = true))
        assertEquals(locked, ProfileFilter.hiddenCategoryIds(locked, kids, hideLocked = false, unlocked = true))
        assertEquals(locked, ProfileFilter.hiddenCategoryIds(locked, kids, hideLocked = true, unlocked = true))
    }

    @Test
    fun homeFilterDropsHiddenCategoriesAndCompleted() {
        fun ch(id: Long, cat: Long?) = Channel(id = id, sourceId = 1, categoryId = cat, remoteId = "$id", name = "c$id", streamUrl = "u")
        assertEquals(listOf(1L), HomeFilter.channels(listOf(ch(1, 1), ch(2, 2), ch(3, null).copy(categoryId = 2)), setOf(2L)).map { it.id })
        assertEquals(3, HomeFilter.channels(listOf(ch(1, 1), ch(2, 2), ch(3, null)), emptySet()).size)
        fun wp(key: String, pos: Long, type: ProgressType = ProgressType.MOVIE) =
            WatchProgress(key, type, 1, "t", null, "u", pos, 100, 0)
        val kept = HomeFilter.resumable(listOf(wp("a", 10), wp("b", 99), wp("c", 10, ProgressType.LIVE)))
        assertEquals(listOf("a"), kept.map { it.contentKey })
    }

    @Test
    fun cleartextAndOffsetRules() {
        assertTrue(CleartextWarning.isCleartext(" HTTP://example.invalid/x"))
        assertFalse(CleartextWarning.isCleartext("https://example.invalid"))
        assertTrue(SourceRules.isOffsetInput("-"))
        assertTrue(SourceRules.isOffsetInput("-30"))
        assertFalse(SourceRules.isOffsetInput("a1"))
        assertEquals(720, SourceRules.parseOffset("9999"))
        assertEquals(-720, SourceRules.parseOffset("-9999"))
        assertEquals(0, SourceRules.parseOffset("-"))
        assertEquals(45, SourceRules.parseOffset("45"))
    }

    @Test
    fun crashReportIsRedactedAndStoredLocally() {
        val error = IllegalStateException("Fehler bei https://example.invalid/live/benutzer/geheim/123.ts?password=hunter2")
        val text = DesktopCrashReportFormatter.format(error, "main", "9.9.9", 0L, fatal = true)
        assertTrue(text.contains("Absturzbericht"))
        assertTrue(text.contains("9.9.9"))
        assertFalse(text.contains("geheim"))
        assertFalse(text.contains("hunter2"))
        val dir = Files.createTempDirectory("c0re-crash").toFile()
        try {
            val log = DesktopCrashLog(File(dir, "crash.txt"), "1.0.0") { 0L }
            assertNull(log.read())
            log.record(error, fatal = true, threadName = "t")
            assertNotNull(log.read())
            assertFalse(log.read()!!.contains("hunter2"))
            log.delete()
            assertNull(log.read())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun qrImageIsRendered() {
        // Läuft headless: toComposeImageBitmap nutzt Skia, nicht AWT-Fenster.
        assertNotNull(qrImage("c0re://test"))
    }
}
