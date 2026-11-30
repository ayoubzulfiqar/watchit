package com.ayoubzulfiqar.watchit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import com.ayoubzulfiqar.watchit.data.manager.AppBootstrap
import com.ayoubzulfiqar.watchit.di.appModule
import com.ayoubzulfiqar.watchit.presentation.screens.home.HomeScreen
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import com.ayoubzulfiqar.watchit.presentation.util.UndoManager
import kotlinx.coroutines.flow.collect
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
            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(Unit) {
                UndoManager.requests.collect { request ->
                    val result = snackbarHostState.showSnackbar(
                        message = request.message,
                        actionLabel = request.actionLabel,
                        duration = request.duration
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        request.onUndo()
                    }
                }
            }
            Box(modifier = Modifier.fillMaxSize()) {
                Navigator(HomeScreen()) { navigator ->
                    SlideTransition(navigator)
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )
            }
        }
    }
}
