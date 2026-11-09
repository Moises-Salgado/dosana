package com.dosana.app.ui.pro

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dosana.app.BuildConfig
import com.dosana.app.R
import com.dosana.app.ui.appContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProScreen(onBack: () -> Unit) {
    val container = appContainer()
    val state by container.pro.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.pro_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } },
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.surface),
            )
        },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))).padding(24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(40.dp))
                    Text(stringResource(R.string.pro_title), style = MaterialTheme.typography.headlineMedium, color = scheme.onPrimary)
                    Text(stringResource(R.string.pro_tagline), style = MaterialTheme.typography.titleMedium, color = scheme.onPrimary.copy(alpha = 0.9f))
                }
            }
            Feature(Icons.Rounded.Groups, R.string.pro_caregiver, R.string.pro_caregiver_desc)
            Feature(Icons.Rounded.Insights, R.string.pro_insights, R.string.pro_insights_desc)
            Feature(Icons.Rounded.PictureAsPdf, R.string.pro_pdf, R.string.pro_pdf_desc)
            Feature(Icons.Rounded.Lock, R.string.pro_backup, R.string.pro_backup_desc)
            Feature(Icons.Rounded.Palette, R.string.pro_palettes, R.string.pro_palettes_desc)
            Surface(color = scheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.pro_free_title), style = MaterialTheme.typography.titleSmall, color = scheme.primary)
                    Text(stringResource(R.string.pro_free_desc), style = MaterialTheme.typography.bodyMedium)
                }
            }
            when {
                state.isPro -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = scheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.pro_owned), style = MaterialTheme.typography.titleMedium)
                    }
                    if (BuildConfig.DEBUG) Text(stringResource(R.string.pro_debug), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                state.price != null ->
                    Button(onClick = { (context as? Activity)?.let(container.pro::purchase) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.pro_buy, state.price!!))
                    }
                else -> Text(stringResource(R.string.pro_unavailable), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            if (!state.isPro) TextButton(onClick = { container.pro.restore() }) { Text(stringResource(R.string.pro_restore)) }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: Int, description: Int) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
