package com.c0replayer.feature.vod

import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.OfflineDownload
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class KidsProfileGuardTest {
    private val kids = Profile(id = 2, name = "Kids", isKids = true)
    private val adult = Profile(id = Profile.DEFAULT_ID, name = Profile.DEFAULT_NAME)

    private fun download(key: String) =
        OfflineDownload(id = "d-$key", contentKey = key, title = key, uri = "file://x", state = DownloadState.COMPLETED)

    @Test
    fun isBlocked_onlyForKidsInLockedCategory() {
        assertThat(ProfileFilter.isBlocked(5, setOf(5L), kids)).isTrue()
        assertThat(ProfileFilter.isBlocked(5, setOf(5L), adult)).isFalse()
        assertThat(ProfileFilter.isBlocked(6, setOf(5L), kids)).isFalse()
        assertThat(ProfileFilter.isBlocked(null, setOf(5L), kids)).isFalse()
    }

    @Test
    fun editorCategories_kidsDoNotSeeLockedOnes() {
        val cats = listOf(
            Category(id = 1, sourceId = 1, remoteId = "a", name = "A", kind = ContentKind.LIVE, isLocked = true),
            Category(id = 2, sourceId = 1, remoteId = "b", name = "B", kind = ContentKind.LIVE, isLocked = false),
        )
        assertThat(ProfileFilter.visibleCategories(cats, kids).map { it.id }).containsExactly(2L)
        assertThat(ProfileFilter.visibleCategories(cats, adult).map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun parseKey_handlesValidAndInvalid() {
        assertThat(DownloadsProfileFilter.parseKey("movie:12")).isEqualTo("movie" to 12L)
        assertThat(DownloadsProfileFilter.parseKey("nokey")).isNull()
        assertThat(DownloadsProfileFilter.parseKey("movie:abc")).isNull()
    }

    @Test
    fun downloads_filteredByHiddenCategory() = runTest {
        val list = listOf(download("movie:1"), download("movie:2"), download("episode:3"), download("weird"))
        val categories = mapOf(1L to 10L, 2L to 20L, 3L to 10L)
        val result = DownloadsProfileFilter.apply(list, setOf(10L)) { _, id -> categories[id] }
        assertThat(result.map { it.contentKey }).containsExactly("movie:2", "weird").inOrder()
        assertThat(DownloadsProfileFilter.apply(list, emptySet()) { _, _ -> 10L }).hasSize(4)
    }
}
