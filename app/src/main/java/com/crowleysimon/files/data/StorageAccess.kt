package com.crowleysimon.files.data

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.os.Environment
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface StorageAccess {
    fun hasAccess(): Boolean
    fun settingsIntent(): Intent
}

@Singleton
class AndroidStorageAccess @Inject constructor(
    @ApplicationContext private val context: Context,
) : StorageAccess {
    override fun hasAccess(): Boolean = Environment.isExternalStorageManager()

    override fun settingsIntent(): Intent {
        val appSpecific = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            "package:${context.packageName}".toUri(),
        )
        if (appSpecific.resolveActivity(context.packageManager) != null) return appSpecific
        return Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    }
}
