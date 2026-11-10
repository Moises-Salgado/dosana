package com.dosana.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dosana.app.domain.HealthUnits
import com.dosana.app.domain.MoneyFormat
import com.dosana.app.domain.PatientProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import java.time.LocalDate

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Paletas de color. Cada una genera un esquema Material 3 completo a partir de su color semilla. */
enum class AppPalette(val seed: Long) {
    DOSANA(0xFF0B6E5F),
    OCEAN(0xFF0B5FA5),
    LAVENDER(0xFF6B4FBB),
    ROSE(0xFFB3305F),
    CORAL(0xFFC24A1C),
    FOREST(0xFF2F6B2F),
    HONEY(0xFF9A6A00),
    GRAPHITE(0xFF465A6B),

    /** Colores del fondo de pantalla (Android 12 o superior). */
    DYNAMIC(0xFF0B6E5F),
}

data class AppSettings(
    val currency: String = "USD",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: AppPalette = AppPalette.DOSANA,
    /** Fondo negro puro en modo oscuro (ahorra batería en pantallas OLED). */
    val amoled: Boolean = false,
    /** Modo simple: letra y botones grandes, solo las tomas del día (adultos mayores). */
    val simpleMode: Boolean = false,
    /** Perfil cuyos datos se muestran (modo cuidador). */
    val activeProfileId: Long = 1,
    /** Re-aviso de una toma sin registrar cada N minutos (0 = desactivado)… */
    val reminderRepeatMinutes: Int = 15,
    /** …hasta este número de veces. */
    val reminderRepeatCount: Int = 2,
    /** Preguntar más tarde si un síntoma moderado o severo sigue. */
    val symptomFollowUp: Boolean = true,
    val glucoseMmol: Boolean = false,
    val imperial: Boolean = false,
    val onboardingDone: Boolean = false,
    /** Última exportación de respaldo (epoch ms). */
    val lastBackupAt: Long? = null,
) {
    val units: HealthUnits get() = HealthUnits(glucoseMmol = glucoseMmol, imperial = imperial)
}

