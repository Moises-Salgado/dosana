package com.farmatrack.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.farmatrack.app.domain.MoneyFormat
import com.farmatrack.app.domain.PatientProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import java.time.LocalDate

enum class ThemeMode(val label: String) { SYSTEM("Sistema"), LIGHT("Claro"), DARK("Oscuro") }

data class AppSettings(
    val profile: PatientProfile = PatientProfile(),
    val currency: String = "CLP",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val name = stringPreferencesKey("profile_name")
        val birth = longPreferencesKey("profile_birth")
        val conditions = stringPreferencesKey("profile_conditions")
        val allergies = stringPreferencesKey("profile_allergies")
        val doctorName = stringPreferencesKey("doctor_name")
        val doctorEmail = stringPreferencesKey("doctor_email")
        val doctorPhone = stringPreferencesKey("doctor_phone")
        val currency = stringPreferencesKey("currency")
        val theme = stringPreferencesKey("theme_mode")
        val dynamic = booleanPreferencesKey("dynamic_color")
    }

    val settings: Flow<AppSettings> =
        context.dataStore.data.map { p ->
            AppSettings(
                profile =
                    PatientProfile(
                        name = p[Keys.name].orEmpty(),
                        birthDate = p[Keys.birth]?.let(LocalDate::ofEpochDay),
                        conditions = p[Keys.conditions].orEmpty(),
                        allergies = p[Keys.allergies].orEmpty(),
                        doctorName = p[Keys.doctorName].orEmpty(),
                        doctorEmail = p[Keys.doctorEmail].orEmpty(),
                        doctorPhone = p[Keys.doctorPhone].orEmpty(),
                    ),
                currency = p[Keys.currency] ?: MoneyFormat.defaultCurrencyCode(),
                themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                dynamicColor = p[Keys.dynamic] ?: false,
            )
        }

    suspend fun current(): AppSettings = settings.first()

    suspend fun saveProfile(profile: PatientProfile) {
        context.dataStore.edit { p ->
            p[Keys.name] = profile.name.trim()
            val birth = profile.birthDate
            if (birth == null) p.remove(Keys.birth) else p[Keys.birth] = birth.toEpochDay()
            p[Keys.conditions] = profile.conditions.trim()
            p[Keys.allergies] = profile.allergies.trim()
            p[Keys.doctorName] = profile.doctorName.trim()
            p[Keys.doctorEmail] = profile.doctorEmail.trim()
            p[Keys.doctorPhone] = profile.doctorPhone.trim()
        }
    }

    suspend fun setCurrency(code: String) = context.dataStore.edit { it[Keys.currency] = code }

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.theme] = mode.name }

    suspend fun setDynamicColor(enabled: Boolean) = context.dataStore.edit { it[Keys.dynamic] = enabled }

    /**
     * Borra lo que guardaba el antiguo chat con IA: la clave de API cifrada, su llave
     * en el Keystore y la preferencia de ubicación. No hace nada si ya no existen.
     */
    suspend fun removeLegacyAssistantData() {
        context.dataStore.edit { p ->
            p.remove(stringPreferencesKey("api_key_enc"))
            p.remove(booleanPreferencesKey("share_location"))
        }
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry("farmatrack_api_key") }
    }
}
