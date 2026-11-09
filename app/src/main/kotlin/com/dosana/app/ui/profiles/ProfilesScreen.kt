package com.dosana.app.ui.profiles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dosana.app.R
import com.dosana.app.billing.ProFeature
import com.dosana.app.data.db.Profile
import com.dosana.app.ui.LocalNavActions
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.StatusPill
import com.dosana.app.ui.theme.AppTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(onBack: () -> Unit) {
    val container = appContainer()
    val nav = LocalNavActions.current
    val profiles by container.profiles.observeProfiles().collectAsStateWithLifecycle(emptyList())
    val active by container.profiles.observeActive().collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Profile?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Profile?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profiles_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } },
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (container.pro.has(ProFeature.CAREGIVER)) adding = true else nav.openPro() },
                icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                text = { Text(stringResource(R.string.profile_add)) },
            )
        },
    ) { inner ->
        LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    stringResource(R.string.profiles_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
            items(profiles, key = { it.id }) { profile ->
                val isActive = profile.id == active?.id
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().animateItem().clickable { scope.launch { container.profiles.switchTo(profile.id) } },
                ) {
                    Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(profile, 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(profile.displayName(), style = MaterialTheme.typography.titleMedium)
                            if (isActive) {
                                StatusPill(
                                    stringResource(R.string.profiles_active),
                                    AppTheme.status.successContainer,
                                    AppTheme.status.onSuccessContainer,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            } else {
                                Text(stringResource(R.string.profiles_switch), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(onClick = { editing = profile }) { Icon(Icons.Rounded.Edit, stringResource(R.string.action_edit)) }
                        if (profiles.size > 1) {
                            IconButton(onClick = { deleting = profile }) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.action_delete)) }
                        }
                    }
                }
            }
        }
    }

    editing?.let { profile ->
        ProfileDialog(
            title = stringResource(R.string.action_edit),
            initialName = profile.name,
            initialColor = profile.colorIndex,
            onDismiss = { editing = null },
            onSave = { name, color ->
                scope.launch { container.profiles.update(profile.copy(name = name, colorIndex = color)) }
                editing = null
            },
        )
    }
    if (adding) {
        ProfileDialog(
            title = stringResource(R.string.profile_new_title),
            initialName = "",
            initialColor = profiles.size,
            onDismiss = { adding = false },
            onSave = { name, color ->
                scope.launch { container.profiles.create(name, color) }
                adding = false
            },
        )
    }
    deleting?.let { profile ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.profiles_delete_title, profile.displayName())) },
            text = { Text(stringResource(R.string.profiles_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { container.profiles.delete(profile.id) }
                    deleting = null
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
