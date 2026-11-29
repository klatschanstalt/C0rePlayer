package com.c0replayer.core.common.crash

/**
 * Hängt sich vor den bisherigen Uncaught-Exception-Handler: Bericht speichern, dann wie gewohnt weiterreichen
 * (die App stürzt also weiterhin ab, hinterlässt aber einen lesbaren Bericht).
 */
object CrashReporter {
    @Volatile
    private var installed = false

    fun install(store: CrashReportStore) {
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            store.record(throwable, fatal = true, threadName = thread.name)
            previous?.uncaughtException(thread, throwable)
        }
    }
}
