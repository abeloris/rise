package es.rise.core.data

import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Avisos cortos para el usuario (la barra de abajo). Van como recursos para poder traducirlos. */
class UserMessages {
    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    fun show(@StringRes message: Int) {
        _messages.tryEmit(message)
    }
}
