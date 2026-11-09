package com.dosana.app

import android.app.Application
import kotlinx.coroutines.launch

class DosanaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannels()
        container.appScope.launch {
            container.profiles.ensureReady()
            container.reminders.reconcile()
        }
        container.appScope.launch { container.settings.removeLegacyAssistantData() }
        container.pro.start()
    }
}
