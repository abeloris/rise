package es.rise.feature.wrap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.rise.core.data.Decision
import es.rise.core.data.PlansRepository
import es.rise.core.data.StickerSource
import es.rise.core.model.Category
import es.rise.core.model.StickerLevels
import es.rise.core.model.WrapCharacter
import es.rise.core.data.UserDataRepository
import es.rise.core.data.WrapRepository
import es.rise.core.model.PlanStatus
import es.rise.core.model.WrapContent
import es.rise.core.model.WrapProposal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Qué ha pasado con la última propuesta, para decirlo en una línea. */
enum class DecisionResult { EN_MARCHA, ALGUN_DIA, QUITADO }

sealed interface WrapUiState {
    data object Loading : WrapUiState

    /** No hay Wrap o no se entiende: se sale sin más. */
    data object Empty : WrapUiState

    data class Story(val content: WrapContent, val mediaBase: String = "file:///android_asset/wrap/") : WrapUiState

    /** [index] == proposals.size: ya está todo contestado. */
    data class Proposals(
        val proposals: List<WrapProposal>,
        val index: Int = 0,
        val last: DecisionResult? = null,
        val busy: Boolean = false,
    ) : WrapUiState {
        val current: WrapProposal? get() = proposals.getOrNull(index)
    }

    /**
     * Al final, las insignias conseguidas, una detrás de otra (la de más planes, la primera).
     * [CharacterUi.from] es el nivel que ya se había visto: así se enseña el cambio.
     */
    data class Characters(val list: List<CharacterUi>, val index: Int = 0) : WrapUiState {
        val current: CharacterUi get() = list[index.coerceIn(0, list.lastIndex)]
    }

    data object Done : WrapUiState
}

data class CharacterUi(
    val character: WrapCharacter,
    val done: Int,
    val level: Int,
    val from: Int,
    /** Ancho / alto del dibujo, para que no salte al cargar. */
    val aspect: Float,
    val onBoard: Boolean = false,
) {
    val category: Category get() = character.category()

    /** El dibujo que se enseña; bloqueado, la silueta del primero. */
    val file: String? get() = character.file(level)
}

class WrapViewModel(
    private val wrap: WrapRepository,
    private val userData: UserDataRepository,
    private val plans: PlansRepository? = null,
    private val stickers: StickerSource? = null,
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
            characters = loadCharacters()
            prepareBadges()
            _uiState.value = if (content.diapositivas.isNotEmpty()) WrapUiState.Story(content, wrap.mediaBase()) else proposalsOrDone()
        }
        viewModelScope.launch {
            userData.boardStickers.collect { board ->
                val on = board.map { it.category }.toSet()
                _uiState.update { state ->
                    if (state is WrapUiState.Characters) state.copy(list = state.list.map { it.copy(onBoard = it.category in on) }) else state
                }
            }
        }
    }

    private var characters: WrapUiState.Characters? = null

    /**
     * Los dibujos de las insignias tardan en hacerse (desenfoques por software): se hacen mientras
     * se ve la historia y las propuestas, en el orden en que saldrán.
     */
    private fun prepareBadges() {
        val source = stickers ?: return
        val list = characters?.list ?: return
        viewModelScope.launch {
            val width = es.rise.core.data.badgeRenderWidth()
            list.forEach { c ->
                listOf(c.from, c.level).filter { it > 0 }.distinct().forEach { level ->
                    c.character.file(level)?.let { source.prepare(it, width) }
                }
            }
        }
    }

    /** Con los recuerdos ya en el corcho: los regalados cuentan, para que desbloquee algo al empezar. */
    private suspend fun loadCharacters(): WrapUiState.Characters? {
        val source = stickers ?: return null
        val list = source.characters().takeIf { it.isNotEmpty() } ?: return null
        val all = plans?.plans?.first().orEmpty().filter { it.plan.status == PlanStatus.CONSEGUIDO }
        val done = Category.entries.associateWith { c -> all.count { it.plan.category == c } }
        val seen = userData.stickersSeen()
        val on = userData.boardStickers.first().map { it.category }.toSet()
        val ui = list.mapNotNull { c ->
            val count = done[c.category()] ?: 0
            val level = StickerLevels.level(count)
            if (level == 0) return@mapNotNull null
            CharacterUi(
                character = c,
                done = count,
                level = level,
                from = (seen[c.category()] ?: 0).coerceAtMost(level),
                aspect = source.aspect(c.file(1) ?: "") ?: 0.8f,
                onBoard = c.category() in on,
            )
        }
        if (ui.isEmpty()) return null
        return WrapUiState.Characters(ui.sortedWith(compareByDescending<CharacterUi> { it.done }.thenBy { it.category.ordinal }))
    }

    fun storyFinished() {
        if (_uiState.value is WrapUiState.Story) _uiState.value = proposalsOrDone()
    }

    /** "Empezar" tras las propuestas: los personajes, si los hay, o se sale. */
    fun proposalsFinished() {
        if (_uiState.value is WrapUiState.Proposals) _uiState.value = charactersOrDone()
    }

    private fun proposalsOrDone(): WrapUiState =
        if (pending.isEmpty()) charactersOrDone() else WrapUiState.Proposals(pending)

    private fun charactersOrDone(): WrapUiState {
        val shown = characters ?: return WrapUiState.Done
        // Lo que se enseña ya queda visto (aunque se cierre a medias).
        viewModelScope.launch { userData.setStickersSeen(userData.stickersSeen() + shown.list.associate { it.category to it.level }) }
        return shown
    }

    /** "Siguiente": la próxima insignia, o se acaba. */
    fun nextCharacter() {
        val state = _uiState.value as? WrapUiState.Characters ?: return
        _uiState.value = if (state.index < state.list.lastIndex) state.copy(index = state.index + 1) else WrapUiState.Done
    }

    fun toggleBoard(category: Category) {
        val state = _uiState.value as? WrapUiState.Characters ?: return
        val item = state.list.firstOrNull { it.category == category } ?: return
        viewModelScope.launch { userData.setStickerOnBoard(category, !item.onBoard) }
    }

    /** Solo en la de pruebas: para ver los cuatro niveles (y el cambio) sin hacer diez planes. */
    fun tryNextLevel(category: Category) {
        _uiState.update { state ->
            if (state !is WrapUiState.Characters) return@update state
            val list = state.list.map {
                if (it.category != category) it else it.copy(from = it.level, level = it.level % StickerLevels.MAX + 1)
            }
            state.copy(list = list)
        }
    }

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
                else -> DecisionResult.ALGUN_DIA
            }
            _uiState.update {
                (it as? WrapUiState.Proposals)?.copy(index = it.index + 1, last = result, busy = false) ?: it
            }
        }
    }
}
