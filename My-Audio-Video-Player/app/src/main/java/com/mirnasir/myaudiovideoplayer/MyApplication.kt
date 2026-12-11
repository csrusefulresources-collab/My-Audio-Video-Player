package com.mirnasir.myaudiovideoplayer

import android.app.Application
import com.mirnasir.myaudiovideoplayer.data.AppLogger
import com.mirnasir.myaudiovideoplayer.data.PreferencesRepository

class MyApplication : Application() {
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var appLogger: AppLogger
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        appLogger = AppLogger(this)
        appLogger.log("Application", "My Audio Video Player started by Mir Nasir")
    }
}
