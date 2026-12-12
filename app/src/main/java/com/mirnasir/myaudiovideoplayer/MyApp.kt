package com.mirnasir.myaudiovideoplayer

import android.app.Application
import androidx.media3.common.util.UnstableApi
import com.mirnasir.myaudiovideoplayer.data.SettingsRepository
import com.mirnasir.myaudiovideoplayer.logging.AppLogger
import com.mirnasir.myaudiovideoplayer.player.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class MyApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var settingsRepo: SettingsRepository
        private set

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)
        settingsRepo = SettingsRepository(this)

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            AppLogger.e("Crash", "Unexpected exception on thread ${thread.name}", throwable)
            Thread.sleep(150) // give the logger a moment to write
            previous?.uncaughtException(thread, throwable)
        }

        PlayerController.init(this)
        appScope.launch {
            val settings = settingsRepo.settings.first()
            AppLogger.setEnabled(settings.loggingEnabled)
            AppLogger.i("Lifecycle", "Application started, version ${BuildConfig.VERSION_NAME}")
            PlayerController.setSeekInterval(settings.seekIntervalSec)
            PlayerController.player.repeatMode = settings.repeatMode
            PlayerController.loadSavedEffects(settingsRepo.effects.first())
            // Persist effect changes (debounced so slider drags do not hammer storage).
            PlayerController.effectsState.drop(1).debounce(500).collect { settingsRepo.saveEffects(it) }
        }
    }
}
