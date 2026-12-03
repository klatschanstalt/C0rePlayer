package com.c0replayer.core.data.storage

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

class AndroidAppFilesDir @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppFilesDir {
    override fun get(): File = context.filesDir
}
