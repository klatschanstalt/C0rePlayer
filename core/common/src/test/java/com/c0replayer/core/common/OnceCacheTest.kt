package com.c0replayer.core.common

import com.google.common.truth.Truth.assertThat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Test

class OnceCacheTest {
    @Test
    fun loaderRunsOnlyOnceAcrossThreads() {
        val calls = AtomicInteger()
        val cache = OnceCache { calls.incrementAndGet(); "x" }
        assertThat(cache.isLoaded).isFalse()
        val pool = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        val futures = (1..16).map { pool.submit<String> { start.await(); cache.get() } }
        start.countDown()
        futures.forEach { assertThat(it.get()).isEqualTo("x") }
        pool.shutdown()
        assertThat(calls.get()).isEqualTo(1)
        assertThat(cache.isLoaded).isTrue()
    }
}
