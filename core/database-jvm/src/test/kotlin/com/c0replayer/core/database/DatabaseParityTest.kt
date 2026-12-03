package com.c0replayer.core.database

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * Die Desktop-Datenbank muss dieselben Entitäten, dieselbe Version und dieselben DAOs haben wie die
 * Android-Datenbank. `@Database` ist nicht zur Laufzeit sichtbar, daher Vergleich der beiden Quelltexte.
 */
class DatabaseParityTest {
    private fun source(path: String): String = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, path) }
        .first { it.isFile }
        .readText()

    private val android = source("core/database/src/main/java/com/c0replayer/core/database/C0reDatabase.kt")
    private val desktop = source("core/database-jvm/src/main/kotlin/com/c0replayer/core/database/C0reDatabaseJvm.kt")

    private fun version(src: String) = Regex("""version\s*=\s*(\d+)""").find(src)!!.groupValues[1].toInt()
    private fun entities(src: String) = Regex("""(\w+)::class""")
        .findAll(src.substringAfter("entities = [").substringBefore("]")).map { it.groupValues[1] }.toSet()
    private fun daos(src: String) = Regex("""abstract fun (\w+)\(\): (\w+)""").findAll(src)
        .map { it.groupValues[1] to it.groupValues[2] }.toSet()

    @Test
    fun versionMatchesAndroid() {
        assertThat(version(desktop)).isEqualTo(version(android))
    }

    @Test
    fun entitiesMatchAndroid() {
        assertThat(entities(desktop)).isNotEmpty()
        assertThat(entities(desktop)).isEqualTo(entities(android))
    }

    @Test
    fun daosMatchAndroid() {
        assertThat(daos(desktop)).isNotEmpty()
        assertThat(daos(desktop)).isEqualTo(daos(android))
    }
}
