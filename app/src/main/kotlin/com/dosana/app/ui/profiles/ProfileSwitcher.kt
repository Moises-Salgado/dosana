package com.dosana.app.ui.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dosana.app.R
import com.dosana.app.billing.ProFeature
import com.dosana.app.data.db.Profile
import com.dosana.app.ui.LocalNavActions
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.pillColor
import com.dosana.app.ui.theme.AppTheme
import kotlinx.coroutines.launch

/** Nombre visible del perfil ("Yo" si no tiene nombre). */
@Composable
fun Profile.displayName(): String = name.ifBlank { stringResource(R.string.profile_default_name) }

@Composable
fun ProfileAvatar(profile: Profile?, size: Dp = 36.dp, modifier: Modifier = Modifier) {
    val color = pillColor(AppTheme.status.pillColors, profile?.colorIndex ?: 0)
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
    ) {
        val initial = profile?.name?.trim()?.firstOrNull()?.uppercase()
        if (initial == null) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.6f))
        } else {
            Text(initial, color = color, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
        }
    }
}

/** Botón con el avatar del perfil activo; abre el selector de perfiles. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSwitcherButton() {
    val container = appContainer()
    val nav = LocalNavActions.current
    val profiles by container.profiles.observeProfiles().collectAsStateWithLifecycle(emptyList())
    val active by container.profiles.observeActive().collectAsStateWithLifecycle(null)
    val pro by container.pro.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }

    val switchLabel = stringResource(R.string.profile_switch_desc)
    IconButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = switchLabel }) {
        ProfileAvatar(active, 32.dp, Modifier.border(2.dp, MaterialTheme.colorScheme.surface, CircleShape))
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.padding(bottom = 16.dp).navigationBarsPadding()) {
                Text(
                    stringResource(R.string.profile_switch_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                profiles.forEach { profile ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch { container.profiles.switchTo(profile.id) }
                                open = false
                            }.padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileAvatar(profile, 40.dp)
                        Spacer(Modifier.width(16.dp))
                        Text(profile.displayName(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (profile.id == active?.id) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                SheetAction(Icons.Rounded.PersonAdd, stringResource(R.string.profile_add), showPro = !pro.isPro && profiles.isNotEmpty()) {
                    open = false
                    if (profiles.isNotEmpty() && !container.pro.has(ProFeature.CAREGIVER)) nav.openPro() else adding = true
                }
                SheetAction(Icons.Rounded.ManageAccounts, stringResource(R.string.profile_manage)) {
                    open = false
                    nav.openProfiles()
                }
            }
        }
    }
    if (adding) {
        ProfileDialog(
            title = stringResource(R.string.profile_new_title),
            initialName = "",
            initialColor = profiles.size % AppTheme.status.pillColors.size,
            onDismiss = { adding = false },
            onSave = { name, color ->
                scope.launch { container.profiles.create(name, color) }
                adding = false
            },
        )
    }
}

@Composable
private fun SheetAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, showPro: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (showPro) ProBadge()
    }
}

@Composable
fun ProBadge() {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer, shape = CircleShape) {
        Text(
            stringResource(R.string.pro_badge),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** Diálogo para crear o editar un perfil: nombre y color. */
@Composable
fun ProfileDialog(
    title: String,
    initialName: String,
    initialColor: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var color by rememberSaveable { mutableIntStateOf(initialColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.profile_name_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTheme.status.pillColors.forEachIndexed { index, c ->
                        ColorChoice(c, selected = color == index) { color = index }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, color) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ColorChoice(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color)
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}
