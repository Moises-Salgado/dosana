package com.dosana.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.dosana.app.R
import com.dosana.app.ui.components.FitText
import com.dosana.app.ui.doctor.DoctorScreen
import com.dosana.app.ui.health.HealthScreen
import com.dosana.app.ui.history.HistoryScreen
import com.dosana.app.ui.medication.MedicationEditorScreen
import com.dosana.app.ui.pills.PillsScreen
import com.dosana.app.ui.plans.PlanWizardScreen
import com.dosana.app.ui.plans.PlansScreen
import com.dosana.app.ui.profiles.ProfilesScreen
import com.dosana.app.ui.reminders.RemindersGuideScreen
import com.dosana.app.ui.settings.SettingsScreen
import com.dosana.app.ui.today.TodayScreen
import kotlinx.serialization.Serializable

@Serializable object TodayRoute

@Serializable object PillsRoute

@Serializable object PlansRoute

/** Asistente de tratamiento: [planId] 0 = nuevo; [newMed] abre el formulario de un remedio nuevo; [medId] abre ese remedio. */
@Serializable data class PlanWizardRoute(val planId: Long = 0L, val newMed: Boolean = false, val medId: Long = 0L)

@Serializable object HealthRoute

@Serializable object DoctorRoute

@Serializable object SettingsRoute

@Serializable object HistoryRoute

@Serializable object RemindersGuideRoute

@Serializable object ProfilesRoute

/** [planId] deja el medicamento nuevo dentro de ese tratamiento. */
@Serializable data class MedicationEditorRoute(val id: Long = 0L, val planId: Long = 0L)

private data class Tab(
    val route: Any,
    @StringRes val label: Int,
    val selected: ImageVector,
    val unselected: ImageVector,
)

