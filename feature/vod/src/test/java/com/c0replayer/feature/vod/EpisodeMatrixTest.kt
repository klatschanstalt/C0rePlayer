package com.c0replayer.feature.vod

import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.WatchProgress
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EpisodeMatrixTest {

    private fun episode(id: Long, season: Int, number: Int) = Episode(
        id = id,
        seriesId = 1,
        sourceId = 1,
        remoteId = "r$id",
        season = season,
        episode = number,
        title = "Episode $number",
        streamUrl = "content://episode/$id",
    )

    private fun progress(episode: Episode, fraction: Float, updatedAt: Long): Pair<String, WatchProgress> {
        val key = WatchProgress.keyFor(ProgressType.EPISODE, episode.id)
        return key to WatchProgress(
            contentKey = key,
            type = ProgressType.EPISODE,
            itemId = episode.id,
            title = episode.title,
            streamUrl = episode.streamUrl,
            positionMs = (fraction * 1_000_000).toLong(),
            durationMs = 1_000_000,
            updatedAt = updatedAt,
        )
    }

    private val s1e1 = episode(11, 1, 1)
    private val s1e2 = episode(12, 1, 2)
    private val s2e1 = episode(21, 2, 1)
    private val s2e2 = episode(22, 2, 2)
    private val special = episode(1, 0, 1)
    private val unordered = listOf(s2e2, special, s1e2, s2e1, s1e1)

    @Test
    fun `group sorts seasons ascending with specials last and episodes by number`() {
        val groups = EpisodeMatrix.group(unordered)

        assertThat(groups.map { it.season }).containsExactly(1, 2, 0).inOrder()
        assertThat(groups[0].episodes).containsExactly(s1e1, s1e2).inOrder()
        assertThat(groups[1].episodes).containsExactly(s2e1, s2e2).inOrder()
    }

    @Test
    fun `group of empty list is empty`() {
        assertThat(EpisodeMatrix.group(emptyList())).isEmpty()
        assertThat(EpisodeMatrix.nextUp(emptyList(), emptyMap())).isNull()
    }

    @Test
    fun `nextUp without progress is first regular episode`() {
        assertThat(EpisodeMatrix.nextUp(unordered, emptyMap())).isEqualTo(s1e1)
    }

    @Test
    fun `nextUp resumes unfinished most recent episode`() {
        val progress = mapOf(progress(s1e1, 1f, 100), progress(s1e2, 0.4f, 200))

        assertThat(EpisodeMatrix.nextUp(unordered, progress)).isEqualTo(s1e2)
    }

    @Test
    fun `nextUp continues across season boundary after completed episode`() {
        val progress = mapOf(progress(s1e1, 1f, 100), progress(s1e2, 0.97f, 200))

        assertThat(EpisodeMatrix.nextUp(unordered, progress)).isEqualTo(s2e1)
    }

    @Test
    fun `nextUp uses most recently watched episode, not the furthest one`() {
        val progress = mapOf(progress(s2e1, 1f, 100), progress(s1e1, 0.98f, 300))

        assertThat(EpisodeMatrix.nextUp(unordered, progress)).isEqualTo(s1e2)
    }

    @Test
    fun `nextUp skips already completed episodes after the last watched one`() {
        val progress = mapOf(progress(s2e1, 1f, 50), progress(s1e2, 1f, 200))

        assertThat(EpisodeMatrix.nextUp(unordered, progress)).isEqualTo(s2e2)
    }

    @Test
    fun `nextUp is null when everything is completed`() {
        val progress = unordered.mapIndexed { index, ep -> progress(ep, 1f, index.toLong()) }.toMap()

        assertThat(EpisodeMatrix.nextUp(unordered, progress)).isNull()
    }

    @Test
    fun `defaultSeason prefers season of next episode`() {
        val groups = EpisodeMatrix.group(unordered)

        assertThat(EpisodeMatrix.defaultSeason(groups, s2e2)).isEqualTo(2)
        assertThat(EpisodeMatrix.defaultSeason(groups, null)).isEqualTo(1)
        assertThat(EpisodeMatrix.defaultSeason(emptyList(), null)).isNull()
    }

    @Test
    fun `code is zero padded`() {
        assertThat(EpisodeMatrix.code(1, 2)).isEqualTo("S01E02")
        assertThat(EpisodeMatrix.code(12, 105)).isEqualTo("S12E105")
    }
}
