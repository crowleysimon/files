package com.crowleysimon.files

import android.app.Application
import com.crowleysimon.files.data.OperationCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class FilesApplication : Application() {
    @Inject lateinit var operations: OperationCoordinator

    override fun onCreate() {
        super.onCreate()
        operations.recoverAll()
    }
}
