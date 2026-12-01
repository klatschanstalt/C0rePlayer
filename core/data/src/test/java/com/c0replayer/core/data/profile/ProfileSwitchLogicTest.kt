package com.c0replayer.core.data.profile

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProfileSwitchLogicTest {
    @Test
    fun pinResults_openPrompt() {
        assertThat(ProfileSwitchLogic.promptFor(7, ProfileResult.PinRequired)).isEqualTo(ProfilePinPrompt(7, ProfileResult.PinRequired))
        assertThat(ProfileSwitchLogic.promptFor(7, ProfileResult.WrongPin(2))?.result).isEqualTo(ProfileResult.WrongPin(2))
        assertThat(ProfileSwitchLogic.promptFor(7, ProfileResult.LockedOut(5L))).isNotNull()
    }

    @Test
    fun otherResults_closePrompt() {
        assertThat(ProfileSwitchLogic.promptFor(7, ProfileResult.Done)).isNull()
        assertThat(ProfileSwitchLogic.promptFor(7, ProfileResult.NotFound)).isNull()
    }
}
