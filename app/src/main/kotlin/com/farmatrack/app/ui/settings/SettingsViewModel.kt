package com.farmatrack.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.farmatrack.app.AppContainer
import com.farmatrack.app.data.SampleData
import com.farmatrack.app.data.prefs.AppSettings
import com.farmatrack.app.data.prefs.ThemeMode
import com.farmatrack.app.domain.PatientProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val settings = container.settings

    val state: StateFlow<AppSettings?> =
        settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun saveProfile(profile: PatientProfile) = viewModelScope.launch { settings.saveProfile(profile) }

    fun setCurrency(code: String) = viewModelScope.launch { settings.setCurrency(code) }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setThemeMode(mode) }

    fun setDynamic(enabled: Boolean) = viewModelScope.launch { settings.setDynamicColor(enabled) }

    fun testNotification() = container.notifier.showTest()

    fun canPostNotifications() = container.notifier.canPost()

    fun canScheduleExact() = container.reminders.canScheduleExact()

    fun loadSample(onDone: () -> Unit) =
        viewModelScope.launch {
            SampleData.load(container.db, container.treatment)
            container.reminders.reconcile()
            onDone()
        }

    fun deleteAll(onDone: () -> Unit) =
        viewModelScope.launch {
            container.db.medicationDao().deleteAll()
            container.db.sideEffectDao().deleteAll()
            container.reminders.reconcile()
            onDone()
        }
}
