package com.c0replayer.core.data

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.data.sync.StreamUrlResolver
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StreamUrlResolverTest {
    private fun resolve(placeholder: String, source: SourceConfig, password: String?, token: String?): AppResult<String> =
        StreamUrlResolver.build(SourceUrls.parse(placeholder)!!, source, password, token)

    private fun source(id: Long, type: SourceType, url: String, username: String? = null) =
        SourceConfig(id = id, name = "S", type = type, url = url, username = username)

    @Test
    fun xtream_liveMovieSeries() {
        val src = source(1, SourceType.XTREAM, "http://panel.example.invalid:8080/", "user")
        assertThat((resolve("c0re://source/1/live/101.ts", src, "pass", null) as AppResult.Success).data)
            .isEqualTo("http://panel.example.invalid:8080/live/user/pass/101.ts")
        assertThat((resolve("c0re://source/1/movie/55.mkv", src, "pass", null) as AppResult.Success).data)
            .isEqualTo("http://panel.example.invalid:8080/movie/user/pass/55.mkv")
        assertThat((resolve("c0re://source/1/series/802.mp4", src, "pass", null) as AppResult.Success).data)
            .isEqualTo("http://panel.example.invalid:8080/series/user/pass/802.mp4")
    }

    @Test
    fun plex_addsTokenToPath() {
        val src = source(2, SourceType.PLEX, "http://plex.example.invalid:32400")
        val url = (resolve("c0re://source/2/path/library/parts/5/1/file.mkv", src, null, "plex-token") as AppResult.Success).data
        assertThat(url).isEqualTo("http://plex.example.invalid:32400/library/parts/5/1/file.mkv?X-Plex-Token=plex-token")
    }

    @Test
    fun jellyfinAndEmby_addApiKeyAfterExistingQuery() {
        for (type in listOf(SourceType.JELLYFIN, SourceType.EMBY)) {
            val src = source(3, type, "https://jf.example.invalid")
            val url = (resolve("c0re://source/3/path/Videos/m1/stream?static=true", src, null, "jf-token") as AppResult.Success).data
            assertThat(url).isEqualTo("https://jf.example.invalid/Videos/m1/stream?static=true&api_key=jf-token")
        }
    }

    @Test
    fun missingCredentials_yieldClearError() {
        val xt = source(1, SourceType.XTREAM, "http://panel.example.invalid", "user")
        val noPass = resolve("c0re://source/1/live/1.ts", xt, null, null) as AppResult.Error
        assertThat(noPass.error).isInstanceOf(AppError.Unauthorized::class.java)
        val noUser = resolve("c0re://source/1/live/1.ts", source(1, SourceType.XTREAM, "http://p.example.invalid"), "pass", null) as AppResult.Error
        assertThat(noUser.error).isInstanceOf(AppError.Unauthorized::class.java)
        val noToken = resolve("c0re://source/2/path/library/x", source(2, SourceType.PLEX, "http://plex.example.invalid"), null, null) as AppResult.Error
        assertThat(noToken.error).isInstanceOf(AppError.Unauthorized::class.java)
        // Fehlermeldungen enthalten keine Zugangsdaten
        assertThat(noPass.error.message).doesNotContain("user")
    }

    @Test
    fun mismatchedAndUnknownKinds_areRejected() {
        val plex = source(2, SourceType.PLEX, "http://plex.example.invalid")
        assertThat(resolve("c0re://source/2/live/1.ts", plex, "pass", "t")).isInstanceOf(AppResult.Error::class.java)
        assertThat(resolve("c0re://source/2/bogus/1", plex, "pass", "t")).isInstanceOf(AppResult.Error::class.java)
    }
}
