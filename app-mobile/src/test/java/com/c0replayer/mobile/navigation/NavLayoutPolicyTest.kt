package com.c0replayer.mobile.navigation

import android.content.res.Configuration
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NavLayoutPolicyTest {

    @Test
    fun compactWidth_usesBottomBar() {
        assertThat(NavLayoutPolicy.layoutFor(widthAtLeastMedium = false, isTelevision = false)).isEqualTo(NavLayout.BottomBar)
    }

    @Test
    fun mediumOrWiderWidth_usesRail() {
        assertThat(NavLayoutPolicy.layoutFor(widthAtLeastMedium = true, isTelevision = false)).isEqualTo(NavLayout.Rail)
    }

    @Test
    fun television_alwaysUsesRail() {
        assertThat(NavLayoutPolicy.layoutFor(widthAtLeastMedium = false, isTelevision = true)).isEqualTo(NavLayout.Rail)
        assertThat(NavLayoutPolicy.layoutFor(widthAtLeastMedium = true, isTelevision = true)).isEqualTo(NavLayout.Rail)
    }

    @Test
    fun uiModeTelevision_isDetected_independentOfNightMode() {
        val tvNight = Configuration.UI_MODE_TYPE_TELEVISION or Configuration.UI_MODE_NIGHT_YES
        assertThat(NavLayoutPolicy.isTelevision(tvNight)).isTrue()
        assertThat(NavLayoutPolicy.isTelevision(Configuration.UI_MODE_TYPE_NORMAL or Configuration.UI_MODE_NIGHT_NO)).isFalse()
        assertThat(NavLayoutPolicy.isTelevision(Configuration.UI_MODE_TYPE_CAR)).isFalse()
    }
}
