package es.rise.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import es.rise.AppContainer
import es.rise.RiseApp
import kotlinx.serialization.Serializable

@Serializable
data object HomeKey : NavKey

@Serializable
data object WrapKey : NavKey

@Serializable
data object SettingsKey : NavKey

@Serializable
data class PlanKey(val id: String) : NavKey

/**
 * Sin id, plan nuevo. [done]: un plan ya hecho, directo al corcho. [like]: un plan del que se
 * toman la categoría y con quién (al acabar la historia de un recuerdo, «Apuntar otro»).
 */
@Serializable
data class EditKey(
    val id: String? = null,
    val done: Boolean = false,
    val like: String? = null,
    /** Fotos compartidas desde otra app (URIs en texto). */
    val shared: List<String> = emptyList(),
) : NavKey

/** Fotos compartidas desde otra app: ¿un recuerdo nuevo, un plan nuevo o a un recuerdo que ya está? */
@Serializable
data class ShareKey(val uris: List<String>) : NavKey

/** El regalo: de dónde se baja y su llave (llegan con el enlace del QR, `rise://regalo?u=…&k=…`). */
@Serializable
data class GiftKey(val url: String, val key: String) : NavKey

/** Un dump: sin id, uno nuevo. */
@Serializable
data class DumpKey(val id: String? = null) : NavKey

/** Un dump visto como historia. */
@Serializable
data class DumpStoryKey(val id: String) : NavKey

/** [startAt]: id del avance por el que empezar (null, desde el principio). */
@Serializable
data class StoryKey(val id: String, val startAt: String? = null) : NavKey

class Navigator(private val backStack: NavBackStack<NavKey>) {
    val current: NavKey? get() = backStack.lastOrNull()

    fun navigate(key: NavKey) {
        if (backStack.lastOrNull() != key) backStack.add(key)
    }

    /** Sustituye la pantalla de arriba (por ejemplo, de la historia al plan). */
    fun replace(key: NavKey) {
        backStack.removeLastOrNull()
        backStack.add(key)
    }

    /**
     * Vuelve atrás solo si [from] sigue siendo la pantalla de arriba: así un doble toque
     * o un cierre automático no se llevan también la de debajo.
     */
    fun back(from: NavKey) {
        if (backStack.lastOrNull() == from && backStack.size > 1) backStack.removeLastOrNull()
    }

    /** Sale del Wrap: si era la primera pantalla, se cambia por el inicio. */
    fun leaveWrap() {
        if (backStack.lastOrNull() != WrapKey) return
        if (backStack.size > 1) backStack.removeLastOrNull() else replace(HomeKey)
    }
}

/** ViewModel con sus dependencias sacadas del [AppContainer] (en Navigation 3, uno por pantalla). */
@Composable
inline fun <reified VM : ViewModel> riseViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = (LocalContext.current.applicationContext as RiseApp).container
    return viewModel(factory = viewModelFactory { initializer { create(container) } })
}
