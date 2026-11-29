package com.c0replayer.core.common.crash

import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Speichert den letzten Absturz- bzw. Fehlerbericht lokal in `filesDir/crash/`. Es gibt keinen Upload:
 * Der Benutzer entscheidet selbst, ob er den Bericht kopiert oder teilt.
 * Schreibzugriffe sind synchron, weil sie auch aus dem Uncaught-Exception-Handler kommen.
 */
@Singleton
class CrashReportStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val file: File get() = File(context.filesDir, "crash/last-report.txt")

    fun record(throwable: Throwable, fatal: Boolean, threadName: String = Thread.currentThread().name) {
        runCatching {
            val report = CrashReportFormatter.format(throwable, threadName, environment(), System.currentTimeMillis(), fatal)
            file.parentFile?.mkdirs()
            file.writeText(report)
        }
    }

    fun read(): String? = runCatching { file.takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() } }.getOrNull()

    fun clear() {
        runCatching { file.delete() }
    }

    private fun environment(): CrashEnvironment {
        val version = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "${info.versionName} (${info.longVersionCode}) ${context.packageName}"
        }.getOrDefault(context.packageName)
        return CrashEnvironment(
            appVersion = version,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
        )
    }
}
