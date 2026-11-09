package com.farmatrack.app.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.farmatrack.app.ui.doctor.DoctorScreen
import com.farmatrack.app.ui.effects.EffectsScreen
import com.farmatrack.app.ui.medication.MedicationEditorScreen
import com.farmatrack.app.ui.pills.PillsScreen
import com.farmatrack.app.ui.settings.SettingsScreen
import com.farmatrack.app.ui.today.TodayScreen
import kotlinx.serialization.Serializable

@Serializable object TodayRoute

@Serializable object PillsRoute

@Serializable object EffectsRoute

@Serializable object DoctorRoute

@Serializable object SettingsRoute

@Serializable data class MedicationEditorRoute(val id: Long = 0L)

private data class Tab(
    val route: Any,
    val label: String,
    val selected: ImageVector,
    val unselected: ImageVector,
)

private val tabs =
    listOf(
        Tab(TodayRoute, "Hoy", Icons.Rounded.Today, Icons.Outlined.Today),
        Tab(PillsRoute, "Pastillas", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
        Tab(EffectsRoute, "Efectos", Icons.Rounded.Healing, Icons.Outlined.Healing),
        Tab(DoctorRoute, "Doctor", Icons.Rounded.MedicalServices, Icons.Outlined.MedicalServices),
    )

/** Destinos que pueden pedir las notificaciones al abrir la app. */
enum class StartDestination { TODAY, PILLS }

@Composable
fun FarmaTrackRoot(
    requestedDestination: StartDestination?,
    onDestinationHandled: () -> Unit,
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBar = tabs.any { tab -> destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }

    LaunchedEffect(requestedDestination) {
        when (requestedDestination) {
            StartDestination.PILLS -> nav.switchTab(PillsRoute)
            StartDestination.TODAY -> nav.switchTab(TodayRoute)
            null -> Unit
        }
        if (requestedDestination != null) onDestinationHandled()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    tabs.forEach { tab ->
                        val selected = destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.switchTab(tab.route) },
                            icon = { Icon(if (selected) tab.selected else tab.unselected, contentDescription = null) },
                            label = { Text(tab.label, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = TodayRoute,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
        ) {
            composable<TodayRoute> {
                TodayScreen(
                    onAddMedication = { nav.navigate(MedicationEditorRoute()) },
                    onOpenSettings = { nav.navigate(SettingsRoute) },
                    onOpenPills = { nav.switchTab(PillsRoute) },
                )
            }
            composable<PillsRoute> {
                PillsScreen(
                    onAddMedication = { nav.navigate(MedicationEditorRoute()) },
                    onEditMedication = { nav.navigate(MedicationEditorRoute(it)) },
                )
            }
            composable<EffectsRoute> { EffectsScreen() }
            composable<DoctorRoute> { DoctorScreen(onOpenSettings = { nav.navigate(SettingsRoute) }) }
            composable<MedicationEditorRoute>(
                enterTransition = { slideInHorizontally { it / 3 } + fadeIn() },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { slideOutHorizontally { it / 3 } + fadeOut() },
            ) { entry ->
                val route = entry.toRoute<MedicationEditorRoute>()
                MedicationEditorScreen(medicationId = route.id, onClose = { nav.popBackStack() })
            }
            composable<SettingsRoute>(
                enterTransition = { slideInHorizontally { it / 3 } + fadeIn() },
                popExitTransition = { slideOutHorizontally { it / 3 } + fadeOut() },
            ) {
                SettingsScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}

private fun NavHostController.switchTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
