package com.ayoubzulfiqar.watchit

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import com.ayoubzulfiqar.watchit.di.appModule
import com.ayoubzulfiqar.watchit.presentation.screens.home.HomeScreen
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import org.jetbrains.compose.reload.DevelopmentEntryPoint
import org.koin.compose.KoinContext
import org.koin.core.context.startKoin

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
    try {
        startKoin {
            modules(appModule)
        }
    } catch (_: Exception) {
        // Koin already started in application context
    }

    WatchItTheme {
        KoinContext {
            Navigator(HomeScreen()) { navigator ->
                SlideTransition(navigator)
            }
        }
    }
}
