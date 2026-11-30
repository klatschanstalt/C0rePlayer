package com.c0replayer.mobile.link

import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProgressType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DeepLinkTest {
    @Test
    fun parsesKnownTargets() {
        assertThat(DeepLinks.parse("c0replayer://channel/42")).isEqualTo(DeepLink.Channel(42))
        assertThat(DeepLinks.parse("c0replayer://vod/7")).isEqualTo(DeepLink.Vod(7))
        assertThat(DeepLinks.parse("c0replayer://livetv")).isEqualTo(DeepLink.LiveTv)
        assertThat(DeepLinks.parse("C0REPLAYER://LiveTV/")).isEqualTo(DeepLink.LiveTv)
        assertThat(DeepLinks.parse("c0replayer://search")).isEqualTo(DeepLink.Search(null))
    }

    @Test
    fun parsesSearchQuery() {
        assertThat(DeepLinks.parse("c0replayer://search?q=Tag%20schau")).isEqualTo(DeepLink.Search("Tag schau"))
        assertThat(DeepLinks.parse("c0replayer://search?q=%20")).isEqualTo(DeepLink.Search(null))
        assertThat(DeepLinks.parse("c0replayer://search?x=1&q=abc#frag")).isEqualTo(DeepLink.Search("abc"))
        assertThat(DeepLinks.parse("c0replayer://search?q=%ZZ")).isEqualTo(DeepLink.Search(null))
        val long = (DeepLinks.parse("c0replayer://search?q=" + "a".repeat(500)) as DeepLink.Search).query
        assertThat(long).hasLength(200)
    }

    @Test
    fun ignoresInvalidLinks() {
        listOf(
            null, "", "https://channel/1", "c0replayer://", "c0replayer://channel", "c0replayer://channel/",
            "c0replayer://channel/abc", "c0replayer://channel/0", "c0replayer://channel/-5", "c0replayer://channel/1/2",
            "c0replayer://vod/99999999999999999999", "c0replayer://livetv/x", "c0replayer://unknown/1",
        ).forEach { assertThat(DeepLinks.parse(it)).isNull() }
    }

    @Test
    fun buildersRoundTrip() {
        assertThat(DeepLinks.parse(DeepLinks.channelUri(5))).isEqualTo(DeepLink.Channel(5))
        assertThat(DeepLinks.parse(DeepLinks.vodUri(6))).isEqualTo(DeepLink.Vod(6))
        assertThat(DeepLinks.parse(DeepLinks.liveTvUri())).isEqualTo(DeepLink.LiveTv)
        assertThat(DeepLinks.parse(DeepLinks.searchUri())).isEqualTo(DeepLink.Search(null))
    }

    @Test
    fun channelPolicy() {
        val kids = Profile(2, "Kids", isKids = true)
        val adult = Profile(1, "Default")
        val locked = setOf(10L)
        assertThat(DeepLinkPolicy.isChannelAllowed(10, locked, pinUnlocked = true, profile = kids)).isFalse()
        assertThat(DeepLinkPolicy.isChannelAllowed(10, locked, pinUnlocked = false, profile = adult)).isFalse()
        assertThat(DeepLinkPolicy.isChannelAllowed(10, locked, pinUnlocked = true, profile = adult)).isTrue()
        assertThat(DeepLinkPolicy.isChannelAllowed(11, locked, pinUnlocked = false, profile = kids)).isTrue()
        assertThat(DeepLinkPolicy.isChannelAllowed(null, locked, pinUnlocked = false, profile = kids)).isTrue()
        assertThat(DeepLinkPolicy.isChannelListable(10, locked)).isFalse()
    }

    @Test
    fun shortcutSelection() {
        val items = listOf(
            RecentItem(ProgressType.LIVE, 1, 100),
            RecentItem(ProgressType.MOVIE, 2, 900),
            RecentItem(ProgressType.LIVE, 3, 300),
            RecentItem(ProgressType.LIVE, 1, 500),
            RecentItem(ProgressType.LIVE, 4, 200),
            RecentItem(ProgressType.LIVE, 5, 50),
            RecentItem(ProgressType.LIVE, 0, 999),
        )
        assertThat(ShortcutPlanner.recentChannelIds(items)).containsExactly(1L, 3L, 4L).inOrder()
        assertThat(ShortcutPlanner.recentChannelIds(items, 10)).containsExactly(1L, 3L, 4L, 5L).inOrder()
        assertThat(ShortcutPlanner.recentChannelIds(emptyList())).isEmpty()
        assertThat(ShortcutPlanner.dynamicLimit(4)).isEqualTo(2)
        assertThat(ShortcutPlanner.dynamicLimit(15)).isEqualTo(3)
        assertThat(ShortcutPlanner.dynamicLimit(1)).isEqualTo(0)
    }
}
