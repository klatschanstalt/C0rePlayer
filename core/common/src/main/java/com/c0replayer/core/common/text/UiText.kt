package com.c0replayer.core.common.text

import android.content.res.Resources

/**
 * Sprachneutraler UI-Text für ViewModels: statt fertiger Sätze werden String-/Plural-Ressourcen-IDs plus
 * Format-Argumente in den UI-State gegeben und erst in der UI (bzw. im Worker) mit den aktuellen [Resources]
 * aufgelöst. So hält kein ViewModel einen Context und ein Sprachwechsel wirkt ohne Neuladen.
 *
 * Argumente dürfen selbst [UiText] sein; sie werden vor dem Formatieren rekursiv aufgelöst.
 */
sealed interface UiText {
    /** String-Ressource [id] (z. B. `R.string.x`) mit optionalen Format-Argumenten. */
    data class Res(val id: Int, val args: List<Any> = emptyList()) : UiText

    /** Plural-Ressource [id] für [count]; ohne explizite [args] wird [count] als einziges Argument genutzt. */
    data class Plural(val id: Int, val count: Int, val args: List<Any> = listOf(count)) : UiText

    /** Bereits fertiger Text aus Daten (Sendername, Fehlermeldung einer Quelle …) – wird nicht übersetzt. */
    data class Raw(val value: String) : UiText

    fun resolve(resources: Resources): String = when (this) {
        is Raw -> value
        is Res -> if (args.isEmpty()) resources.getString(id) else resources.getString(id, *resolveArgs(args, resources))
        is Plural -> resources.getQuantityString(id, count, *resolveArgs(args, resources))
    }

    companion object {
        /** Kurzform: `UiText.of(R.string.x, name, count)`. */
        fun of(id: Int, vararg args: Any): UiText = Res(id, args.toList())

        private fun resolveArgs(args: List<Any>, resources: Resources): Array<Any> =
            args.map { if (it is UiText) it.resolve(resources) else it }.toTypedArray()
    }
}
