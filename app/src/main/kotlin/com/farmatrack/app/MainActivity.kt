package com.farmatrack.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.farmatrack.app.data.prefs.AppSettings
import com.farmatrack.app.ui.FarmaTrackRoot
import com.farmatrack.app.ui.StartDestination
import com.farmatrack.app.ui.theme.FarmaTrackTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var requested by mutableStateOf<StartDestination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as FarmaTrackApp).container
        requested = destinationFrom(intent)
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            FarmaTrackTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
                FarmaTrackRoot(requestedDestination = requested, onDestinationHandled = { requested = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        destinationFrom(intent)?.let { requested = it }
    }

    override fun onResume() {
        super.onResume()
        // Al volver a la app (p. ej. tras conceder permisos) se recalcula la próxima alarma.
        val container = (application as FarmaTrackApp).container
        lifecycleScope.launch { container.reminders.reconcile() }
    }

    private fun destinationFrom(intent: Intent?): StartDestination? =
        when (intent?.getStringExtra(EXTRA_DESTINATION)) {
            DESTINATION_PILLS -> StartDestination.PILLS
            DESTINATION_TODAY -> StartDestination.TODAY
            else -> null
        }

    companion object {
        const val EXTRA_DESTINATION = "destination"
        const val DESTINATION_PILLS = "pills"
        const val DESTINATION_TODAY = "today"
    }
}
