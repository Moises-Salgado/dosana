package com.dosana.app.ui.history

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.AppContainer
import com.dosana.app.R
import com.dosana.app.domain.Adherence
import com.dosana.app.domain.AdherenceStats
import com.dosana.app.domain.Dates
import com.dosana.app.domain.Schedule
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.FitText
import com.dosana.app.ui.components.ProgressBar
import com.dosana.app.ui.theme.AppTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

data class HistoryUiState(
    val month: YearMonth = YearMonth.now(),
    val today: LocalDate = LocalDate.now(),
    val days: Map<LocalDate, AdherenceStats> = emptyMap(),
    val monthStats: AdherenceStats = AdherenceStats.EMPTY,
    /** Días seguidos con todas las tomas, terminando hoy (o ayer si hoy aún no se completa). */
    val streak: Int = 0,
    /** Racha más larga de los últimos meses: decide qué logros están ganados. */
    val best: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val container: AppContainer) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now(container.clock()))

    val state: StateFlow<HistoryUiState> =
        combine(month, container.settings.activeProfileId) { m, profile -> m to profile }
            .flatMapLatest { (m, profile) ->
                val today = LocalDate.now(container.clock())
                val from = minOf(m.atDay(1), today.minusDays(Adherence.STREAK_WINDOW_DAYS))
                combine(
                    container.treatment.observeMedications(profile),
                    container.treatment.observeLogs(from, maxOf(m.atEndOfMonth(), today)),
                ) { meds, logs ->
                    val now = LocalDateTime.now(container.clock())
                    val zone = container.clock().zone
                    val scheduled = meds.filter { !Schedule.isAsNeeded(it) }
                    val last = minOf(m.atEndOfMonth(), today)
                    val days =
                        generateSequence(m.atDay(1)) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }
                            .associateWith { Adherence.forRange(scheduled, logs, it, it, now, zone) }
                    HistoryUiState(
                        month = m,
                        today = today,
                        days = days,
                        monthStats = Adherence.forRange(scheduled, logs, m.atDay(1), last, now, zone),
                        streak = Adherence.streak(scheduled, logs, today, now, zone),
                        best = Adherence.bestStreak(scheduled, logs, today, now, zone),
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun previous() {
        month.value = month.value.minusMonths(1)
    }

    fun next() {
        if (month.value.isBefore(YearMonth.now(container.clock()))) month.value = month.value.plusMonths(1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: HistoryViewModel = viewModel { HistoryViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } },
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SummaryCard(state)
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = vm::previous) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.history_prev)) }
                        Text(
                            Dates.monthYear(state.month.atDay(1)).replaceFirstChar { it.titlecase() },
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        IconButton(onClick = vm::next, enabled = state.month.isBefore(YearMonth.from(state.today))) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.history_next))
                        }
                    }
                    AnimatedContent(
                        targetState = state.month,
                        transitionSpec = {
                            val forward = targetState.isAfter(initialState)
                            (slideInHorizontally(tween(250)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(250)))
                                .togetherWith(slideOutHorizontally(tween(200)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(150)))
                        },
                        label = "month",
                    ) { month ->
                        MonthGrid(month, state, onPick = { day ->
                            container.selectedDay.value = day
                            onBack()
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    Legend()
                }
            }
            Text(stringResource(R.string.history_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SummaryCard(state: HistoryUiState) {
    val s = state.monthStats
    Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s.expected == 0) {
                Text(stringResource(R.string.history_no_data), style = MaterialTheme.typography.titleMedium)
            } else {
                Text(stringResource(R.string.history_month_summary, s.percent ?: 0), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.history_month_doses, s.taken, s.expected), style = MaterialTheme.typography.bodyMedium)
                ProgressBar(fraction = s.fraction, color = MaterialTheme.colorScheme.primary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = AppTheme.status.warning, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (state.streak > 0) stringResource(R.string.history_streak, Dates.dayCount(state.streak)) else stringResource(R.string.history_streak_none),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Achievements(state.best)
        }
    }
}

/** Logros por racha: los ganados con color y trofeo; los que faltan, tenues. */
@Composable
private fun Achievements(best: Int) {
    val goals = listOf(3, 7, 14, 30, 60, 100)
    val gold = Color(0xFFFFB300)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.history_achievements), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            goals.forEach { days ->
                val won = best >= days
                Surface(
                    color = if (won) gold.copy(alpha = 0.22f) else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.06f),
                    shape = CircleShape,
                ) {
                    Row(Modifier.padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = if (won) gold else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            pluralStringResource(R.plurals.achievement_days, days, days),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (won) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (best > 0) Text(stringResource(R.string.history_best, Dates.dayCount(best)), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun dayColor(stats: AdherenceStats?): Color {
    val status = AppTheme.status
    return when {
        stats == null || stats.expected == 0 -> Color.Transparent
        stats.taken == stats.expected -> status.success
        stats.taken == 0 -> MaterialTheme.colorScheme.error
        else -> status.warning
    }
}

@Composable
private fun MonthGrid(month: YearMonth, state: HistoryUiState, onPick: (LocalDate) -> Unit) {
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1
    val cells = leading + month.lengthOfMonth()
    val rows = (cells + 6) / 7
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            DayOfWeek.entries.forEach { d ->
                FitText(
                    Dates.weekdayInitial(d),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        for (row in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (col in 0 until 7) {
                    val index = row * 7 + col - leading
                    if (index < 0 || index >= month.lengthOfMonth()) {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val day = month.atDay(index + 1)
                        val stats = state.days[day]
                        val future = day.isAfter(state.today)
                        val color = dayColor(stats)
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(MaterialTheme.shapes.small)
                                .background(if (color == Color.Transparent) MaterialTheme.colorScheme.surfaceContainerHigh else color.copy(alpha = 0.22f))
                                .then(if (day == state.today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small) else Modifier)
                                .clickable(enabled = !future) { onPick(day) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                (index + 1).toString(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (day == state.today) FontWeight.Bold else FontWeight.Medium,
                                color = if (future) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend() {
    val status = AppTheme.status
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
        listOf(
            status.success to R.string.history_legend_full,
            status.warning to R.string.history_legend_partial,
            MaterialTheme.colorScheme.error to R.string.history_legend_none,
        ).forEach { (color, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
