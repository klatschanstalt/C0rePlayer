package com.c0replayer.core.common

/** Thread-sicherer, einmalig berechnender Cache (Double-Checked-Locking); [loader] läuft höchstens einmal. */
class OnceCache<T : Any>(private val loader: () -> T) {
    @Volatile
    private var value: T? = null

    val isLoaded: Boolean get() = value != null

    fun get(): T = value ?: synchronized(this) { value ?: loader().also { value = it } }
}
