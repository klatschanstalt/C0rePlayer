package com.c0replayer.core.designsystem

import com.c0replayer.core.designsystem.component.ProfilePinIssue
import com.c0replayer.core.designsystem.component.ProfileSwitcherLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSwitcherLogicTest {
    @Test
    fun pinInput_keepsOnlyDigitsAndLimitsLength() {
        assertEquals("1234", ProfileSwitcherLogic.sanitizePin("1a2-3 4"))
        assertEquals("12345678", ProfileSwitcherLogic.sanitizePin("1234567890"))
    }

    @Test
    fun submit_needsMinLengthAndNoLockout() {
        assertFalse(ProfileSwitcherLogic.canSubmit("123", ProfilePinIssue.Required))
        assertTrue(ProfileSwitcherLogic.canSubmit("1234", ProfilePinIssue.Wrong))
        assertFalse(ProfileSwitcherLogic.canSubmit("1234", ProfilePinIssue.LockedOut))
    }
}
