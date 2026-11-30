package com.c0replayer.mobile.onboarding

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OnboardingDecisionTest {

    @Test
    fun firstStartWithoutSources_showsOnboarding() {
        assertThat(OnboardingDecision.decide(seen = false, sourceCount = 0)).isEqualTo(OnboardingState.Show)
    }

    @Test
    fun alreadySeen_neverShowsAgain_evenWithoutSources() {
        assertThat(OnboardingDecision.decide(seen = true, sourceCount = 0)).isEqualTo(OnboardingState.Hidden)
        assertThat(OnboardingDecision.decide(seen = true, sourceCount = null)).isEqualTo(OnboardingState.Hidden)
    }

    @Test
    fun existingUserWithSources_doesNotSeeOnboarding_andIsMarkedSilently() {
        assertThat(OnboardingDecision.decide(seen = false, sourceCount = 3)).isEqualTo(OnboardingState.Hidden)
        assertThat(OnboardingDecision.shouldMarkSeenSilently(seen = false, sourceCount = 3)).isTrue()
    }

    @Test
    fun notYetLoaded_staysLoading() {
        assertThat(OnboardingDecision.decide(seen = null, sourceCount = 0)).isEqualTo(OnboardingState.Loading)
        assertThat(OnboardingDecision.decide(seen = false, sourceCount = null)).isEqualTo(OnboardingState.Loading)
    }

    @Test
    fun silentMarking_onlyForUnseenWithSources() {
        assertThat(OnboardingDecision.shouldMarkSeenSilently(seen = false, sourceCount = 0)).isFalse()
        assertThat(OnboardingDecision.shouldMarkSeenSilently(seen = true, sourceCount = 5)).isFalse()
        assertThat(OnboardingDecision.shouldMarkSeenSilently(seen = null, sourceCount = 5)).isFalse()
        assertThat(OnboardingDecision.shouldMarkSeenSilently(seen = false, sourceCount = null)).isFalse()
    }
}
