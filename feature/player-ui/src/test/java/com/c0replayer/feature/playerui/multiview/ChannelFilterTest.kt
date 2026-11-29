package com.c0replayer.feature.playerui.multiview

import com.c0replayer.core.model.Channel
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChannelFilterTest {
    private fun channel(id: Long, name: String, number: Int? = null) =
        Channel(id = id, sourceId = 1, remoteId = "$id", name = name, number = number, streamUrl = "stream-$id")

    private val all = listOf(channel(1, "Sport Eins", 5), channel(2, "Nachrichten", 12), channel(3, "Kino Sport", 50))

    @Test
    fun `leere Suche liefert alle Sender`() {
        assertThat(MultiViewViewModel.filterChannels(all, "  ")).isEqualTo(all)
    }

    @Test
    fun `Suche findet Namen ohne Beachtung der Gross-Kleinschreibung und Kanalnummern`() {
        assertThat(MultiViewViewModel.filterChannels(all, "sport").map { it.id }).containsExactly(1L, 3L)
        assertThat(MultiViewViewModel.filterChannels(all, "12").map { it.id }).containsExactly(2L)
    }
}
