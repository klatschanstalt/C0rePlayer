package com.c0replayer.core.common.dispatchers

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class Dispatcher(val dispatcher: C0reDispatchers)

enum class C0reDispatchers { Default, IO, Main }

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
