package com.dosana.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dosana.app.R
import com.dosana.app.data.prefs.AppPalette
import com.dosana.app.data.prefs.ThemeMode

@Composable
fun ThemeMode.label(): String =
    stringResource(
        when (this) {
            ThemeMode.SYSTEM -> R.string.mode_system
            ThemeMode.LIGHT -> R.string.mode_light
            ThemeMode.DARK -> R.string.mode_dark
        },
    )

@Composable
fun AppPalette.label(): String =
    stringResource(
        when (this) {
            AppPalette.DOSANA -> R.string.palette_dosana
            AppPalette.OCEAN -> R.string.palette_ocean
            AppPalette.LAVENDER -> R.string.palette_lavender
            AppPalette.ROSE -> R.string.palette_rose
            AppPalette.CORAL -> R.string.palette_coral
            AppPalette.FOREST -> R.string.palette_forest
            AppPalette.HONEY -> R.string.palette_honey
            AppPalette.GRAPHITE -> R.string.palette_graphite
            AppPalette.DYNAMIC -> R.string.palette_dynamic
        },
    )

/** Paletas incluidas sin Pro. */
val AppPalette.isFree: Boolean get() = this == AppPalette.DOSANA || this == AppPalette.DYNAMIC
