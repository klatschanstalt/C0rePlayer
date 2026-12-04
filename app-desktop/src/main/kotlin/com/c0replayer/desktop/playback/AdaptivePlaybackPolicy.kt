package com.c0replayer.desktop.playback

import com.c0replayer.desktop.mpv.RenderMode

/**
 * Endzustand der adaptiven Kette. [diagnosis] ist redigiert (keine URLs/Tokens); [offerExternal]: die UI darf
 * "Im externen Player öffnen" anbieten.
 */
data class FallbackOffer(
    val category: FailureCategory,
    val diagnosis: String,
    val offerExternal: Boolean,
)

sealed interface PolicyDecision {
    /** Bestehender Reconnect/Watchdog uebernimmt (Netzwerk, Stillstand, Unbekannt). */
    data object Delegate : PolicyDecision

    /** Mit anderem hwdec neu laden; [switchToSoftwareRender]: Native-Modus verlassen. [step] zählt ab 1. */
    data class Retry(val hwdec: String, val switchToSoftwareRender: Boolean, val step: Int, val max: Int) : PolicyDecision

    data class GiveUp(val offer: FallbackOffer) : PolicyDecision
}

/**
 * Ursachenabhaengige, begrenzte Kette pro Stream-Start. [initialHwdec] ist der effektive mpv-Wert (nach hwdecFor).
 * Zustandsbehaftet, nicht thread-sicher (Aufruf aus der Watch-Coroutine).
 */
class AdaptivePlaybackPolicy(
    initialHwdec: String,
    private var mode: RenderMode,
    private val maxSteps: Int = DEFAULT_MAX_STEPS,
) {
    var currentHwdec: String = initialHwdec
        private set
    var steps = 0
        private set

    /** Nach Wechsel in den Software-Render-Modus aufrufen (neuer Player). */
    fun onRenderModeChanged(newMode: RenderMode) {
        mode = newMode
    }

    fun onFailure(category: FailureCategory, lastLogLine: String? = null): PolicyDecision {
        val diagnosis = category.name + (lastLogLine?.takeIf { it.isNotBlank() }?.let { ": " + it.take(MAX_DIAG) } ?: "")
        fun giveUp(external: Boolean) = PolicyDecision.GiveUp(FallbackOffer(category, diagnosis, external))
        return when (category) {
            FailureCategory.NETWORK, FailureCategory.STALL, FailureCategory.UNKNOWN -> PolicyDecision.Delegate
            FailureCategory.HTTP_AUTH, FailureCategory.NOT_FOUND -> giveUp(false)
            FailureCategory.UNSUPPORTED_FORMAT -> giveUp(true)
            FailureCategory.DECODER_HW -> {
                val next = nextHwdec(currentHwdec)
                if (next == null || steps >= maxSteps) giveUp(true) else retry(next, false)
            }
            FailureCategory.RENDERER -> when {
                steps >= maxSteps -> giveUp(true)
                mode == RenderMode.Native -> retry("no", true)
                currentHwdec != "no" -> retry("no", false)
                else -> giveUp(true)
            }
        }
    }

    private fun retry(hwdec: String, software: Boolean): PolicyDecision.Retry {
        steps++
        currentHwdec = hwdec
        if (software) mode = RenderMode.Software
        return PolicyDecision.Retry(hwdec, software, steps, maxSteps)
    }

    companion object {
        const val DEFAULT_MAX_STEPS = 3
        private const val MAX_DIAG = 200

        /** auto-safe -> auto-copy-safe -> no; `null`, wenn keine Alternative mehr existiert. */
        fun nextHwdec(current: String): String? = when {
            current == "no" -> null
            current.startsWith("auto-copy") || current.endsWith("-copy") || current.contains("-copy-") -> "no"
            else -> "auto-copy-safe"
        }
    }
}
