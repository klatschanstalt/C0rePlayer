package com.c0replayer.mobile.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TopLevelDestinationTest {
    @Test
    fun bar_hasFiveTargetsWithoutSearch() {
        assertThat(TopLevelDestination.entries.map { it.name })
            .containsExactly("HOME", "LIVE", "MOVIES", "SERIES", "SETTINGS").inOrder()
    }

    @Test
    fun moviesAndSeries_areSeparateRoutesWithFixedKind() {
        assertThat(TopLevelDestination.MOVIES.route).isEqualTo(MoviesRoute("MOVIE"))
        assertThat(TopLevelDestination.SERIES.route).isEqualTo(SeriesRoute("SERIES"))
        assertThat(TopLevelDestination.MOVIES.labelRes).isNotEqualTo(TopLevelDestination.SERIES.labelRes)
    }
}
