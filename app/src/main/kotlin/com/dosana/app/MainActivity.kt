package com.dosana.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.dosana.app.data.prefs.AppPalette
import com.dosana.app.data.prefs.AppSettings
import com.dosana.app.ui.onboarding.OnboardingScreen
import com.dosana.app.ui.DosanaRoot
import com.dosana.app.ui.StartDestination
import com.dosana.app.ui.theme.DosanaTheme
import com.dosana.app.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var requested by mutableStateOf<StartDestination?>(null)

    /** La pantalla de inicio se mantiene hasta que se leen los ajustes y los medicamentos. */
    @Volatile private var contentReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Tope de seguridad: si algo demora, la app se muestra igual.
        val shownAt = SystemClock.uptimeMillis()
        splash.setKeepOnScreenCondition { !contentReady && SystemClock.uptimeMillis() - shownAt < 2_500 }
        splash.setOnExitAnimationListener { provider ->
            val reduceMotion = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            if (reduceMotion) {
                provider.remove()
                return@setOnExitAnimationListener
            }
            // El logo crece un poco mientras la pantalla de inicio se desvanece.
            runCatching { provider.iconView }.getOrNull()?.animate()?.scaleX(1.25f)?.scaleY(1.25f)?.setDuration(320L)?.start()
            provider.view.animate().alpha(0f).setDuration(320L).withEndAction { provider.remove() }.start()
        }
        val container = (application as DosanaApp).container
        requested = destinationFrom(intent)
        setContent {
            val loaded by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val medicationCount by container.db.medicationDao().observeCount().collectAsStateWithLifecycle(initialValue = null)
            val pro by container.pro.state.collectAsStateWithLifecycle()
            val settings = loaded ?: AppSettings()
            // Íconos de la barra de estado claros u oscuros según el tema de la app, no el del sistema.
            val dark = isAppInDarkTheme(settings.themeMode)
            DisposableEffect(dark) {
                val style =
                    if (dark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            // Las paletas adicionales son de Dosana Pro; sin Pro se usa la de la marca.
            val palette =
                if (pro.isPro || settings.palette == AppPalette.DOSANA || settings.palette == AppPalette.DYNAMIC) settings.palette else AppPalette.DOSANA
            DosanaTheme(themeMode = settings.themeMode, palette = palette, amoled = settings.amoled) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                    if (loaded != null && medicationCount != null) SideEffect { contentReady = true }
                    when {
                        // Mientras carga sigue la pantalla de inicio: así la bienvenida no parpadea a quien ya usa la app.
                        loaded == null || medicationCount == null -> Unit
                        !settings.onboardingDone && medicationCount == 0 ->
                            OnboardingScreen(onFinish = { lifecycleScope.launch { container.settings.setOnboardingDone() } })
                        else -> DosanaRoot(requestedDestination = requested, onDestinationHandled = { requested = null })
                    }
                }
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
        val container = (application as DosanaApp).container
        lifecycleScope.launch { container.reminders.reconcile() }
    }

    private fun destinationFrom(intent: Intent?): StartDestination? =
        when (intent?.getStringExtra(EXTRA_DESTINATION)) {
            DESTINATION_PILLS -> StartDestination.PILLS
            DESTINATION_TODAY -> StartDestination.TODAY
            DESTINATION_HEALTH -> StartDestination.HEALTH
            else -> null
        }

    companion object {
        const val EXTRA_DESTINATION = "destination"
        const val DESTINATION_PILLS = "pills"
        const val DESTINATION_TODAY = "today"
        const val DESTINATION_HEALTH = "health"
    }
}
