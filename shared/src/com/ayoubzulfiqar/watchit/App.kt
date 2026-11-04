package com.ayoubzulfiqar.watchit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import com.ayoubzulfiqar.watchit.data.manager.AppBootstrap
import com.ayoubzulfiqar.watchit.di.appModule
import com.ayoubzulfiqar.watchit.presentation.screens.home.HomeScreen
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import org.jetbrains.compose.reload.DevelopmentEntryPoint
import org.koin.compose.KoinContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

private val koinLock = Any()

/** Starts Koin once per process; safe to call from any entry point (Android, desktop, iOS, previews). */
fun ensureKoinStarted() {
    synchronized(koinLock) {
        if (GlobalContext.getOrNull() == null) {
            try {
                startKoin {
                    modules(appModule)
                }
            } catch (_: Exception) {
                // Another entry point raced us; Koin is already running.
            }
        }
    }
}

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
    remember { ensureKoinStarted(); Unit }

    LaunchedEffect(Unit) {
        AppBootstrap.runOnce()
    }

    WatchItTheme {
        KoinContext {
            Navigator(HomeScreen()) { navigator ->
                SlideTransition(navigator)
            }
        }
    }
}
