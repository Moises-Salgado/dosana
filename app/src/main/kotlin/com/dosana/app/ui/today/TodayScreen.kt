package com.dosana.app.ui.today

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccessAlarm
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.domain.Dates
import com.dosana.app.domain.DayPeriod
import com.dosana.app.domain.DoseItem
import com.dosana.app.domain.DoseState
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.StockLevel
import com.dosana.app.domain.displayName
import com.dosana.app.domain.label
import com.dosana.app.ui.LocalNavActions
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.EmptyState
import com.dosana.app.ui.components.FitText
import com.dosana.app.ui.components.Notice
import com.dosana.app.ui.components.NoticeStrip
import com.dosana.app.ui.components.PillBadge
import com.dosana.app.ui.components.ScreenHeader
import com.dosana.app.ui.components.SectionTitle
import com.dosana.app.ui.components.StatusPill
import com.dosana.app.ui.profiles.ProfileSwitcherButton
import com.dosana.app.ui.reminders.Reliability
import com.dosana.app.ui.theme.AppTheme
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/** "Tomar todas" incluye las tomas que vencen dentro de este margen. */
internal const val TAKE_ALL_WINDOW_MINUTES = 90L

/** Rachas que merecen un logro. */
private val STREAK_MILESTONES = setOf(3, 7, 14, 30, 60, 100, 180, 365)

private const val KEY_WEEK_SUMMARY_CLOSED = "week_summary_closed"

