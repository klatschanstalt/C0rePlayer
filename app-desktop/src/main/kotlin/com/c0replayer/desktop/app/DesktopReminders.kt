package com.c0replayer.desktop.app

import com.c0replayer.core.model.Reminder
import java.awt.SystemTray
import java.awt.TrayIcon
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Reine Zeitpunkt-Regeln der Sendungs-Erinnerungen (JVM-testbar; gleiche Semantik wie `ReminderScheduler` auf Android). */
object ReminderPolicy {
    /** Zeitpunkt der Benachrichtigung: Sendungsbeginn minus Vorlaufzeit. */
    fun triggerAtMs(startMs: Long, leadMinutes: Int): Long = startMs - TimeUnit.MINUTES.toMillis(leadMinutes.coerceAtLeast(0).toLong())

    /**
     * Fällige Erinnerungen: Vorlaufzeit erreicht, Sendung höchstens [GRACE_MS] vor „jetzt“ begonnen und noch nicht
     * gemeldet. Deutlich verspätete Erinnerungen (App war aus) werden nicht mehr gemeldet.
     */
    fun due(reminders: List<Reminder>, nowMs: Long, leadMinutes: Int, alreadyFired: Set<Long>): List<Reminder> =
        reminders.filter {
            it.programId !in alreadyFired && nowMs >= triggerAtMs(it.startMs, leadMinutes) && nowMs <= it.startMs + GRACE_MS
        }

    const val GRACE_MS = 5 * 60_000L
}

/**
 * Desktop-Konsument der Sendungs-Erinnerungen: dieselben Datensätze (Room-Tabelle `reminders`) wie auf Android,
 * Benachrichtigung über das System-Tray ([TrayIcon.displayMessage]). Ohne System-Tray-Unterstützung wird
 * [fallback] ausgelöst (In-App-Hinweis). Ein Klick auf die Benachrichtigung bzw. den Hinweis öffnet den Sender
 * ([openChannel]).
 */
class DesktopReminders(private val graph: AppGraph, private val pollMs: Long = 20_000L) {
    private val fired = HashSet<Long>()

    /** Erinnerungen, die nur als In-App-Hinweis angezeigt werden können (kein System-Tray). */
    val fallback: SharedFlow<Reminder> get() = fallbackFlow
    private val fallbackFlow = MutableSharedFlow<Reminder>(extraBufferCapacity = 16)

    /** Kanal-IDs, deren Benachrichtigung angeklickt wurde. */
    val openChannel: SharedFlow<Long> get() = openFlow
    private val openFlow = MutableSharedFlow<Long>(extraBufferCapacity = 4)

    private var tray: TrayIcon? = null

    fun start(scope: CoroutineScope) {
        scope.launch {
            while (isActive) {
                runCatching { tick() }
                delay(pollMs)
            }
        }
    }

    internal suspend fun tick() {
        val prefs = graph.preferences.preferences.first()
        val now = graph.clock.nowMs()
        graph.reminders.prune(now - ReminderPolicy.GRACE_MS)
        if (!prefs.remindersEnabled) return
        val upcoming = graph.reminders.upcoming(now - ReminderPolicy.GRACE_MS).first()
        for (r in ReminderPolicy.due(upcoming, now, prefs.reminderLeadMinutes, fired)) {
            fired += r.programId
            notify(r)
        }
    }

    private fun notify(reminder: Reminder) {
        if (!showInTray(reminder)) fallbackFlow.tryEmit(reminder)
    }

    private fun showInTray(reminder: Reminder): Boolean = runCatching {
        if (!SystemTray.isSupported()) return false
        val systemTray = SystemTray.getSystemTray()
        val icon = tray ?: run {
            val image = DesktopReminders::class.java.getResourceAsStream("/c0replayer.png")?.use { ImageIO.read(it) } ?: return false
            TrayIcon(image, "C0rePlayer").apply {
                isImageAutoSize = true
                systemTray.add(this)
                tray = this
            }
        }
        icon.actionListeners.forEach(icon::removeActionListener)
        icon.addActionListener { openFlow.tryEmit(reminder.channelId) }
        icon.displayMessage(reminder.title, reminder.channelName, TrayIcon.MessageType.INFO)
        true
    }.getOrDefault(false)

    fun close() {
        tray?.let { runCatching { SystemTray.getSystemTray().remove(it) } }
        tray = null
    }
}
