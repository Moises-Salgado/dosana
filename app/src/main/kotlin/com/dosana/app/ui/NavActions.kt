package com.dosana.app.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** Navegación que necesitan componentes compartidos (selector de perfil, avisos, Pro). */
data class NavActions(
    val openPro: () -> Unit = {},
    val openProfiles: () -> Unit = {},
    val openSettings: () -> Unit = {},
    val openHistory: () -> Unit = {},
    val openRemindersGuide: () -> Unit = {},
    val openEditor: (Long) -> Unit = {},
    val openPills: () -> Unit = {},
)

val LocalNavActions = staticCompositionLocalOf { NavActions() }
