package es.rise.feature.gift

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import es.rise.R
import es.rise.core.data.GiftDownloader
import es.rise.core.data.GiftPackage
import es.rise.core.data.UserDataRepository
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.TextMuted
import es.rise.navigation.riseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface GiftUiState {
    /** [progress]: de 0 a 1, o -1 si no se sabe. */
    data class Downloading(val progress: Float) : GiftUiState
    data object Ready : GiftUiState
    data class Failed(@param:StringRes val message: Int, val retry: Boolean) : GiftUiState
}

class GiftViewModel(
    private val url: String,
    private val key: String,
    private val downloader: GiftDownloader,
    private val userData: UserDataRepository,
    /** Lo que se guardó del regalo anterior (los personajes) se olvida. */
    private val onInstalled: suspend () -> Unit = {},
) : ViewModel() {
    private val _state = MutableStateFlow<GiftUiState>(GiftUiState.Downloading(-1f))
    val state: StateFlow<GiftUiState> = _state

    init { start() }

    fun start() {
        val bytes = GiftPackage.parseKey(key)
        if (!url.startsWith("https://") || bytes == null) {
            _state.value = GiftUiState.Failed(R.string.gift_bad_link, retry = false)
            return
        }
        _state.value = GiftUiState.Downloading(-1f)
        viewModelScope.launch {
            _state.value = try {
                downloader.install(url, bytes) { _state.value = GiftUiState.Downloading(it) }
                // El Wrap se ve otra vez, ya con el regalo.
                userData.resetWrapSeen()
                // Y, al acabar el Wrap (y las insignias), la explicación de la app.
                userData.updateSettings { it.copy(introSeen = false) }
                onInstalled()
                GiftUiState.Ready
            } catch (e: GiftDownloader.NoConnection) {
                GiftUiState.Failed(R.string.gift_no_connection, retry = true)
            } catch (e: GiftPackage.BadKey) {
                GiftUiState.Failed(R.string.gift_bad_key, retry = false)
            } catch (e: Exception) {
                GiftUiState.Failed(R.string.gift_damaged, retry = true)
            }
        }
    }
}

/** Al abrir el enlace del QR: se baja el regalo y se abre el Wrap. */
@Composable
fun GiftRoute(
    url: String,
    key: String,
    onReady: () -> Unit,
    onClose: () -> Unit,
    viewModel: GiftViewModel = riseViewModel { GiftViewModel(url, key, it.giftDownloader, it.userData) { it.stickers.forget() } },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state == GiftUiState.Ready) LaunchedEffect(Unit) { onReady() }
    Column(
        Modifier.fillMaxSize().background(Black).systemBarsPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (val current = state) {
            is GiftUiState.Downloading, GiftUiState.Ready -> {
                Text(stringResource(R.string.gift_opening), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                val progress = (current as? GiftUiState.Downloading)?.progress ?: 1f
                if (progress < 0f) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                else LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
            is GiftUiState.Failed -> {
                Text(stringResource(current.message), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                if (current.retry) AccentButton(stringResource(R.string.gift_retry), viewModel::start)
                TextButton(onClick = onClose) { Text(stringResource(R.string.action_close), color = TextMuted) }
            }
        }
    }
}
