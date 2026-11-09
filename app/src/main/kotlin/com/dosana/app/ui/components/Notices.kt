package com.dosana.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dosana.app.R

/** Un aviso de la franja de Hoy (permisos, stock, confiabilidad). */
data class Notice(
    val key: String,
    val icon: ImageVector,
    val title: String,
    val message: String,
    val container: Color,
    val content: Color,
    val actionLabel: String,
    val onAction: () -> Unit,
    /** Los críticos (sin notificaciones) abren la franja desplegada. */
    val critical: Boolean = false,
)

/**
 * Todos los avisos en una sola franja compacta: muestra el más importante y "+N avisos más";
 * al tocarla se despliegan las explicaciones y sus botones. Así no empujan las tomas hacia abajo.
 */
@Composable
fun NoticeStrip(notices: List<Notice>, modifier: Modifier = Modifier) {
    if (notices.isEmpty()) return
    val first = notices.first()
    var expanded by rememberSaveable(notices.map { it.key }) { mutableStateOf(notices.any { it.critical }) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "noticeChevron")
    Surface(color = first.container, contentColor = first.content, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = stringResource(if (expanded) R.string.notices_hide else R.string.notices_show)) { expanded = !expanded }
                        .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(first.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(first.title, style = MaterialTheme.typography.titleSmall)
                    if (notices.size > 1) {
                        Text(
                            pluralStringResource(R.plurals.notices_more, notices.size - 1, notices.size - 1),
                            style = MaterialTheme.typography.bodySmall,
                            color = first.content.copy(alpha = 0.8f),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.rotate(rotation))
            }
            AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column {
                    notices.forEachIndexed { index, notice ->
                        if (index > 0) {
                            HorizontalDivider(color = first.content.copy(alpha = 0.14f), modifier = Modifier.padding(horizontal = 16.dp))
                            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(notice.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(notice.title, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                        Text(
                            notice.message,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 50.dp, end = 16.dp, top = if (index > 0) 2.dp else 0.dp),
                        )
                        TextButton(onClick = notice.onAction, modifier = Modifier.align(Alignment.End).padding(end = 8.dp)) {
                            Text(notice.actionLabel, maxLines = 1, color = first.content)
                        }
                    }
                }
            }
        }
    }
}
