package com.dosana.app.ui.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dosana.app.R
import com.dosana.app.domain.DoseState
import com.dosana.app.ui.theme.AppTheme
import kotlinx.coroutines.launch

/**
 * Deslizar una toma: hacia el final la marca tomada y hacia el inicio la omite. Vibra al cruzar
 * el umbral; la tarjeta vuelve a su lugar ya con el nuevo estado. El menú ⋮ sigue ofreciendo
 * las mismas acciones para quien no puede deslizar.
 */
@Composable
internal fun SwipeToLog(
    enabled: Boolean,
    onTake: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        Box(modifier) { content() }
        return
    }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val swipe = rememberSwipeToDismissBoxState(positionalThreshold = { distance -> distance * 0.35f })
    val armed = swipe.targetValue != SwipeToDismissBoxValue.Settled
    LaunchedEffect(armed) {
        if (armed) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        backgroundContent = { SwipeBackground(swipe.dismissDirection, armed) },
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onTake()
                SwipeToDismissBoxValue.EndToStart -> onSkip()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            scope.launch { swipe.reset() }
        },
    ) {
        content()
    }
}

@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue, armed: Boolean) {
    val status = AppTheme.status
    val scheme = MaterialTheme.colorScheme
    val take = direction == SwipeToDismissBoxValue.StartToEnd
    val idle = if (take) status.successContainer else scheme.surfaceContainerHighest
    val strong = if (take) status.success else scheme.outline
    val container by animateColorAsState(if (armed) strong else idle, label = "swipeBg")
    val content by animateColorAsState(
        if (armed) {
            if (take) status.onSuccess else scheme.surface
        } else {
            if (take) status.onSuccessContainer else scheme.onSurfaceVariant
        },
        label = "swipeFg",
    )
    val iconScale by animateFloatAsState(if (armed) 1.2f else 1f, spring(dampingRatio = 0.45f), label = "swipeIcon")
    if (direction == SwipeToDismissBoxValue.Settled) return
    Row(
        modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(container).padding(horizontal = 24.dp),
        horizontalArrangement = if (take) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (take) Icons.Rounded.Check else Icons.Rounded.DoNotDisturbOn,
            contentDescription = null,
            tint = content,
            modifier = Modifier.scale(iconScale),
        )
        Spacer(Modifier.width(10.dp))
        Text(stringResource(if (take) R.string.take else R.string.swipe_skip), color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/**
 * Botón principal de una toma. Al tomarla, el botón se encoge hasta un círculo verde y dentro se
 * dibuja un ✓ (solo cuando el cambio ocurre en pantalla; al abrir, el ✓ aparece completo).
 */
@Composable
internal fun DoseAction(state: DoseState, onTake: () -> Unit) {
    val status = AppTheme.status
    val scheme = MaterialTheme.colorScheme
    if (state == DoseState.SKIPPED) {
        Spacer(Modifier.size(40.dp))
        return
    }
    val initial = remember { state }
    val done = state == DoseState.TAKEN
    val container by animateColorAsState(
        when (state) {
            DoseState.TAKEN -> status.success
            DoseState.LATE -> scheme.primary
            DoseState.MISSED -> Color.Transparent
            else -> scheme.secondaryContainer
        },
        tween(durationMillis = 280),
        label = "takeBg",
    )
    val content by animateColorAsState(
        when (state) {
            DoseState.TAKEN -> status.onSuccess
            DoseState.LATE -> scheme.onPrimary
            DoseState.MISSED -> scheme.primary
            else -> scheme.onSecondaryContainer
        },
        tween(durationMillis = 280),
        label = "takeFg",
    )
    Surface(
        onClick = onTake,
        enabled = !done,
        shape = CircleShape,
        color = container,
        contentColor = content,
        border = if (state == DoseState.MISSED) BorderStroke(1.dp, scheme.outline) else null,
        modifier = Modifier.height(40.dp),
    ) {
        AnimatedContent(
            targetState = done,
            transitionSpec = {
                (fadeIn(tween(180, delayMillis = 90)) togetherWith fadeOut(tween(90)))
                    .using(SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.62f, stiffness = 520f) })
            },
            contentAlignment = Alignment.Center,
            label = "takeMorph",
        ) { isDone ->
            if (isDone) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    AnimatedCheck(color = content, animate = initial != DoseState.TAKEN, modifier = Modifier.size(22.dp))
                }
            } else {
                Box(Modifier.fillMaxHeight().padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(if (state == DoseState.MISSED) R.string.log_dose else R.string.take),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** ✓ que se dibuja de un trazo. */
@Composable
internal fun AnimatedCheck(color: Color, animate: Boolean, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMillis = 380, delayMillis = 140, easing = FastOutSlowInEasing)) }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val full =
            Path().apply {
                moveTo(w * 0.16f, h * 0.53f)
                lineTo(w * 0.41f, h * 0.77f)
                lineTo(w * 0.86f, h * 0.27f)
            }
        val measure = PathMeasure().apply { setPath(full, false) }
        val drawn = Path()
        measure.getSegment(0f, measure.length * progress.value, drawn, true)
        drawPath(drawn, color, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
