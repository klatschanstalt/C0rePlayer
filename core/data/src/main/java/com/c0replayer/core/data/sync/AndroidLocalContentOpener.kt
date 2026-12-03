package com.c0replayer.core.data.sync

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InputStream
import javax.inject.Inject

/** Android: liest über den ContentResolver (SAF-URIs, auf die die App eine dauerhafte Berechtigung hat). */
class AndroidLocalContentOpener @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocalContentOpener {
    override fun open(url: String): InputStream? =
        runCatching { context.contentResolver.openInputStream(Uri.parse(url)) }.getOrNull()
}
