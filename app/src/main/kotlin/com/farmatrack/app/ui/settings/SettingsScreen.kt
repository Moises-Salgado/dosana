package com.farmatrack.app.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farmatrack.app.BuildConfig
import com.farmatrack.app.data.prefs.AppSettings
import com.farmatrack.app.data.prefs.ThemeMode
import com.farmatrack.app.domain.Dates
import com.farmatrack.app.domain.MoneyFormat
import com.farmatrack.app.domain.PatientProfile
import com.farmatrack.app.ui.ExternalActions
import com.farmatrack.app.ui.appContainer
import com.farmatrack.app.ui.theme.AppTheme
import com.farmatrack.app.ui.today.openExactAlarmSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: SettingsViewModel = viewModel { SettingsViewModel(container) }
    val settings by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver") }
                },
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { inner ->
        val current = settings ?: return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProfileSection(current.profile, vm::saveProfile)
            RemindersSection(vm)
            PreferencesSection(current, vm)
            DataSection(vm)
            Text(
                "FarmaTrack ${BuildConfig.VERSION_NAME}. Tus datos de salud se guardan solo en este teléfono y la app no usa internet. " +
                    "La app registra y calcula; no reemplaza la indicación de tu médico.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSection(profile: PatientProfile, onSave: (PatientProfile) -> Unit) {
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var birth by rememberSaveable { mutableStateOf(profile.birthDate?.toEpochDay()) }
    var conditions by rememberSaveable { mutableStateOf(profile.conditions) }
    var allergies by rememberSaveable { mutableStateOf(profile.allergies) }
    var doctorName by rememberSaveable { mutableStateOf(profile.doctorName) }
    var doctorEmail by rememberSaveable { mutableStateOf(profile.doctorEmail) }
    var doctorPhone by rememberSaveable { mutableStateOf(profile.doctorPhone) }
    var picking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val edited =
        PatientProfile(
            name = name,
            birthDate = birth?.let(LocalDate::ofEpochDay),
            conditions = conditions,
            allergies = allergies,
            doctorName = doctorName,
            doctorEmail = doctorEmail,
            doctorPhone = doctorPhone,
        )

    SettingsCard("Paciente y médico", "Aparecen en el reporte para tu médico.") {
        OutlinedTextField(name, { name = it }, label = { Text("Nombre del paciente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            val date = birth?.let(LocalDate::ofEpochDay)
            Text(
                if (date == null) {
                    "Fecha de nacimiento"
                } else {
                    "Nacimiento: ${Dates.full(date)} (${edited.age(LocalDate.now())} años)"
                },
            )
        }
        OutlinedTextField(
            conditions,
            { conditions = it },
            label = { Text("Condiciones o diagnósticos") },
            placeholder = { Text("Ej.: diabetes tipo 2, hipertensión") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            allergies,
            { allergies = it },
            label = { Text("Alergias") },
            placeholder = { Text("Ej.: penicilina") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(doctorName, { doctorName = it }, label = { Text("Médico tratante") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            doctorEmail,
            { doctorEmail = it },
            label = { Text("Correo del médico") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            doctorPhone,
            { doctorPhone = it },
            label = { Text("WhatsApp del médico") },
            placeholder = { Text("Con código de país, ej.: +56 9 1234 5678") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                onSave(edited)
                ExternalActions.toast(context, "Datos guardados")
            },
            enabled = edited != profile,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Guardar datos") }
    }

    if (picking) {
        val initial = birth?.let(LocalDate::ofEpochDay) ?: LocalDate.of(1960, 1, 1)
        val state =
            rememberDatePickerState(
                initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                initialDisplayMode = DisplayMode.Input,
            )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { birth = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    picking = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancelar") } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun RemindersSection(vm: SettingsViewModel) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    val notifications = remember(tick) { vm.canPostNotifications() }
    val exact = remember(tick) { vm.canScheduleExact() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    SettingsCard("Recordatorios", "FarmaTrack programa una alarma exacta para cada toma y la reprograma al reiniciar el teléfono.") {
        StatusRow(notifications, "Notificaciones activadas", "Notificaciones desactivadas")
        if (!notifications) {
            FilledTonalButton(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                val intent =
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) runCatching { context.startActivity(intent) }
            }) { Text("Activar notificaciones") }
        }
        StatusRow(exact, "Alarmas exactas permitidas", "Alarmas exactas no permitidas (avisos con algunos minutos de retraso)")
        if (!exact) FilledTonalButton(onClick = { openExactAlarmSettings(context) }) { Text("Permitir alarmas exactas") }
        OutlinedButton(onClick = vm::testNotification, enabled = notifications, modifier = Modifier.fillMaxWidth()) {
            Text("Enviar notificación de prueba")
        }
    }
}

@Composable
private fun PreferencesSection(settings: AppSettings, vm: SettingsViewModel) {
    SettingsCard("Preferencias") {
        Text("Moneda para precios y gastos", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyFormat.SUPPORTED.forEach { code ->
                FilterChip(selected = settings.currency == code, onClick = { vm.setCurrency(code) }, label = { Text(code) })
            }
        }
        Text("Tema", style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = settings.themeMode == mode,
                    onClick = { vm.setTheme(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                ) { Text(mode.label, maxLines = 1) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Colores de Material You", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Usa la paleta de tu fondo de pantalla en vez de la de FarmaTrack.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.dynamicColor, onCheckedChange = vm::setDynamic)
            }
        }
    }
}

@Composable
private fun DataSection(vm: SettingsViewModel) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    SettingsCard("Datos", "Todo se guarda localmente en este teléfono.") {
        if (BuildConfig.DEBUG) {
            OutlinedButton(
                onClick = { vm.loadSample { ExternalActions.toast(context, "Datos de ejemplo cargados") } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Cargar datos de ejemplo (depuración)") }
        }
        OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Borrar todos mis datos", color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("¿Borrar todos los datos?") },
            text = { Text("Se eliminarán medicamentos, historial de tomas y efectos secundarios. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    vm.deleteAll { ExternalActions.toast(context, "Datos borrados") }
                }) { Text("Borrar todo", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun StatusRow(ok: Boolean, okText: String, missingText: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (ok) AppTheme.status.success else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(if (ok) okText else missingText, style = MaterialTheme.typography.bodyMedium)
    }
}
