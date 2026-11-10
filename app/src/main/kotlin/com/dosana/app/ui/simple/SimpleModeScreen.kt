package com.dosana.app.ui.simple

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.domain.Dates
import com.dosana.app.domain.DoseItem
import com.dosana.app.domain.DoseState
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.displayName
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.PillBadge
import com.dosana.app.ui.theme.AppTheme
import com.dosana.app.ui.theme.Figtree
import com.dosana.app.ui.today.AnimatedCheck
import com.dosana.app.ui.today.TAKE_ALL_WINDOW_MINUTES
import com.dosana.app.ui.today.TodayViewModel
import kotlinx.coroutines.launch

private val BigName = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp)
private val RowName = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp)
private val BigTime = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 50.sp, fontFeatureSettings = "tnum")

/**
 * Modo simple para adultos mayores: solo las tomas de hoy, con letra y botones grandes.
 * Solo se pueden registrar las tomas atrasadas o que vencen pronto (nada por adelantado).
 * Para salir hay que mantener presionado "Salir", así no se sale por error.
 */
@Composable
fun SimpleModeScreen(onExit: () -> Unit) {
    val container = appContainer()
    val vm: TodayViewModel = viewModel { TodayViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val resources = LocalResources.current
    val undoLabel = stringResource(R.string.action_undo)
    val exitHint = stringResource(R.string.simple_exit_hint)

    val items = state.sections.flatMap { it.second }
    fun canTake(item: DoseItem) =
        item.state == DoseState.LATE ||
            (item.state == DoseState.PENDING && !item.dose.dateTime.isAfter(state.now.plusMinutes(TAKE_ALL_WINDOW_MINUTES)))
    val hero = items.firstOrNull { it.state == DoseState.LATE } ?: items.firstOrNull { it.state == DoseState.PENDING }

    fun take(item: DoseItem) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        vm.takeAll(listOf(item))
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result =
                snackbar.showSnackbar(
                    resources.getString(R.string.snack_taken_one, item.dose.medication.name),
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
            if (result == SnackbarResult.ActionPerformed) vm.undoAll(listOf(item.dose.key))
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0)) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner).windowInsetsPadding(WindowInsets.safeDrawing),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Header(
                    title = Dates.relativeDay(state.date, state.today),
                    subtitle = Dates.long(state.date),
                    onExit = onExit,
                    onHint = {
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(exitHint)
                        }
                    },
                )
            }
            if (state.loading) return@LazyColumn
            item {
                when {
                    hero != null -> HeroCard(hero, canTake(hero)) { take(hero) }
                    items.isNotEmpty() -> DoneCard()
                    else -> MessageCard(stringResource(R.string.simple_nothing))
                }
            }
            if (items.size > 1 || (items.size == 1 && hero == null)) {
                item { Text(stringResource(R.string.simple_today), style = MaterialTheme.typography.headlineSmall) }
                items(items, key = { "${it.dose.key}" }) { item ->
                    // La toma destacada arriba ya tiene su botón: en la lista no se repite.
                    DoseRow(item, canTake(item) && item.dose.key != hero?.dose?.key, Modifier.animateItem()) { take(item) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Header(title: String, subtitle: String, onExit: () -> Unit, onHint: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displaySmall)
            Text(subtitle, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        val exitLabel = stringResource(R.string.simple_exit)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CircleShape,
            modifier =
                Modifier
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = onHint,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onExit()
                        },
                    ).semantics { onLongClick(label = exitLabel) { onExit(); true } },
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(exitLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

/** La próxima toma (o la atrasada) en grande, con el botón TOMAR cuando corresponde. */
@Composable
private fun HeroCard(item: DoseItem, canTake: Boolean, onTake: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val late = item.state == DoseState.LATE
    val container = if (late) scheme.errorContainer else scheme.primaryContainer
    val content = if (late) scheme.onErrorContainer else scheme.onPrimaryContainer
    val med = item.dose.medication
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(
                    when {
                        late -> R.string.simple_late
                        canTake -> R.string.simple_now
                        else -> R.string.simple_next
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(Dates.time(item.dose.time), style = BigTime)
            Spacer(Modifier.height(12.dp))
            PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon, size = 88.dp)
            Spacer(Modifier.height(12.dp))
            Text(med.displayName(), style = BigName, textAlign = TextAlign.Center)
            val detail = Quantities.withUnit(item.dose.amount, med.form) + (med.instructions.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
            Text(detail, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (canTake) {
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onTake,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = ButtonDefaults.buttonColors(containerColor = if (late) scheme.error else scheme.primary, contentColor = if (late) scheme.onError else scheme.onPrimary),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.simple_take), style = MaterialTheme.typography.headlineMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DoneCard() {
    val status = AppTheme.status
    Surface(color = status.successContainer, contentColor = status.onSuccessContainer, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(96.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                Surface(color = status.success, shape = CircleShape, modifier = Modifier.size(96.dp)) {}
                AnimatedCheck(color = status.onSuccess, animate = true, modifier = Modifier.size(56.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.simple_all_done), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(stringResource(R.string.simple_all_done_body), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun MessageCard(text: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp).fillMaxWidth())
    }
}

/** Una toma del día: ícono, nombre y hora grandes; debajo, el botón TOMAR o "Tomada ✓". */
@Composable
private fun DoseRow(item: DoseItem, canTake: Boolean, modifier: Modifier = Modifier, onTake: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val status = AppTheme.status
    val med = item.dose.medication
    val container =
        when (item.state) {
            DoseState.TAKEN -> lerp(scheme.surfaceContainerLow, status.successContainer, 0.5f)
            DoseState.LATE -> lerp(scheme.surfaceContainerLow, scheme.errorContainer, 0.45f)
            else -> scheme.surfaceContainerLow
        }
    Surface(color = container, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon, size = 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(med.displayName(), style = RowName, maxLines = 2)
                    Text(
                        Dates.time(item.dose.time) + " · " + Quantities.withUnit(item.dose.amount, med.form),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (item.state == DoseState.TAKEN) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.CheckCircle, contentDescription = stringResource(R.string.simple_taken), tint = status.success, modifier = Modifier.size(40.dp))
                }
            }
            if (canTake) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onTake, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), shape = MaterialTheme.shapes.large) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.simple_take), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                }
            }
        }
    }
}
