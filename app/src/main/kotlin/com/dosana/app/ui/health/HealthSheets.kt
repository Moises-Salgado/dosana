package com.dosana.app.ui.health

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dosana.app.R
import com.dosana.app.data.db.MeasureContext
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.Severity
import com.dosana.app.data.db.SideEffect
import com.dosana.app.domain.Health
import com.dosana.app.domain.HealthUnits
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.displayName
import com.dosana.app.domain.label
import com.dosana.app.ui.components.NoticeCard
import kotlinx.coroutines.launch
import java.io.File
import java.time.Duration
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSymptomSheet(
    medications: List<Medication>,
    profileId: Long,
    onPickPhoto: suspend (Uri) -> String?,
    photoFile: (String) -> File,
    onDismiss: () -> Unit,
    onSave: (SideEffect) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var medId by rememberSaveable { mutableLongStateOf(-1L) }
    var symptom by rememberSaveable { mutableStateOf("") }
    var intensity by rememberSaveable { mutableIntStateOf(3) }
    var notes by rememberSaveable { mutableStateOf("") }
    var hoursAgo by rememberSaveable { mutableIntStateOf(0) }
    var ongoing by rememberSaveable { mutableStateOf(true) }
    var lastedMinutes by rememberSaveable { mutableIntStateOf(30) }
    var area by rememberSaveable { mutableStateOf("") }
    var relief by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    val presets = stringArrayResource(R.array.symptom_presets)
    val redFlags = stringArrayResource(R.array.symptom_red_flags)
    val areas = stringArrayResource(R.array.body_areas)
    val severity = Severity.fromIntensity(intensity)
    val flagged = intensity >= 8 || redFlags.any { symptom.contains(it, ignoreCase = true) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { photo = onPickPhoto(uri) }
        }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.symptom_sheet_title), style = MaterialTheme.typography.titleLarge)

            Text(stringResource(R.string.symptom_what), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                presets.forEach { option -> FilterChip(selected = symptom == option, onClick = { symptom = option }, label = { Text(option) }) }
            }
            OutlinedTextField(
                value = symptom,
                onValueChange = { symptom = it },
                label = { Text(stringResource(R.string.symptom_label)) },
                placeholder = { Text(stringResource(R.string.symptom_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            val colors = severityColors(severity)
            Text(stringResource(R.string.symptom_intensity, intensity, severity.label()), style = MaterialTheme.typography.titleSmall, color = colors.accent)
            Slider(
                value = intensity.toFloat(),
                onValueChange = { intensity = it.toInt() },
                valueRange = 0f..10f,
                steps = 9,
                colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
            )
            AnimatedVisibility(visible = flagged) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    NoticeCard(
                        icon = Icons.Rounded.LocalHospital,
                        title = stringResource(R.string.symptom_emergency_title),
                        message = stringResource(R.string.symptom_emergency_body),
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                        action = { TextButton(onClick = { Emergency.dial(context) }) { Text(stringResource(R.string.symptom_call, Emergency.number())) } },
                    )
                    Emergency.adverseReactionUrl()?.let { url ->
                        TextButton(onClick = { Emergency.open(context, url) }) { Text(stringResource(R.string.symptom_report_isp)) }
                    }
                }
            }

            Text(stringResource(R.string.symptom_which_med), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FilterChip(selected = medId == -1L, onClick = { medId = -1L }, label = { Text(stringResource(R.string.symptom_not_sure)) })
                medications.forEach { med ->
                    FilterChip(
                        selected = medId == med.id,
                        onClick = { medId = med.id },
                        label = { Text(med.displayName()) },
                        leadingIcon = if (medId == med.id) ({ Icon(Icons.Rounded.Medication, null, Modifier.size(18.dp)) }) else null,
                    )
                }
            }

            Text(stringResource(R.string.symptom_when), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 3, 6, 12).forEach { h ->
                    FilterChip(
                        selected = hoursAgo == h,
                        onClick = { hoursAgo = h },
                        label = { Text(if (h == 0) stringResource(R.string.symptom_now) else stringResource(R.string.symptom_hours_ago, h)) },
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.symptom_still), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(checked = ongoing, onCheckedChange = { ongoing = it })
            }
            AnimatedVisibility(visible = !ongoing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.symptom_lasted_q), style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 60, 180, 360, 720).forEach { m ->
                            FilterChip(
                                selected = lastedMinutes == m,
                                onClick = { lastedMinutes = m },
                                label = { Text(com.dosana.app.domain.Patterns.formatDuration(Duration.ofMinutes(m.toLong()))) },
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(visible = ongoing && severity != Severity.MILD) {
                Text(stringResource(R.string.symptom_followup_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Text(stringResource(R.string.symptom_area), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                areas.forEach { option -> FilterChip(selected = area == option, onClick = { area = if (area == option) "" else option }, label = { Text(option) }) }
            }
            OutlinedTextField(value = relief, onValueChange = { relief = it }, label = { Text(stringResource(R.string.symptom_relief)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.symptom_notes)) },
                placeholder = { Text(stringResource(R.string.symptom_notes_hint)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            val current = photo
            if (current == null) {
                AssistChip(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    label = { Text(stringResource(R.string.symptom_photo)) },
                    leadingIcon = { Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PhotoThumb(photoFile(current))
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = {
                        photoFile(current).delete()
                        photo = null
                    }) { Icon(Icons.Rounded.Close, stringResource(R.string.symptom_photo_remove)) }
                }
            }

            Button(
                onClick = {
                    val med = medications.firstOrNull { it.id == medId }
                    val occurred = Instant.now().minusSeconds(hoursAgo * 3600L)
                    onSave(
                        SideEffect(
                            medicationId = med?.id,
                            medicationName = med?.displayName(),
                            symptom = symptom.trim(),
                            severity = severity,
                            intensity = intensity,
                            notes = notes.trim(),
                            occurredAt = occurred,
                            endedAt = if (ongoing) null else occurred.plus(Duration.ofMinutes(lastedMinutes.toLong())),
                            bodyArea = area,
                            relief = relief.trim(),
                            photoFile = photo,
                            profileId = profileId,
                        ),
                    )
                },
                enabled = symptom.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.symptom_save), fontWeight = FontWeight.SemiBold) }
        }
    }
}

private fun contextsFor(type: MeasurementType): List<MeasureContext> =
    when (type) {
        MeasurementType.GLUCOSE -> listOf(MeasureContext.FASTING, MeasureContext.AFTER_MEAL, MeasureContext.BEFORE_SLEEP)
        MeasurementType.BLOOD_PRESSURE, MeasurementType.HEART_RATE -> listOf(MeasureContext.RESTING, MeasureContext.AFTER_EXERCISE)
        else -> emptyList()
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMeasurementSheet(
    profileId: Long,
    units: HealthUnits,
    onDismiss: () -> Unit,
    onSave: (Measurement) -> Unit,
) {
    var type by rememberSaveable { mutableStateOf(MeasurementType.BLOOD_PRESSURE) }
    var main by rememberSaveable { mutableStateOf("") }
    var second by rememberSaveable { mutableStateOf("") }
    var context by rememberSaveable { mutableStateOf(MeasureContext.NONE) }
    var note by rememberSaveable { mutableStateOf("") }
    var hoursAgo by rememberSaveable { mutableIntStateOf(0) }
    val mainValue = Quantities.parse(main)
    val secondValue = Quantities.parse(second)
    val valid = mainValue != null && mainValue > 0 && (type != MeasurementType.BLOOD_PRESSURE || (secondValue != null && secondValue > 0))
    val unit = Health.unit(type, units)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.measure_sheet_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.measure_type), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MeasurementType.entries.forEach { option ->
                    FilterChip(
                        selected = type == option,
                        onClick = {
                            type = option
                            context = MeasureContext.NONE
                        },
                        label = { Text(option.label()) },
                    )
                }
            }
            if (type == MeasurementType.BLOOD_PRESSURE) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = main,
                        onValueChange = { main = it },
                        label = { Text(stringResource(R.string.measure_systolic)) },
                        suffix = { Text(unit) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = second,
                        onValueChange = { second = it },
                        label = { Text(stringResource(R.string.measure_diastolic)) },
                        suffix = { Text(unit) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                OutlinedTextField(
                    value = main,
                    onValueChange = { main = it },
                    label = { Text(stringResource(R.string.measure_value, unit)) },
                    suffix = { Text(unit) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val contexts = contextsFor(type)
            if (contexts.isNotEmpty()) {
                Text(stringResource(R.string.measure_context), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contexts.forEach { option ->
                        FilterChip(selected = context == option, onClick = { context = if (context == option) MeasureContext.NONE else option }, label = { Text(option.label()) })
                    }
                }
            }
            Text(stringResource(R.string.symptom_when), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 3, 12).forEach { h ->
                    FilterChip(
                        selected = hoursAgo == h,
                        onClick = { hoursAgo = h },
                        label = { Text(if (h == 0) stringResource(R.string.symptom_now) else stringResource(R.string.symptom_hours_ago, h)) },
                    )
                }
            }
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(stringResource(R.string.measure_note)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    onSave(
                        Measurement(
                            profileId = profileId,
                            type = type,
                            value = Health.fromDisplay(type, mainValue!!, units),
                            value2 = if (type == MeasurementType.BLOOD_PRESSURE) secondValue else null,
                            context = context,
                            takenAt = Instant.now().minusSeconds(hoursAgo * 3600L),
                            note = note.trim(),
                        ),
                    )
                },
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.measure_save), fontWeight = FontWeight.SemiBold) }
            Text(stringResource(R.string.vitals_reference), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
