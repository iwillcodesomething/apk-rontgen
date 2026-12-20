package com.apkrontgen.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

enum class Screen { Home, Licenses, About }

/** Basit, kütüphanesiz gezinme. Ekran sayısı artınca Navigation Compose'a geçilebilir. */
@Composable
fun AppRoot() {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }
    when (screen) {
        Screen.Home -> HomeScreen(
            onLicenses = { screen = Screen.Licenses },
            onAbout = { screen = Screen.About },
        )
        Screen.Licenses -> LicensesScreen(onBack = { screen = Screen.Home })
        Screen.About -> AboutScreen(onBack = { screen = Screen.Home })
    }
}
