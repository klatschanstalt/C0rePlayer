package com.c0replayer.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Erzeugt ein Profil für den App-Start (leere App, BYOC: kein Inhalt nötig). */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "com.c0replayer.mobile") {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
    }
}
