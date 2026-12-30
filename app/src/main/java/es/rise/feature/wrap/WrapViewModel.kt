package es.rise.feature.wrap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.rise.core.data.Decision
import es.rise.core.data.UserDataRepository
import es.rise.core.data.WrapRepository
import es.rise.core.model.PlanStatus
import es.rise.core.model.WrapContent
import es.rise.core.model.WrapProposal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Qué ha pasado con la última propuesta, para decirlo en una línea. */
enum class DecisionResult { EN_MARCHA, LLENO, ALGUN_DIA, QUITADO }

sealed interface WrapUiState {
    data object Loading : WrapUiState

    /** No hay Wrap o no se entiende: se sale sin más. */
    data object Empty : WrapUiState

    data class Story(val content: WrapContent) : WrapUiState

    /** [index] == proposals.size: ya está todo contestado. */
    data class Proposals(
        val proposals: List<WrapProposal>,
        val index: Int = 0,
        val last: DecisionResult? = null,
        val busy: Boolean = false,
    ) : WrapUiState {
        val current: WrapProposal? get() = proposals.getOrNull(index)
    }

    data object Done : WrapUiState
}

class WrapViewModel(
    private val wrap: WrapRepository,
    private val userData: UserDataRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<WrapUiState>(WrapUiState.Loading)
    val uiState: StateFlow<WrapUiState> = _uiState.asStateFlow()

    // Las pendientes se fijan al abrir: contestar una no cambia la lista a medias.
    private var pending: List<WrapProposal> = emptyList()

    init {
        viewModelScope.launch {
            // Se da por visto aunque se cierre a medias: se puede repetir desde el menú.
            userData.setWrapSeen()
            val content = wrap.content()
            if (content == null) {
                _uiState.value = WrapUiState.Empty
                return@launch
            }
            // Los recuerdos van al corcho desde el principio: así están al acabar la historia.
            wrap.addMemories(content)
            pending = wrap.pendingProposals(content)
            _uiState.value = if (content.diapositivas.isNotEmpty()) WrapUiState.Story(content) else proposalsOrDone()
        }
    }

    fun storyFinished() {
        if (_uiState.value is WrapUiState.Story) _uiState.value = proposalsOrDone()
    }

    private fun proposalsOrDone(): WrapUiState =
        if (pending.isEmpty()) WrapUiState.Done else WrapUiState.Proposals(pending)

    fun decide(decision: Decision) {
        val state = _uiState.value as? WrapUiState.Proposals ?: return
        val proposal = state.current ?: return
        if (state.busy) return
        _uiState.value = state.copy(busy = true)
        viewModelScope.launch {
            val status = wrap.decide(proposal, decision)
            val result = when {
                decision == Decision.QUITAR -> DecisionResult.QUITADO
                decision == Decision.ME_APUNTO && status == PlanStatus.EN_MARCHA -> DecisionResult.EN_MARCHA
                decision == Decision.ME_APUNTO -> DecisionResult.LLENO
                else -> DecisionResult.ALGUN_DIA
            }
            _uiState.update {
                (it as? WrapUiState.Proposals)?.copy(index = it.index + 1, last = result, busy = false) ?: it
            }
        }
    }
}
