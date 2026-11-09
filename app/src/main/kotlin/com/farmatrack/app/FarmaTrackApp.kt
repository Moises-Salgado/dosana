package com.farmatrack.app

import android.app.Application
import kotlinx.coroutines.launch

class FarmaTrackApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannels()
        container.appScope.launch { container.reminders.reconcile() }
        container.appScope.launch { container.settings.removeLegacyAssistantData() }
    }
}
