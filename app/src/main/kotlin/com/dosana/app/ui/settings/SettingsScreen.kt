package com.dosana.app.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.MusicNote
import android.media.RingtoneManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.BuildConfig
import com.dosana.app.R
import com.dosana.app.data.BackupException
import com.dosana.app.data.db.Profile
import com.dosana.app.data.prefs.AppPalette
import com.dosana.app.data.prefs.AppSettings
import com.dosana.app.data.prefs.ThemeMode
import com.dosana.app.domain.Dates
import com.dosana.app.domain.MoneyFormat
import com.dosana.app.ui.ExternalActions
import com.dosana.app.ui.LocalNavActions
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.ChoiceSegments
import com.dosana.app.ui.components.FitText
import com.dosana.app.ui.label
import com.dosana.app.ui.reminders.Reliability
import com.dosana.app.ui.theme.colorSchemeFor
import com.dosana.app.ui.theme.isAppInDarkTheme
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: SettingsViewModel = viewModel { SettingsViewModel(container) }
    val settings by vm.state.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } },
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { inner ->
        val current = settings ?: return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(inner).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            profile?.let { ProfileSection(it, vm::saveProfile) }
            RemindersSection(current, vm)
            AppearanceSection(current, vm)
            LanguageSection()
            UnitsSection(current, vm)
            CurrencySection(current, vm)
            BackupSection(current, vm)
            PrivacySection()
            DataSection(vm)
            Text(
                stringResource(R.string.settings_footer, BuildConfig.VERSION_NAME),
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
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StatusRow(ok: Boolean, okText: String, missingText: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (ok) com.dosana.app.ui.theme.AppTheme.status.success else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(if (ok) okText else missingText, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSection(profile: Profile, onSave: (Profile) -> Unit) {
    var name by rememberSaveable(profile.id) { mutableStateOf(profile.name) }
    var birth by rememberSaveable(profile.id) { mutableStateOf(profile.birthDate?.toEpochDay()) }
    var conditions by rememberSaveable(profile.id) { mutableStateOf(profile.conditions) }
    var allergies by rememberSaveable(profile.id) { mutableStateOf(profile.allergies) }
    var doctorName by rememberSaveable(profile.id) { mutableStateOf(profile.doctorName) }
    var doctorEmail by rememberSaveable(profile.id) { mutableStateOf(profile.doctorEmail) }
    var doctorPhone by rememberSaveable(profile.id) { mutableStateOf(profile.doctorPhone) }
    var picking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val savedText = stringResource(R.string.settings_saved)
    val edited =
        profile.copy(
            name = name, birthDate = birth?.let(LocalDate::ofEpochDay), conditions = conditions, allergies = allergies,
            doctorName = doctorName, doctorEmail = doctorEmail, doctorPhone = doctorPhone,
        )

    SettingsCard(stringResource(R.string.settings_patient), stringResource(R.string.settings_patient_hint)) {
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.settings_patient_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            val date = birth?.let(LocalDate::ofEpochDay)
            Text(
                if (date == null) stringResource(R.string.settings_birth) else Period.between(date, LocalDate.now()).years.let { years -> pluralStringResource(R.plurals.settings_birth_value, years, Dates.full(date), years) },
            )
        }
        OutlinedTextField(conditions, { conditions = it }, label = { Text(stringResource(R.string.settings_conditions)) }, placeholder = { Text(stringResource(R.string.settings_conditions_hint)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(allergies, { allergies = it }, label = { Text(stringResource(R.string.settings_allergies)) }, placeholder = { Text(stringResource(R.string.settings_allergies_hint)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(doctorName, { doctorName = it }, label = { Text(stringResource(R.string.settings_doctor_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            doctorEmail, { doctorEmail = it }, label = { Text(stringResource(R.string.settings_doctor_email)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            doctorPhone, { doctorPhone = it }, label = { Text(stringResource(R.string.settings_doctor_phone)) },
            supportingText = { Text(stringResource(R.string.settings_doctor_phone_hint)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { onSave(edited); ExternalActions.toast(context, savedText) }, enabled = edited != profile, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_save_patient))
        }
    }
    if (picking) {
        val state =
            rememberDatePickerState(
                initialSelectedDateMillis = birth?.let { LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() },
                initialDisplayMode = DisplayMode.Input,
            )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { birth = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    picking = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun RemindersSection(settings: AppSettings, vm: SettingsViewModel) {
    val context = LocalContext.current
    val nav = LocalNavActions.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    val notifications = remember(tick) { vm.canPostNotifications() }
    val exact = remember(tick) { vm.canScheduleExact() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    SettingsCard(stringResource(R.string.settings_reminders), stringResource(R.string.settings_reminders_hint)) {
        StatusRow(notifications, stringResource(R.string.settings_notifications_on), stringResource(R.string.settings_notifications_off))
        if (!notifications) {
            FilledTonalButton(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else Reliability.openNotificationSettings(context)
            }) { Text(stringResource(R.string.settings_enable_notifications)) }
        }
        StatusRow(exact, stringResource(R.string.settings_exact_on), stringResource(R.string.settings_exact_off))
        if (!exact) FilledTonalButton(onClick = { Reliability.openExactAlarmSettings(context) }) { Text(stringResource(R.string.settings_allow_exact)) }
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = nav.openRemindersGuide)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_reliable), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(stringResource(R.string.settings_reliable_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
        Text(stringResource(R.string.settings_repeat), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = settings.reminderRepeatMinutes == 0, onClick = { vm.setRepeat(0, settings.reminderRepeatCount) }, label = { Text(stringResource(R.string.settings_repeat_off)) })
            listOf(5, 10, 15, 30).forEach { m ->
                FilterChip(
                    selected = settings.reminderRepeatMinutes == m,
                    onClick = { vm.setRepeat(m, settings.reminderRepeatCount) },
                    label = { Text(stringResource(R.string.settings_repeat_every, m)) },
                )
            }
        }
        AnimatedVisibility(visible = settings.reminderRepeatMinutes > 0) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3, 5).forEach { n ->
                    FilterChip(
                        selected = settings.reminderRepeatCount == n,
                        onClick = { vm.setRepeat(settings.reminderRepeatMinutes, n) },
                        label = { Text(pluralStringResource(R.plurals.settings_repeat_times, n, n)) },
                    )
                }
            }
        }
        SwitchRow(stringResource(R.string.settings_followup), stringResource(R.string.settings_followup_hint), settings.symptomFollowUp, vm::setFollowUp)
        SoundRow()
        OutlinedButton(onClick = vm::testNotification, enabled = notifications, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_test_notification)) }
    }
}

/**
 * Sonido de los avisos de tomas. Abre el selector de Android: tonos del teléfono o un audio
 * propio (el selector permite agregarlo), el predeterminado o silencio.
 */
@Composable
private fun SoundRow() {
    val context = LocalContext.current
    val notifier = appContainer().notifier
    var sound by remember { mutableStateOf(notifier.doseSound()) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                val picked = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
                notifier.setDoseSound(picked)
                sound = notifier.doseSound()
            }
        }
    val current = sound
    val name =
        when (current) {
            null -> stringResource(R.string.settings_sound_default)
            Uri.EMPTY -> stringResource(R.string.settings_sound_silent)
            else -> remember(current) { runCatching { RingtoneManager.getRingtone(context, current)?.getTitle(context) }.getOrNull() } ?: stringResource(R.string.settings_sound_custom)
        }
    val title = stringResource(R.string.settings_sound)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable {
                val intent =
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, title)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, android.provider.Settings.System.DEFAULT_NOTIFICATION_URI)
                        .putExtra(
                            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                            when (current) {
                                null -> android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
                                Uri.EMPTY -> null
                                else -> current
                            },
                        )
                runCatching { picker.launch(intent) }
            }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.settings_sound_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AppearanceSection(settings: AppSettings, vm: SettingsViewModel) {
    val nav = LocalNavActions.current
    val dark = isAppInDarkTheme(settings.themeMode)
    SettingsCard(stringResource(R.string.settings_appearance)) {
        Text(stringResource(R.string.settings_mode), style = MaterialTheme.typography.bodyLarge)
        ChoiceSegments(
            options = ThemeMode.entries,
            selected = settings.themeMode,
            onSelect = vm::setTheme,
            label = { it.label() },
            icon = {
                when (it) {
                    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                }
            },
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.settings_palette), style = MaterialTheme.typography.bodyLarge)
        val palettes = AppPalette.entries.filter { it != AppPalette.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }
        // Columnas parejas que llenan el ancho (3 en un teléfono, más en tablets).
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 4.dp
            val columns = ((maxWidth + gap) / (76.dp + gap)).toInt().coerceIn(3, palettes.size)
            val cell = (maxWidth - gap * (columns - 1)) / columns
            FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = columns) {
                palettes.forEach { palette ->
                    PaletteSwatch(palette, dark, selected = settings.palette == palette, width = cell) {
                        vm.setPalette(palette)
                    }
                }
            }
        }
        AnimatedVisibility(visible = settings.themeMode != ThemeMode.LIGHT) {
            SwitchRow(stringResource(R.string.settings_amoled), stringResource(R.string.settings_amoled_hint), settings.amoled, vm::setAmoled)
        }
        SwitchRow(stringResource(R.string.settings_simple_mode), stringResource(R.string.settings_simple_mode_hint), settings.simpleMode, vm::setSimpleMode)
    }
}

/** Muestra circular de una paleta: primario arriba y contenedores secundario y terciario abajo. */
@Composable
private fun PaletteSwatch(palette: AppPalette, dark: Boolean, selected: Boolean, width: Dp, onClick: () -> Unit) {
    val scheme = colorSchemeFor(palette, dark)
    val ring by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "swatchRing")
    val scale by animateFloatAsState(if (selected) 1f else 0.9f, spring(dampingRatio = 0.55f), label = "swatchScale")
    Column(
        modifier = Modifier.width(width).clip(MaterialTheme.shapes.medium).selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(60.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.border(if (selected) 3.dp else 1.dp, ring, CircleShape)
                .padding(5.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(scheme.primary, startAngle = 180f, sweepAngle = 180f, useCenter = true)
                drawArc(scheme.secondaryContainer, startAngle = 90f, sweepAngle = 90f, useCenter = true)
                drawArc(scheme.tertiaryContainer, startAngle = 0f, sweepAngle = 90f, useCenter = true)
            }
            androidx.compose.animation.AnimatedVisibility(visible = selected, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(scheme.onPrimary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        FitText(palette.label(), style = MaterialTheme.typography.labelMedium, minFontSize = 8.sp)
    }
}

@Composable
private fun LanguageSection() {
    val context = LocalContext.current
    SettingsCard(stringResource(R.string.settings_language), stringResource(R.string.settings_language_hint)) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            FilledTonalButton(onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.parse("package:${context.packageName}")))
                }
            }) { Text(stringResource(R.string.settings_language_action)) }
        } else {
            Text(stringResource(R.string.settings_language_system), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun UnitsSection(settings: AppSettings, vm: SettingsViewModel) {
    SettingsCard(stringResource(R.string.settings_units)) {
        Text(stringResource(R.string.settings_units_glucose), style = MaterialTheme.typography.bodyLarge)
        ChoiceSegments(options = listOf(false, true), selected = settings.glucoseMmol, onSelect = { vm.setUnits(it, settings.imperial) }, label = { if (it) "mmol/L" else "mg/dL" })
        Text(stringResource(R.string.settings_units_system), style = MaterialTheme.typography.bodyLarge)
        ChoiceSegments(
            options = listOf(false, true),
            selected = settings.imperial,
            onSelect = { vm.setUnits(settings.glucoseMmol, it) },
            label = { stringResource(if (it) R.string.units_imperial else R.string.units_metric) },
        )
    }
}

@Composable
private fun CurrencySection(settings: AppSettings, vm: SettingsViewModel) {
    SettingsCard(stringResource(R.string.settings_currency), stringResource(R.string.settings_currency_hint)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyFormat.SUPPORTED.forEach { code -> FilterChip(selected = settings.currency == code, onClick = { vm.setCurrency(code) }, label = { Text(code) }) }
        }
    }
}

@Composable
private fun BackupSection(settings: AppSettings, vm: SettingsViewModel) {
    val context = LocalContext.current
    var askPassword by remember { mutableStateOf(false) }
    var password by rememberSaveable { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var importPasswordNeeded by remember { mutableStateOf(false) }
    val messages =
        mapOf(
            BackupException.Reason.WRONG_PASSWORD to stringResource(R.string.backup_error_password),
            BackupException.Reason.NOT_A_BACKUP to stringResource(R.string.backup_error_file),
            BackupException.Reason.NEWER_VERSION to stringResource(R.string.backup_error_newer),
            BackupException.Reason.IO to stringResource(R.string.backup_error_io),
        )
    val exported = stringResource(R.string.backup_done_export)
    val imported = stringResource(R.string.backup_done_import)

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) {
                vm.export(uri, password.ifBlank { null }) { error -> ExternalActions.toast(context, error?.let { messages[it] } ?: exported) }
            }
            password = ""
        }
    fun runImport(uri: Uri, pass: String?) {
        vm.import(uri, pass) { error ->
            when (error) {
                null -> {
                    ExternalActions.toast(context, imported)
                    pendingImport = null
                }
                BackupException.Reason.NEEDS_PASSWORD -> importPasswordNeeded = true
                else -> {
                    ExternalActions.toast(context, messages[error].orEmpty())
                    if (error != BackupException.Reason.WRONG_PASSWORD) pendingImport = null
                }
            }
        }
    }
    var confirmRestore by remember { mutableStateOf<Uri?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) confirmRestore = uri }

    SettingsCard(stringResource(R.string.settings_backup), stringResource(R.string.settings_backup_hint)) {
        val last = settings.lastBackupAt
        Text(
            if (last == null) stringResource(R.string.settings_backup_never) else stringResource(R.string.settings_backup_last, Dates.full(Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault()).toLocalDate())),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { askPassword = true }, modifier = Modifier.weight(1f)) { FitText(stringResource(R.string.settings_export), style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) {
                FitText(stringResource(R.string.settings_import), style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (askPassword) {
        AlertDialog(
            onDismissRequest = { askPassword = false },
            title = { Text(stringResource(R.string.backup_password_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.backup_password_body), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.backup_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    askPassword = false
                    exportLauncher.launch("dosana_${LocalDate.now()}.dosana")
                }) { Text(stringResource(R.string.backup_continue)) }
            },
            dismissButton = { TextButton(onClick = { askPassword = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    confirmRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text(stringResource(R.string.backup_restore_title)) },
            text = { Text(stringResource(R.string.backup_restore_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = null
                    pendingImport = uri
                    runImport(uri, null)
                }) { Text(stringResource(R.string.backup_restore_action), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (importPasswordNeeded) {
        var importPassword by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { importPasswordNeeded = false },
            title = { Text(stringResource(R.string.settings_import)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.backup_needs_password))
                    OutlinedTextField(
                        value = importPassword,
                        onValueChange = { importPassword = it },
                        label = { Text(stringResource(R.string.backup_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    importPasswordNeeded = false
                    pendingImport?.let { runImport(it, importPassword) }
                }) { Text(stringResource(R.string.backup_restore_action)) }
            },
            dismissButton = { TextButton(onClick = { importPasswordNeeded = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun PrivacySection() {
    var open by remember { mutableStateOf(false) }
    SettingsCard(stringResource(R.string.settings_privacy), stringResource(R.string.settings_privacy_desc)) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            FitText(stringResource(R.string.privacy_title))
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.privacy_title)) },
            text = {
                Text(
                    stringResource(R.string.privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
private fun DataSection(vm: SettingsViewModel) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    val loaded = stringResource(R.string.settings_sample_done)
    val deleted = stringResource(R.string.settings_deleted)
    SettingsCard(stringResource(R.string.settings_data), stringResource(R.string.settings_data_hint)) {
        if (BuildConfig.DEBUG) {
            OutlinedButton(onClick = { vm.loadSample { ExternalActions.toast(context, loaded) } }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_sample)) }
        }
        OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_delete_all), color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.settings_delete_title)) },
            text = { Text(stringResource(R.string.settings_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    vm.deleteAll { ExternalActions.toast(context, deleted) }
                }) { Text(stringResource(R.string.settings_delete_action), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