@Composable
fun TodayScreen(onAddMedication: () -> Unit) {
    val container = appContainer()
    val nav = LocalNavActions.current
    val vm: TodayViewModel = viewModel { TodayViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // Se recalculan los permisos cada vez que la pantalla vuelve al frente.
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumeTick++
        onPauseOrDispose { }
    }
    val reliability = remember(resumeTick) { Reliability.check(context, container) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumeTick++ }
    var maxWarning by remember { mutableStateOf<AsNeededItem?>(null) }

    LaunchedEffect(state.hasMedications) {
        if (state.hasMedications && !reliability.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("asked_notifications", false)) {
                prefs.edit { putBoolean("asked_notifications", true) }
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val undoLabel = stringResource(R.string.action_undo)

    fun onTake(items: List<DoseItem>) {
        if (items.isEmpty()) return
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        vm.takeAll(items)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val message =
                if (items.size == 1) {
                    resources.getString(R.string.snack_taken_one, items.first().dose.medication.name)
                } else {
                    resources.getString(R.string.snack_taken_many, items.size)
                }
            // Con "Deshacer" el aviso sería indefinido y taparía la última toma: se cierra solo a los 10 s.
            val result = snackbar.showSnackbar(message = message, actionLabel = undoLabel, withDismissAction = false, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) {
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                vm.undoAll(items.map { it.dose.key })
            }
        }
    }

    // Cada acción vibra distinto: tomar confirma, omitir "apaga" y deshacer es un toque corto.
    fun skip(item: DoseItem) {
        haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
        vm.skip(item.dose.key)
    }

    fun undo(item: DoseItem) {
        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        vm.undo(item.dose.key)
    }

    // Logro: la racha llega a 3, 7, 14, 30… días mientras miras la app.
    var seenStreak by remember { mutableStateOf<Int?>(null) }
    var milestone by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.streak, state.isToday, state.loading) {
        if (state.loading || !state.isToday) return@LaunchedEffect
        val previous = seenStreak
        if (previous != null && state.streak > previous && state.streak in STREAK_MILESTONES) milestone = state.streak
        seenStreak = state.streak
    }
    val prefs = remember { context.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var summaryClosedOn by remember { mutableLongStateOf(prefs.getLong(KEY_WEEK_SUMMARY_CLOSED, Long.MIN_VALUE)) }

    fun logAsNeeded(item: AsNeededItem) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        vm.takeAsNeeded(item.medication) { key ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val result =
                    snackbar.showSnackbar(
                        resources.getString(R.string.prn_logged, item.medication.name, Dates.time(key.time)),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    vm.undo(key)
                }
            }
        }
    }

    // Avisos ordenados por importancia, juntos en una franja compacta bajo la tarjeta del día.
    val reliabilityNotice: Notice? =
        when {
            !state.isToday || !state.hasMedications -> null
            !reliability.notifications ->
                Notice(
                    key = "notifications",
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.notice_notifications_title),
                    message = stringResource(R.string.notice_notifications_body),
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                    actionLabel = stringResource(R.string.action_enable),
                    onAction = {
                        val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !prefs.getBoolean("denied_once", false)) {
                            prefs.edit { putBoolean("denied_once", true) }
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            Reliability.openNotificationSettings(context)
                        }
                    },
                    critical = true,
                )
            !reliability.exactAlarms ->
                Notice(
                    key = "exact",
                    icon = Icons.Rounded.AccessAlarm,
                    title = stringResource(R.string.notice_exact_title),
                    message = stringResource(R.string.notice_exact_body),
                    container = AppTheme.status.warningContainer,
                    content = AppTheme.status.onWarningContainer,
                    actionLabel = stringResource(R.string.action_allow),
                    onAction = { Reliability.openExactAlarmSettings(context) },
                )
            reliability.aggressiveBrand && !reliability.batteryUnrestricted && !Reliability.acknowledged(context) ->
                Notice(
                    key = "battery",
                    icon = Icons.Rounded.BatteryAlert,
                    title = stringResource(R.string.notice_reliable_title, reliability.brand),
                    message = stringResource(R.string.notice_reliable_body),
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                    actionLabel = stringResource(R.string.notice_reliable_action),
                    onAction = nav.openRemindersGuide,
                )
            else -> null
        }
    val anyOut = state.stockAlerts.any { it.second.level == StockLevel.OUT }
    val stockNotice: Notice? =
        if (state.isToday && state.stockAlerts.isNotEmpty()) {
            Notice(
                key = "stock",
                icon = Icons.Rounded.WarningAmber,
                title = stringResource(if (anyOut) R.string.stock_out_title else R.string.stock_low_title),
                message =
                    state.stockAlerts.joinToString(" · ") { (med, status) ->
                        if (status.level == StockLevel.OUT) resources.getString(R.string.stock_item_out, med.name) else "${med.name}: ${Dates.dayCount(status.daysLeft ?: 0)}"
                    },
                container = AppTheme.status.warningContainer,
                content = AppTheme.status.onWarningContainer,
                actionLabel = stringResource(R.string.action_restock),
                onAction = nav.openPills,
            )
        } else {
            null
        }
    val notices =
        listOfNotNull(
            reliabilityNotice?.takeIf { it.critical },
            stockNotice?.takeIf { anyOut },
            reliabilityNotice?.takeIf { !it.critical },
            stockNotice?.takeIf { !anyOut },
        )

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0)) { inner ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                ScreenHeader(
                    title = Dates.relativeDay(state.date, state.today),
                    subtitle = if (state.isToday) Dates.long(state.date) else Dates.longWithYear(state.date),
                ) {
                    IconButton(onClick = nav.openHistory) { Icon(Icons.Rounded.CalendarMonth, stringResource(R.string.today_history)) }
                    ProfileSwitcherButton()
                    IconButton(onClick = nav.openSettings) { Icon(Icons.Rounded.Settings, stringResource(R.string.action_settings)) }
                }
            }
            if (state.hasMedications) {
                item { WeekStrip(state.week, state.date, state.today, onSelect = vm::select) }
                item { RingLegend(Modifier.padding(horizontal = 16.dp)) }
                if (!state.isToday) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                            AssistChip(
                                onClick = { vm.select(state.today) },
                                label = { Text(stringResource(R.string.back_to_today)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            )
                        }
                    }
                }
            }

            if (!state.loading && !state.hasMedications) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Schedule,
                        title = stringResource(R.string.empty_title),
                        message = stringResource(R.string.empty_body),
                        action = {
                            Button(onClick = onAddMedication) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_add_medication))
                            }
                        },
                    )
                }
                return@LazyColumn
            }

            if (state.hasMedications && state.sections.isNotEmpty()) {
                item(key = "adherence") { AdherenceCard(state, onTake = { onTake(it) }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            }
            if (notices.isNotEmpty()) {
                item(key = "notices") { NoticeStrip(notices, Modifier.padding(horizontal = 16.dp, vertical = 6.dp).animateItem()) }
            }
            // Resumen de la semana: los domingos, hasta que se cierra.
            if (state.isToday && state.today.dayOfWeek == DayOfWeek.SUNDAY && state.week7.expected > 0 && summaryClosedOn != state.today.toEpochDay()) {
                item(key = "week_summary") {
                    WeekSummaryCard(
                        week = state.week7,
                        previous = state.previousWeek7,
                        onClose = {
                            summaryClosedOn = state.today.toEpochDay()
                            prefs.edit { putLong(KEY_WEEK_SUMMARY_CLOSED, state.today.toEpochDay()) }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).animateItem(),
                    )
                }
            }

            if (state.hasMedications && state.sections.isEmpty() && state.asNeeded.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Celebration,
                        title = stringResource(R.string.no_doses_title),
                        message = stringResource(R.string.no_doses_body),
                    )
                }
            }

            val canLog = !state.date.isAfter(state.today)
            state.sections.forEach { (period, items) ->
                item(key = "header_${period.name}") {
                    val done = items.count { it.state == DoseState.TAKEN }
                    // Solo tomas atrasadas, perdidas o que vencen pronto: nunca registrar por adelantado las de la noche.
                    val open =
                        items.filter {
                            it.state == DoseState.LATE || it.state == DoseState.MISSED ||
                                (it.state == DoseState.PENDING && !it.dose.dateTime.isAfter(state.now.plusMinutes(TAKE_ALL_WINDOW_MINUTES)))
                        }
                    SectionTitle(
                        title = period.label(),
                        icon = period.icon(),
                        trailing = stringResource(R.string.section_count, done, items.size),
                        modifier = Modifier.padding(top = 12.dp).animateItem(),
                        action =
                            if (canLog && open.size >= 2) {
                                { TextButton(onClick = { onTake(open) }) { Text(stringResource(R.string.take_all), maxLines = 1) } }
                            } else {
                                null
                            },
                    )
                }
                items(items, key = { "${it.dose.key}" }) { item ->
                    val logged = item.state == DoseState.TAKEN || item.state == DoseState.SKIPPED
                    SwipeToLog(
                        enabled = canLog && !logged,
                        onTake = { onTake(listOf(item)) },
                        onSkip = { skip(item) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem(),
                    ) {
                        DoseCard(
                            item = item,
                            canLog = canLog,
                            onTake = { onTake(listOf(item)) },
                            onSkip = { skip(item) },
                            onUndo = { undo(item) },
                        )
                    }
                }
            }

            if (state.asNeeded.isNotEmpty()) {
                item(key = "prn_header") {
                    SectionTitle(title = stringResource(R.string.prn_title), icon = Icons.AutoMirrored.Rounded.HelpOutline, modifier = Modifier.padding(top = 12.dp))
                }
                items(state.asNeeded, key = { "prn_${it.medication.id}" }) { item ->
                    AsNeededCard(
                        item = item,
                        canLog = state.isToday,
                        onLog = { if (item.atMax) maxWarning = item else logAsNeeded(item) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem(),
                    )
                }
            }
        }
    }

    milestone?.let { days -> MilestoneDialog(days, onDismiss = { milestone = null }) }

    maxWarning?.let { item ->
        AlertDialog(
            onDismissRequest = { maxWarning = null },
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null) },
            title = { Text(stringResource(R.string.prn_max_title)) },
            text = { Text(pluralStringResource(R.plurals.prn_max_body, item.taken.size, item.taken.size, item.medication.maxDailyDoses ?: 0)) },
            confirmButton = {
                TextButton(onClick = {
                    logAsNeeded(item)
                    maxWarning = null
                }) { Text(stringResource(R.string.prn_max_log_anyway)) }
            },
            dismissButton = { TextButton(onClick = { maxWarning = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

private fun DayPeriod.icon(): ImageVector =
    when (this) {
        DayPeriod.MORNING -> Icons.Rounded.WbSunny
        DayPeriod.AFTERNOON -> Icons.Rounded.WbTwilight
        DayPeriod.NIGHT -> Icons.Rounded.Bedtime
    }

/** Siete días con un anillo de adherencia cada uno. */
@Composable
private fun WeekStrip(week: List<DaySummary>, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val status = AppTheme.status
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        week.forEachIndexed { index, day ->
            val isSelected = day.date == selected
            val background by animateColorAsState(if (isSelected) scheme.primaryContainer else scheme.surface, label = "dayBg")
            val fraction = day.stats.fraction
            val ringColor =
                when {
                    day.stats.expected == 0 -> scheme.outlineVariant
                    fraction >= 0.999f -> status.success
                    fraction >= 0.5f -> status.warning
                    else -> scheme.error
                }
            val target = if (day.stats.expected == 0) 0f else fraction
            val ring = remember { Animatable(0f) }
            LaunchedEffect(target) {
                val first = ring.value == 0f
                ring.animateTo(target, tween(durationMillis = 700, delayMillis = if (first) 120 + index * 55 else 0, easing = FastOutSlowInEasing))
            }
            val sweep = ring.value
            Column(
                modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium).background(background).clickable { onSelect(day.date) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FitText(
                    Dates.weekdayShort(day.date.dayOfWeek),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    val track = scheme.surfaceContainerHighest
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 3.5.dp.toPx()
                        val inset = stroke / 2
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                        if (sweep > 0f) drawArc(ringColor, -90f, 360f * sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                    Text(
                        day.date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (day.date == today) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun DoseCard(
    item: DoseItem,
    canLog: Boolean,
    onTake: () -> Unit,
    onSkip: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val med = item.dose.medication
    val status = AppTheme.status
    val scheme = MaterialTheme.colorScheme
    val done = item.state == DoseState.TAKEN || item.state == DoseState.SKIPPED
    var menu by remember { mutableStateOf(false) }
    val container by animateColorAsState(
        when (item.state) {
            DoseState.TAKEN -> lerp(scheme.surfaceContainerLow, status.successContainer, 0.45f)
            DoseState.LATE -> lerp(scheme.surfaceContainerLow, scheme.errorContainer, 0.35f)
            DoseState.MISSED -> lerp(scheme.surfaceContainerLow, scheme.errorContainer, 0.18f)
            else -> scheme.surfaceContainerLow
        },
        tween(durationMillis = 400),
        label = "doseCard",
    )
    val contentAlpha by animateFloatAsState(if (done) 0.72f else 1f, label = "doseAlpha")

    Surface(color = container, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            // Fila 1: identidad del medicamento a todo el ancho (solo comparte espacio con el menú).
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon, modifier = Modifier.alpha(contentAlpha))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).alpha(contentAlpha)) {
                    Text(med.displayName(), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val detail =
                        buildString {
                            append(Quantities.withUnit(item.dose.amount, med.form))
                            if (med.instructions.isNotBlank()) append(" · ${med.instructions}")
                        }
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (canLog) {
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more), tint = scheme.onSurfaceVariant)
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (done) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.menu_undo)) }, onClick = {
                                    menu = false
                                    onUndo()
                                })
                            } else {
                                DropdownMenuItem(text = { Text(stringResource(R.string.menu_take)) }, onClick = {
                                    menu = false
                                    onTake()
                                })
                                DropdownMenuItem(text = { Text(stringResource(R.string.menu_skip)) }, onClick = {
                                    menu = false
                                    onSkip()
                                })
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            // Fila 2: hora y estado (pasan a otra línea si no caben) y la acción principal.
            Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(color = scheme.secondaryContainer, shape = CircleShape) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(Dates.time(item.dose.time), style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer, maxLines = 1, softWrap = false)
                        }
                    }
                    AnimatedVisibility(
                        visible = item.state != DoseState.PENDING,
                        enter = fadeIn() + scaleIn(initialScale = 0.8f),
                        exit = fadeOut() + scaleOut(targetScale = 0.8f),
                    ) {
                        when (item.state) {
                            DoseState.TAKEN -> {
                                val at = item.log?.actionAt?.atZone(ZoneId.systemDefault())?.toLocalTime()
                                StatusPill(
                                    text = stringResource(R.string.state_taken, at?.let { Dates.time(it) }.orEmpty()).trim(),
                                    container = status.successContainer,
                                    content = status.onSuccessContainer,
                                    icon = Icons.Rounded.Check,
                                )
                            }
                            DoseState.SKIPPED ->
                                StatusPill(stringResource(R.string.state_skipped), scheme.surfaceContainerHighest, scheme.onSurfaceVariant, icon = Icons.Rounded.DoNotDisturbOn)
                            DoseState.MISSED ->
                                StatusPill(stringResource(R.string.state_missed), scheme.surfaceContainerHighest, scheme.error, icon = Icons.Rounded.WarningAmber)
                            else ->
                                StatusPill(stringResource(R.string.state_late), scheme.errorContainer, scheme.onErrorContainer, icon = Icons.Rounded.AccessAlarm)
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (canLog) DoseAction(item.state, onTake)
            }
        }
    }
}

@Composable
private fun AsNeededCard(item: AsNeededItem, canLog: Boolean, onLog: () -> Unit, modifier: Modifier = Modifier) {
    val med = item.medication
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(med.displayName(), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val detail =
                        buildString {
                            append(Quantities.withUnit(med.doseAmount, med.form))
                            if (med.instructions.isNotBlank()) append(" · ${med.instructions}")
                        }
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val max = med.maxDailyDoses
                    val count =
                        if (max != null) stringResource(R.string.prn_count_max, item.taken.size, max) else stringResource(R.string.prn_count, item.taken.size)
                    Text(count, style = MaterialTheme.typography.labelLarge, color = if (item.atMax) scheme.error else scheme.onSurface)
                    val last = item.taken.lastOrNull()
                    Text(
                        if (last != null) stringResource(R.string.prn_last, Dates.time(java.time.LocalTime.of(last.minuteOfDay / 60, last.minuteOfDay % 60))) else stringResource(R.string.prn_never),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (canLog) {
                    FilledTonalButton(onClick = onLog) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.prn_log), maxLines = 1)
                    }
                }
            }
        }
    }
}
