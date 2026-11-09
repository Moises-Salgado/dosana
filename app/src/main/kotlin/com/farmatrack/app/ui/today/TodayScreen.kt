package com.farmatrack.app.ui.today

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessAlarm
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farmatrack.app.domain.AdherenceStats
import com.farmatrack.app.domain.Dates
import com.farmatrack.app.domain.DayPeriod
import com.farmatrack.app.domain.DoseItem
import com.farmatrack.app.domain.DoseState
import com.farmatrack.app.domain.Quantities
import com.farmatrack.app.domain.StockLevel
import com.farmatrack.app.domain.displayName
import com.farmatrack.app.ui.appContainer
import com.farmatrack.app.ui.components.EmptyState
import com.farmatrack.app.ui.components.NoticeCard
import com.farmatrack.app.ui.components.PillBadge
import com.farmatrack.app.ui.components.ProgressBar
import com.farmatrack.app.ui.components.ScreenHeader
import com.farmatrack.app.ui.components.SectionTitle
import com.farmatrack.app.ui.components.StatusPill
import com.farmatrack.app.ui.theme.AppTheme
import com.farmatrack.app.ui.theme.PercentStyle
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    onAddMedication: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPills: () -> Unit,
) {
    val container = appContainer()
    val vm: TodayViewModel = viewModel { TodayViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Se recalculan los permisos cada vez que la pantalla vuelve al frente.
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumeTick++
        onPauseOrDispose { }
    }
    val notificationsOk = remember(resumeTick) { container.notifier.canPost() }
    val exactOk = remember(resumeTick) { container.reminders.canScheduleExact() }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumeTick++ }

    LaunchedEffect(state.hasMedications) {
        if (state.hasMedications && !notificationsOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("asked_notifications", false)) {
                prefs.edit { putBoolean("asked_notifications", true) }
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun onTake(item: DoseItem) {
        vm.take(item.dose.key)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result =
                snackbar.showSnackbar(
                    message = "${item.dose.medication.name}: toma registrada",
                    actionLabel = "Deshacer",
                    withDismissAction = false,
                )
            if (result == SnackbarResult.ActionPerformed) vm.undo(item.dose.key)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0),
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                ScreenHeader(title = "Hoy", subtitle = Dates.long(state.date)) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes")
                    }
                }
            }

            if (state.hasMedications && !notificationsOk) {
                item {
                    NoticeCard(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Activa las notificaciones",
                        message = "Sin ellas no podemos avisarte a la hora de cada toma.",
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        action = {
                            TextButton(onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !context.getSharedPreferences("ui", Context.MODE_PRIVATE)
                                        .getBoolean("denied_once", false)
                                ) {
                                    context.getSharedPreferences("ui", Context.MODE_PRIVATE).edit { putBoolean("denied_once", true) }
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    openNotificationSettings(context)
                                }
                            }) { Text("Activar") }
                        },
                    )
                }
            }
            if (state.hasMedications && notificationsOk && !exactOk) {
                item {
                    NoticeCard(
                        icon = Icons.Rounded.AccessAlarm,
                        title = "Permite las alarmas exactas",
                        message = "Así el aviso suena justo a la hora y no unos minutos después.",
                        container = AppTheme.status.warningContainer,
                        content = AppTheme.status.onWarningContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        action = { TextButton(onClick = { openExactAlarmSettings(context) }) { Text("Permitir") } },
                    )
                }
            }

            if (!state.loading && !state.hasMedications) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Schedule,
                        title = "Tu día empieza aquí",
                        message =
                            "Agrega tus medicamentos con sus horarios y FarmaTrack ordenará tus tomas de la mañana, " +
                                "la tarde y la noche, y te avisará a la hora exacta.",
                        action = {
                            Button(onClick = onAddMedication) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Agregar medicamento")
                            }
                        },
                    )
                }
                return@LazyColumn
            }

            if (state.hasMedications) {
                item { AdherenceCard(state.stats, state.next, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            }

            if (state.stockAlerts.isNotEmpty()) {
                item {
                    val anyOut = state.stockAlerts.any { it.second.level == StockLevel.OUT }
                    NoticeCard(
                        icon = Icons.Rounded.WarningAmber,
                        title = if (anyOut) "Te quedaste sin stock" else "Stock por agotarse",
                        message =
                            state.stockAlerts.joinToString(" · ") { (med, status) ->
                                if (status.level == StockLevel.OUT) "${med.name}: sin dosis" else "${med.name}: ${status.daysLeft} días"
                            },
                        container = AppTheme.status.warningContainer,
                        content = AppTheme.status.onWarningContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        action = { TextButton(onClick = onOpenPills) { Text("Reponer") } },
                    )
                }
            }

            if (state.hasMedications && state.sections.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Celebration,
                        title = "Hoy no tienes tomas",
                        message = "Ninguno de tus medicamentos activos está programado para hoy.",
                    )
                }
            }

            state.sections.forEach { (period, items) ->
                item(key = "header_${period.name}") {
                    val done = items.count { it.state == DoseState.TAKEN }
                    SectionTitle(
                        title = period.label,
                        icon = period.icon(),
                        trailing = "$done de ${items.size}",
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                items(items, key = { "${it.dose.key}" }) { item ->
                    DoseCard(
                        item = item,
                        onTake = { onTake(item) },
                        onSkip = { vm.skip(item.dose.key) },
                        onUndo = { vm.undo(item.dose.key) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem(),
                    )
                }
            }
        }
    }
}

