package com.c0replayer.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * Erzeugt ein Profil fuer App-Start und die Hauptnavigation (Live-TV, Filme & Serien, Suche).
 * BYOC: keine Quellen noetig - Navigation ist best effort und bricht bei Onboarding/leerem Zustand nicht ab.
 * Die Benchmark-Variante nutzt dieselbe Paket-ID wie Release (kein applicationIdSuffix).
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "com.c0replayer.mobile") {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
        for (label in listOf(
            "Live[- ]?TV",
            "Filme & Serien|Movies & Series",
            "Suche|Search",
            "Start|Home",
        )) {
            val tab = device.wait(Until.findObject(By.text(Pattern.compile(label))), 2_000)
            if (tab != null) {
                tab.click()
                device.waitForIdle()
            }
        }
    }
}
