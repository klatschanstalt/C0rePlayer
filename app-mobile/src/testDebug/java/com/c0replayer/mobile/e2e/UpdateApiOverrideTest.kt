package com.c0replayer.mobile.e2e

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdateApiOverrideTest {
    @Test fun akzeptiertNurLokaleZiele() {
        assertThat(UpdateApiOverride.resolve("http://127.0.0.1:8123")).isEqualTo("http://127.0.0.1:8123")
        assertThat(UpdateApiOverride.resolve(" http://localhost:9/ ")).isEqualTo("http://localhost:9")
        assertThat(UpdateApiOverride.resolve("https://api.github.com")).isNull()
        assertThat(UpdateApiOverride.resolve("http://10.0.0.5:80")).isNull()
        assertThat(UpdateApiOverride.resolve("http://127.0.0.1.example.org")).isNull()
        assertThat(UpdateApiOverride.resolve("")).isNull()
        assertThat(UpdateApiOverride.resolve(null)).isNull()
        assertThat(UpdateApiOverride.resolve("kein url")).isNull()
    }
}
