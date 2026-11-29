package com.c0replayer.feature.vod

import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.VodItem
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VodBrowserFilterTest {

    private fun category(id: Long, hidden: Boolean = false) =
        Category(id = id, sourceId = 1, remoteId = "c$id", name = "Kategorie $id", kind = ContentKind.MOVIE, isHidden = hidden)

    private fun item(id: Long, categoryId: Long?) =
        VodItem(id = id, sourceId = 1, categoryId = categoryId, remoteId = "v$id", kind = ContentKind.MOVIE, title = "Film $id")

    @Test
    fun `restricted ids combine hidden and locked categories`() {
        val all = listOf(category(1), category(2, hidden = true), category(3))

        assertThat(VodBrowserFilter.restrictedCategoryIds(all, setOf(3))).containsExactly(2L, 3L)
    }

    @Test
    fun `visible items drop restricted categories but keep uncategorized`() {
        val items = listOf(item(1, 1), item(2, 2), item(3, null), item(4, 3))

        val visible = VodBrowserFilter.visibleItems(items, setOf(2, 3))

        assertThat(visible.map { it.id }).containsExactly(1L, 3L).inOrder()
    }

    @Test
    fun `locked only applies to concrete categories`() {
        assertThat(VodBrowserFilter.isLocked(VodSelection.InCategory(5), setOf(5))).isTrue()
        assertThat(VodBrowserFilter.isLocked(VodSelection.InCategory(4), setOf(5))).isFalse()
        assertThat(VodBrowserFilter.isLocked(VodSelection.New, setOf(5))).isFalse()
    }

    @Test
    fun `sanitize falls back to new when category vanished`() {
        val visible = listOf(category(1))

        assertThat(VodBrowserFilter.sanitize(VodSelection.InCategory(1), visible)).isEqualTo(VodSelection.InCategory(1))
        assertThat(VodBrowserFilter.sanitize(VodSelection.InCategory(9), visible)).isEqualTo(VodSelection.New)
    }
}

class VodUnlockTest {
    @org.junit.Test
    fun unlockedVault_liftsAllLocks() {
        val locked = setOf(1L, 2L)
        com.google.common.truth.Truth.assertThat(VodBrowserFilter.effectiveLocked(locked, unlocked = false)).isEqualTo(locked)
        com.google.common.truth.Truth.assertThat(VodBrowserFilter.effectiveLocked(locked, unlocked = true)).isEmpty()
        com.google.common.truth.Truth.assertThat(
            VodBrowserFilter.isLocked(VodSelection.InCategory(1), VodBrowserFilter.effectiveLocked(locked, unlocked = true)),
        ).isFalse()
    }
}
