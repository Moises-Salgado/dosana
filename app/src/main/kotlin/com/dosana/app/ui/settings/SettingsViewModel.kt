package com.dosana.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.dosana.app.AppContainer
import com.dosana.app.data.BackupException
import com.dosana.app.data.SampleData
import com.dosana.app.data.db.Profile
import com.dosana.app.data.prefs.AppPalette
import com.dosana.app.data.prefs.AppSettings
import com.dosana.app.data.prefs.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val settings = container.settings

    val state: StateFlow<AppSettings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val profile: StateFlow<Profile?> = container.profiles.observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun saveProfile(profile: Profile) = viewModelScope.launch { container.profiles.update(profile) }

    fun setCurrency(code: String) = viewModelScope.launch { settings.setCurrency(code) }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setThemeMode(mode) }

    fun setPalette(palette: AppPalette) = viewModelScope.launch { settings.setPalette(palette) }

    fun setAmoled(enabled: Boolean) = viewModelScope.launch { settings.setAmoled(enabled) }

    fun setSimpleMode(enabled: Boolean) = viewModelScope.launch { settings.setSimpleMode(enabled) }

    fun setRepeat(minutes: Int, count: Int) =
        viewModelScope.launch {
            settings.setReminderRepeat(minutes, count)
            container.reminders.reconcile()
        }

    fun setFollowUp(enabled: Boolean) = viewModelScope.launch { settings.setSymptomFollowUp(enabled) }

    fun setUnits(glucoseMmol: Boolean, imperial: Boolean) = viewModelScope.launch { settings.setUnits(glucoseMmol, imperial) }

    /** Aviso de prueba con el ícono y el color del primer medicamento: así se ve (y suena) un aviso real. */
    fun testNotification() =
        viewModelScope.launch {
            val profile = container.settings.current().activeProfileId
            container.notifier.showTest(container.db.medicationDao().getActiveForProfile(profile).firstOrNull())
        }

    fun canPostNotifications() = container.notifier.canPost()

    fun canScheduleExact() = container.reminders.canScheduleExact()

    fun export(uri: Uri, password: String?, onResult: (BackupException.Reason?) -> Unit) =
        viewModelScope.launch {
            val error = runCatching { container.backup.export(uri, password) }.exceptionOrNull()
            onResult(error?.let { (it as? BackupException)?.reason ?: BackupException.Reason.IO })
        }

    fun import(uri: Uri, password: String?, onResult: (BackupException.Reason?) -> Unit) =
        viewModelScope.launch {
            val error = runCatching { container.backup.import(uri, password) }.exceptionOrNull()
            onResult(error?.let { (it as? BackupException)?.reason ?: BackupException.Reason.IO })
        }

    fun loadSample(onDone: () -> Unit) =
        viewModelScope.launch {
            SampleData.load(container.db, settings.current().activeProfileId)
            container.reminders.reconcile()
            onDone()
        }

    fun deleteAll(onDone: () -> Unit) =
        viewModelScope.launch {
            val db = container.db
            db.withTransaction {
                db.measurementDao().deleteAll()
                db.checkInDao().deleteAll()
                db.sideEffectDao().deleteAll()
                db.medicationDao().deleteAll()
                db.profileDao().deleteAll()
                db.profileDao().insert(Profile(id = 1))
            }
            settings.setActiveProfile(1)
            container.reminders.reconcile()
            onDone()
        }
}
