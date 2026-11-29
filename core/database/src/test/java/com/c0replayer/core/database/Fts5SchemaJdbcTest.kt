package com.c0replayer.core.database

import com.c0replayer.core.database.fts.FtsSchema
import com.google.common.truth.Truth.assertThat
import java.sql.Connection
import java.sql.DriverManager
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Robolectrics SQLite enthält kein fts5-Modul (dort greift der FTS4-Fallback). Dieser Test prüft die
 * FTS5-Statements daher gegen sqlite-jdbc, das mit FTS5 kompiliert ist.
 */
class Fts5SchemaJdbcTest {
    private lateinit var conn: Connection

    @Before
    fun setUp() {
        conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st ->
            st.execute("CREATE TABLE channels (id INTEGER PRIMARY KEY, name TEXT NOT NULL, groupTitle TEXT, isFavorite INTEGER DEFAULT 0)")
            FtsSchema.statementsFor(FtsSchema.CHANNELS, FtsSchema.Mode.FTS5).forEach(st::execute)
        }
    }

    @After
    fun tearDown() = conn.close()

    private fun exec(sql: String) = conn.createStatement().use { it.execute(sql) }

    private fun search(match: String): List<String> =
        conn.prepareStatement("SELECT c.name FROM channels c JOIN channel_fts f ON f.rowid = c.id WHERE channel_fts MATCH ? ORDER BY c.name")
            .use { ps ->
                ps.setString(1, match)
                ps.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.getString(1)) } }
            }

    @Test
    fun fts5_triggersKeepIndexInSync() {
        exec("INSERT INTO channels(id, name, groupTitle) VALUES (1, 'Sky Sport Café', 'Sport'), (2, 'Das Erste', 'News')")
        assertThat(search("sky* spo*")).containsExactly("Sky Sport Café")
        assertThat(search("cafe*")).containsExactly("Sky Sport Café")

        exec("UPDATE channels SET name = 'Eurosport 1' WHERE id = 1")
        assertThat(search("sky*")).isEmpty()
        assertThat(search("euro*")).containsExactly("Eurosport 1")

        // Nicht indizierte Spalte → Update-Trigger darf nicht feuern, Index bleibt konsistent.
        exec("UPDATE channels SET isFavorite = 1 WHERE id = 1")
        assertThat(search("euro*")).containsExactly("Eurosport 1")

        exec("DELETE FROM channels WHERE id = 1")
        assertThat(search("euro*")).isEmpty()
        exec("INSERT INTO channel_fts(channel_fts) VALUES('integrity-check')")
        assertThat(search("erst*")).containsExactly("Das Erste")
    }
}
