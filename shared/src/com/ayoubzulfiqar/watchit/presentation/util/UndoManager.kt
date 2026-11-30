package com.ayoubzulfiqar.watchit.presentation.util

import androidx.compose.material3.SnackbarDuration
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

data class UndoRequest(
    val message: String,
    val actionLabel: String?,
    val duration: SnackbarDuration,
    val onUndo: () -> Unit
)

/** App-lifetime snackbar requests so undo survives Voyager navigation and screen scope disposal. */
object UndoManager {

    private val _requests = MutableSharedFlow<UndoRequest>(extraBufferCapacity = 1)
    val requests: SharedFlow<UndoRequest> = _requests

    fun show(
        message: String,
        actionLabel: String? = null,
        duration: SnackbarDuration = SnackbarDuration.Short,
        onUndo: () -> Unit = {}
    ) {
        _requests.tryEmit(UndoRequest(message, actionLabel, duration, onUndo))
    }
}