/** Lo que necesita el programador de alarmas, leído de una vez. */
data class ReminderSettings(val repeatMinutes: Int, val repeatCount: Int, val symptomFollowUp: Boolean)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val currency = stringPreferencesKey("currency")
        val theme = stringPreferencesKey("theme_mode")

        /** Ajuste antiguo (antes de las paletas): true equivale a la paleta Material You. */
        val dynamic = booleanPreferencesKey("dynamic_color")
        val palette = stringPreferencesKey("palette")
        val amoled = booleanPreferencesKey("amoled")
        val simpleMode = booleanPreferencesKey("simple_mode")
        val activeProfile = longPreferencesKey("active_profile")
        val repeatMinutes = intPreferencesKey("reminder_repeat_minutes")
        val repeatCount = intPreferencesKey("reminder_repeat_count")
        val followUp = booleanPreferencesKey("symptom_follow_up")
        val glucoseMmol = booleanPreferencesKey("glucose_mmol")
        val imperial = booleanPreferencesKey("imperial")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val lastBackup = longPreferencesKey("last_backup")

        // Datos del paciente de versiones anteriores (ahora viven en la tabla de perfiles).
        val legacyName = stringPreferencesKey("profile_name")
        val legacyBirth = longPreferencesKey("profile_birth")
        val legacyConditions = stringPreferencesKey("profile_conditions")
        val legacyAllergies = stringPreferencesKey("profile_allergies")
        val legacyDoctorName = stringPreferencesKey("doctor_name")
        val legacyDoctorEmail = stringPreferencesKey("doctor_email")
        val legacyDoctorPhone = stringPreferencesKey("doctor_phone")
    }

    val settings: Flow<AppSettings> =
        context.dataStore.data.map { p ->
            AppSettings(
                currency = p[Keys.currency] ?: MoneyFormat.defaultCurrencyCode(),
                themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                palette =
                    p[Keys.palette]?.let { name -> AppPalette.entries.firstOrNull { it.name == name } }
                        ?: if (p[Keys.dynamic] == true) AppPalette.DYNAMIC else AppPalette.DOSANA,
                amoled = p[Keys.amoled] ?: false,
                simpleMode = p[Keys.simpleMode] ?: false,
                activeProfileId = p[Keys.activeProfile] ?: 1L,
                reminderRepeatMinutes = p[Keys.repeatMinutes] ?: 15,
                reminderRepeatCount = p[Keys.repeatCount] ?: 2,
                symptomFollowUp = p[Keys.followUp] ?: true,
                glucoseMmol = p[Keys.glucoseMmol] ?: false,
                imperial = p[Keys.imperial] ?: false,
                onboardingDone = p[Keys.onboarding] ?: false,
                lastBackupAt = p[Keys.lastBackup],
            )
        }

    val activeProfileId: Flow<Long> = settings.map { it.activeProfileId }.distinctUntilChanged()

    suspend fun current(): AppSettings = settings.first()

    suspend fun reminderSettings(): ReminderSettings =
        current().let { ReminderSettings(it.reminderRepeatMinutes, it.reminderRepeatCount, it.symptomFollowUp) }

    suspend fun setCurrency(code: String) = context.dataStore.edit { it[Keys.currency] = code }

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.theme] = mode.name }

    suspend fun setPalette(palette: AppPalette) =
        context.dataStore.edit {
            it[Keys.palette] = palette.name
            it.remove(Keys.dynamic)
        }

    suspend fun setAmoled(enabled: Boolean) = context.dataStore.edit { it[Keys.amoled] = enabled }

    suspend fun setSimpleMode(enabled: Boolean) = context.dataStore.edit { it[Keys.simpleMode] = enabled }

    suspend fun setActiveProfile(id: Long) = context.dataStore.edit { it[Keys.activeProfile] = id }

    suspend fun setReminderRepeat(minutes: Int, count: Int) =
        context.dataStore.edit {
            it[Keys.repeatMinutes] = minutes.coerceIn(0, 120)
            it[Keys.repeatCount] = count.coerceIn(0, 6)
        }

    suspend fun setSymptomFollowUp(enabled: Boolean) = context.dataStore.edit { it[Keys.followUp] = enabled }

    suspend fun setUnits(glucoseMmol: Boolean, imperial: Boolean) =
        context.dataStore.edit {
            it[Keys.glucoseMmol] = glucoseMmol
            it[Keys.imperial] = imperial
        }

    suspend fun setOnboardingDone() = context.dataStore.edit { it[Keys.onboarding] = true }

    suspend fun setLastBackup(epochMillis: Long) = context.dataStore.edit { it[Keys.lastBackup] = epochMillis }

    /**
     * Devuelve (y borra) los datos del paciente que versiones anteriores guardaban aquí,
     * para trasladarlos al perfil 1. Null si no había nada.
     */
    suspend fun takeLegacyProfile(): PatientProfile? {
        val p = context.dataStore.data.first()
        val legacy =
            PatientProfile(
                name = p[Keys.legacyName].orEmpty(),
                birthDate = p[Keys.legacyBirth]?.let(LocalDate::ofEpochDay),
                conditions = p[Keys.legacyConditions].orEmpty(),
                allergies = p[Keys.legacyAllergies].orEmpty(),
                doctorName = p[Keys.legacyDoctorName].orEmpty(),
                doctorEmail = p[Keys.legacyDoctorEmail].orEmpty(),
                doctorPhone = p[Keys.legacyDoctorPhone].orEmpty(),
            )
        val hasData = !legacy.isEmpty || legacy.doctorName.isNotBlank() || legacy.doctorEmail.isNotBlank() || legacy.doctorPhone.isNotBlank()
        if (!hasData) return null
        context.dataStore.edit { e ->
            listOf(
                Keys.legacyName, Keys.legacyConditions, Keys.legacyAllergies,
                Keys.legacyDoctorName, Keys.legacyDoctorEmail, Keys.legacyDoctorPhone,
            ).forEach(e::remove)
            e.remove(Keys.legacyBirth)
        }
        return legacy
    }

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