private val tabs =
    listOf(
        Tab(TodayRoute, R.string.nav_today, Icons.Rounded.Today, Icons.Outlined.Today),
        Tab(PillsRoute, R.string.nav_pills, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
        Tab(PlansRoute, R.string.nav_plans, Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
        Tab(HealthRoute, R.string.nav_health, Icons.Rounded.Favorite, Icons.Outlined.Favorite),
        Tab(DoctorRoute, R.string.nav_doctor, Icons.Rounded.MedicalServices, Icons.Outlined.MedicalServices),
    )

/** Destinos que pueden pedir las notificaciones al abrir la app. */
enum class StartDestination { TODAY, PILLS, HEALTH, SYMPTOM }

@Composable
fun DosanaRoot(
    requestedDestination: StartDestination?,
    onDestinationHandled: () -> Unit,
) {
    val nav = rememberNavController()
    val container = appContainer()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBar = tabs.any { tab -> destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }

    LaunchedEffect(requestedDestination) {
        when (requestedDestination) {
            StartDestination.PILLS -> nav.switchTab(PillsRoute)
            StartDestination.TODAY -> nav.switchTab(TodayRoute)
            StartDestination.HEALTH -> nav.switchTab(HealthRoute)
            StartDestination.SYMPTOM -> {
                container.symptomRequest.value = true
                nav.switchTab(HealthRoute)
            }
            null -> Unit
        }
        if (requestedDestination != null) onDestinationHandled()
    }

    val actions =
        remember(nav) {
            NavActions(
                openProfiles = { nav.navigate(ProfilesRoute) },
                openSettings = { nav.navigate(SettingsRoute) },
                openHistory = { nav.navigate(HistoryRoute) },
                openRemindersGuide = { nav.navigate(RemindersGuideRoute) },
                openEditor = { id -> nav.navigate(MedicationEditorRoute(id)) },
                openPills = { nav.switchTab(PillsRoute) },
            )
        }

    CompositionLocalProvider(LocalNavActions provides actions) {
        // Teléfono vertical: barra inferior. Tablet, plegable abierto o teléfono horizontal: riel lateral.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            fun isSelected(tab: Tab) = destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true

            Scaffold(
                containerColor = MaterialTheme.colorScheme.surface,
                // Fuera de las pestañas cada pantalla maneja el borde inferior y su barra llega al filo.
                contentWindowInsets =
                    if (showBar) ScaffoldDefaults.contentWindowInsets else WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                bottomBar = {
                    AnimatedVisibility(
                        visible = showBar && !useRail,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                    ) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                            tabs.forEach { tab ->
                                val selected = isSelected(tab)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { nav.switchTab(tab.route) },
                                    icon = { NavIcon(tab, selected) },
                                    label = { FitText(stringResource(tab.label), style = MaterialTheme.typography.labelMedium) },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                    AnimatedVisibility(visible = showBar && useRail, enter = fadeIn(), exit = fadeOut()) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer, windowInsets = WindowInsets(0)) {
                            Spacer(Modifier.weight(1f))
                            tabs.forEach { tab ->
                                val selected = isSelected(tab)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { nav.switchTab(tab.route) },
                                    icon = { NavIcon(tab, selected) },
                                    label = { Text(stringResource(tab.label), maxLines = 1) },
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    // En pantallas anchas el contenido se centra con un ancho cómodo de lectura.
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                        DosanaNavHost(nav, Modifier.widthIn(max = 720.dp).fillMaxSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun DosanaNavHost(nav: NavHostController, modifier: Modifier) {
    val slideIn: EnterTransition = slideInHorizontally { it / 3 } + fadeIn()
    val slideOut: ExitTransition = slideOutHorizontally { it / 3 } + fadeOut()
    NavHost(
        navController = nav,
        startDestination = TodayRoute,
        modifier = modifier,
        // Transición "fade through" de Material entre pestañas.
        enterTransition = { fadeIn(tween(220, delayMillis = 60)) + scaleIn(tween(220, delayMillis = 60), initialScale = 0.97f) },
        exitTransition = { fadeOut(tween(80)) },
        popEnterTransition = { fadeIn(tween(220, delayMillis = 60)) + scaleIn(tween(220, delayMillis = 60), initialScale = 0.97f) },
        popExitTransition = { fadeOut(tween(80)) },
    ) {
        composable<TodayRoute> { TodayScreen(onAddMedication = { nav.navigate(MedicationEditorRoute()) }) }
        composable<PillsRoute> {
            PillsScreen(
                onAddMedication = { nav.navigate(MedicationEditorRoute()) },
                onEditMedication = { nav.navigate(MedicationEditorRoute(it)) },
            )
        }
        composable<PlansRoute> {
            PlansScreen(
                onNewPlan = { nav.navigate(PlanWizardRoute()) },
                onEditPlan = { nav.navigate(PlanWizardRoute(planId = it)) },
                onAddMedication = { nav.navigate(PlanWizardRoute(planId = it, newMed = true)) },
                onOpenMedication = { planId, medId -> nav.navigate(PlanWizardRoute(planId = planId, medId = medId)) },
            )
        }
        composable<PlanWizardRoute>(enterTransition = { slideIn }, popExitTransition = { slideOut }) { entry ->
            val route = entry.toRoute<PlanWizardRoute>()
            PlanWizardScreen(
                planId = route.planId,
                openNewMed = route.newMed,
                openMedId = route.medId,
                onClose = { nav.popBackStack() },
                onMoreOptions = { nav.navigate(MedicationEditorRoute(it)) },
            )
        }
        composable<HealthRoute> { HealthScreen() }
        composable<DoctorRoute> { DoctorScreen(onOpenSettings = { nav.navigate(SettingsRoute) }) }
        composable<MedicationEditorRoute>(
            enterTransition = { slideIn },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { slideOut },
        ) { entry ->
            val route = entry.toRoute<MedicationEditorRoute>()
            MedicationEditorScreen(
                medicationId = route.id,
                planId = route.planId,
                onClose = { nav.popBackStack() },
                onOpenPlan = { planId, medId ->
                    // Si se llegó desde el asistente, volver a él; si no, abrirlo en ese remedio.
                    if (nav.previousBackStackEntry?.destination?.hasRoute(PlanWizardRoute::class) == true) {
                        nav.popBackStack()
                    } else {
                        nav.navigate(PlanWizardRoute(planId = planId, medId = medId)) { popUpTo<MedicationEditorRoute> { inclusive = true } }
                    }
                },
            )
        }
        composable<SettingsRoute>(enterTransition = { slideIn }, popExitTransition = { slideOut }) { SettingsScreen(onBack = { nav.popBackStack() }) }
        composable<HistoryRoute>(enterTransition = { slideIn }, popExitTransition = { slideOut }) { HistoryScreen(onBack = { nav.popBackStack() }) }
        composable<RemindersGuideRoute>(enterTransition = { slideIn }, popExitTransition = { slideOut }) { RemindersGuideScreen(onBack = { nav.popBackStack() }) }
        composable<ProfilesRoute>(enterTransition = { slideIn }, popExitTransition = { slideOut }) { ProfilesScreen(onBack = { nav.popBackStack() }) }
    }
}

/**
 * Ícono de pestaña: al elegirla se encoge un instante y rebota, y pasa de contorno a relleno.
 * No rebota al aparecer la barra, solo cuando cambia la pestaña.
 */
@Composable
private fun NavIcon(tab: Tab, selected: Boolean) {
    val scale = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (selected) {
            scale.animateTo(0.8f, tween(durationMillis = 90))
            scale.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 650f))
        }
    }
    Crossfade(targetState = selected, animationSpec = tween(durationMillis = 200), label = "navIcon") { on ->
        Icon(
            if (on) tab.selected else tab.unselected,
            contentDescription = null,
            modifier =
                Modifier.graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

private fun NavHostController.switchTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
