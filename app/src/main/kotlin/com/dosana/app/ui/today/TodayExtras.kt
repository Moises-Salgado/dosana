package com.dosana.app.ui.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dosana.app.R
import com.dosana.app.domain.AdherenceStats
import com.dosana.app.ui.theme.AppTheme
import com.dosana.app.ui.theme.Figtree
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.abs

/** Qué significa el color de cada anillo de la semana. */
@Composable
internal fun RingLegend(modifier: Modifier = Modifier) {
    val status = AppTheme.status
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            status.success to R.string.legend_complete,
            status.warning to R.string.legend_partial,
            scheme.error to R.string.legend_low,
        ).forEach { (color, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(10.dp)) {
                    val stroke = 2.dp.toPx()
                    drawCircle(color, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
                }
                Spacer(Modifier.width(5.dp))
                Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** Resumen de los domingos: adherencia de los últimos 7 días comparada con la semana anterior. */
@Composable
internal fun WeekSummaryCard(week: AdherenceStats, previous: AdherenceStats, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val status = AppTheme.status
    val percent = week.percent ?: 0
    val diff = previous.percent?.let { percent - it }
    Surface(color = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Insights, contentDescription = null, modifier = Modifier.padding(top = 2.dp).size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.week_summary_title), style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$percent %", style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Figtree, fontWeight = FontWeight.ExtraBold), maxLines = 1)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        pluralStringResource(R.plurals.week_summary_doses, week.expected, week.taken, week.expected),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                if (diff != null) {
                    val (icon, color, text) =
                        when {
                            diff > 0 -> Triple(Icons.AutoMirrored.Rounded.TrendingUp, status.success, stringResource(R.string.week_better, diff))
                            diff < 0 -> Triple(Icons.AutoMirrored.Rounded.TrendingDown, scheme.error, stringResource(R.string.week_worse, abs(diff)))
                            else -> Triple(Icons.AutoMirrored.Rounded.TrendingFlat, scheme.onSecondaryContainer, stringResource(R.string.week_same))
                        }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
                    }
                }
            }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.week_summary_close)) }
        }
    }
}

/** Logro de racha: el trofeo entra con un rebote y una vibración de festejo. */
@Composable
internal fun MilestoneDialog(days: Int, onDismiss: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val scale = remember { Animatable(0.2f) }
    val tilt = remember { Animatable(-18f) }
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        launch { scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 320f)) }
        tilt.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 200f))
    }
    val gold = Color(0xFFFFB300)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = gold,
                    modifier =
                        Modifier.size(64.dp).graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                            rotationZ = tilt.value
                        },
                )
            }
        },
        title = { Text(pluralStringResource(R.plurals.milestone_title, days, days)) },
        text = { Text(pluralStringResource(R.plurals.milestone_body, days, days)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.milestone_ok)) } },
    )
}
