package com.c0replayer.feature.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CleartextWarningTest {
    @Test
    fun `http wird erkannt`() {
        assertThat(CleartextWarning.isCleartext("http://example.invalid/get.php")).isTrue()
        assertThat(CleartextWarning.isCleartext("  HTTP://example.invalid")).isTrue()
    }

    @Test
    fun `https und andere nicht`() {
        assertThat(CleartextWarning.isCleartext("https://example.invalid")).isFalse()
        assertThat(CleartextWarning.isCleartext("")).isFalse()
        assertThat(CleartextWarning.isCleartext("content://x/http://")).isFalse()
    }
}