private fun DayPeriod.icon(): ImageVector =
    when (this) {
        DayPeriod.MORNING -> Icons.Rounded.WbSunny
        DayPeriod.AFTERNOON -> Icons.Rounded.WbTwilight
        DayPeriod.NIGHT -> Icons.Rounded.Bedtime
    }

@Composable
private fun AdherenceCard(
    stats: AdherenceStats,
    next: DoseItem?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val gradient = Brush.linearGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.82f), scheme.tertiary))
    val onColor = scheme.onPrimary
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(gradient)
                .padding(20.dp)
                .animateContentSize(),
    ) {
        Column {
            Text("Adherencia de hoy", style = MaterialTheme.typography.titleSmall, color = onColor.copy(alpha = 0.9f))
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = stats.percent?.let { "$it %" } ?: "—",
                    style = PercentStyle,
                    color = onColor,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text =
                        if (stats.expected == 0) {
                            "sin tomas hoy"
                        } else {
                            "${stats.taken} de ${stats.expected} tomas"
                        },
                    style = MaterialTheme.typography.bodyLarge,
                    color = onColor.copy(alpha = 0.9f),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            ProgressBar(fraction = stats.fraction, color = onColor, trackColor = onColor.copy(alpha = 0.25f), height = 12.dp)
            Spacer(Modifier.height(14.dp))
            val message =
                when {
                    stats.expected > 0 && stats.taken == stats.expected -> "¡Completaste todas tus tomas de hoy!"
                    next != null -> "Próxima: ${next.dose.medication.displayName()} a las ${Dates.time(next.dose.time)}"
                    stats.expected > 0 -> "Tienes tomas atrasadas por registrar."
                    else -> "Descansa: hoy no hay tomas programadas."
                }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (stats.expected > 0 && stats.taken == stats.expected) Icons.Rounded.Celebration else Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = onColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = onColor, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun DoseCard(
    item: DoseItem,
    onTake: () -> Unit,
    onSkip: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val med = item.dose.medication
    val status = AppTheme.status
    val done = item.state == DoseState.TAKEN || item.state == DoseState.SKIPPED
    var menu by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillBadge(colorIndex = med.colorIndex, form = med.form, modifier = Modifier.alpha(if (done) 0.55f else 1f))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).alpha(if (done) 0.7f else 1f)) {
                Text(
                    med.displayName(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail =
                    buildString {
                        append(Quantities.withUnit(med.doseAmount, med.form))
                        if (med.instructions.isNotBlank()) append(" · ${med.instructions}")
                    }
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                        Text(
                            Dates.time(item.dose.time),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        )
                    }
                    when (item.state) {
                        DoseState.TAKEN -> {
                            val at = item.log?.actionAt?.atZone(java.time.ZoneId.systemDefault())?.toLocalTime()
                            StatusPill(
                                text = "Tomada" + (at?.let { " ${Dates.time(it)}" } ?: ""),
                                container = status.successContainer,
                                content = status.onSuccessContainer,
                                icon = Icons.Rounded.Check,
                            )
                        }
                        DoseState.SKIPPED ->
                            StatusPill(
                                text = "Omitida",
                                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                                content = MaterialTheme.colorScheme.onSurfaceVariant,
                                icon = Icons.Rounded.DoNotDisturbOn,
                            )
                        DoseState.LATE ->
                            StatusPill(
                                text = "Atrasada",
                                container = MaterialTheme.colorScheme.errorContainer,
                                content = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        DoseState.PENDING -> Unit
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            when (item.state) {
                DoseState.PENDING ->
                    FilledTonalButton(onClick = onTake, contentPadding = PaddingValues(horizontal = 16.dp)) {
                        Text("Tomar")
                    }
                DoseState.LATE ->
                    Button(
                        onClick = onTake,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(),
                    ) { Text("Tomar") }
                DoseState.TAKEN ->
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Tomada",
                        tint = status.success,
                        modifier = Modifier.size(32.dp),
                    )
                DoseState.SKIPPED -> Spacer(Modifier.size(32.dp))
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Más opciones", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (done) {
                        DropdownMenuItem(text = { Text("Deshacer registro") }, onClick = {
                            menu = false
                            onUndo()
                        })
                    } else {
                        DropdownMenuItem(text = { Text("Marcar como tomada") }, onClick = {
                            menu = false
                            onTake()
                        })
                        DropdownMenuItem(text = { Text("Omitir esta toma") }, onClick = {
                            menu = false
                            onSkip()
                        })
                    }
                }
            }
        }
    }
}

private fun openNotificationSettings(context: Context) {
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    runCatching { context.startActivity(intent) }
}

fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(intent) }
    }
}
