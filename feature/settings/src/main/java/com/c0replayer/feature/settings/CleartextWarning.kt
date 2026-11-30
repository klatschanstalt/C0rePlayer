package com.c0replayer.feature.settings

/** Erkennt unverschluesselte http://-Adressen (SEC-01), fuer die ein Warnhinweis angezeigt wird. */
object CleartextWarning {
    fun isCleartext(url: String): Boolean = url.trim().startsWith("http://", ignoreCase = true)
}
