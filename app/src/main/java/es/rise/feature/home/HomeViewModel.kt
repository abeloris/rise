package es.rise.feature.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.rise.R
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import es.rise.core.data.PlansRepository
import es.rise.core.data.UserMessages
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.model.MAX_EN_MARCHA
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.Steps
import es.rise.core.model.firstStep
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import es.rise.core.model.Settings
import es.rise.core.model.Dump
import es.rise.core.model.BoardSticker
import es.rise.core.model.Category
import es.rise.core.model.StickerLevels
import es.rise.core.data.StickerSource
import es.rise.core.data.UserDataRepository
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Success(
        /** Por orden de inicio. */
        val enMarcha: List<PlanWithProgress>,
        /** De la más nueva a la más antigua (sin enseñar cuándo). */
        val algunDia: List<PlanWithProgress>,
        /** Del más reciente al más antiguo. */
        val corcho: List<PlanWithProgress>,
        /** "¿Te acuerdas?": un recuerdo del corcho, distinto cada día. */
        val memory: PlanWithProgress? = null,
        /** "¿Y si empiezas esta?": una idea de Algún día, distinta cada día, si cabe otra en marcha. */
        val suggestion: PlanWithProgress? = null,
        /** Los dumps, que van clavados en el corcho con los recuerdos. */
        val dumps: List<Dump> = emptyList(),
        /** Los personajes colgados en el corcho (de decoración), con el dibujo de su nivel. */
        val stickers: List<StickerOnBoard> = emptyList(),
        /** El corcho como tablero libre (si no, la línea de tiempo). */
        val board: Boolean = false,
        val intro: Boolean = false,
    ) : HomeUiState
}

data class StickerOnBoard(val sticker: BoardSticker, val file: String, val aspect: Float)

class HomeViewModel(
    private val plans: PlansRepository,
    private val messages: UserMessages,
    private val today: () -> LocalDate = LocalDate::now,
    settings: Flow<Settings> = flowOf(Settings()),
    dumps: Flow<List<Dump>> = flowOf(emptyList()),
    private val userData: UserDataRepository? = null,
    private val stickers: StickerSource? = null,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = combine(plans.plans, settings, dumps, userData?.boardStickers ?: flowOf(emptyList())) { all, prefs, dumpList, board ->
            val corcho = all.filter { it.plan.status == PlanStatus.CONSEGUIDO }.sortedByDescending { it.plan.achievedAt }
            HomeUiState.Success(
                enMarcha = all.filter { it.plan.status == PlanStatus.EN_MARCHA }
                    .sortedBy { it.plan.startedAt ?: it.plan.createdAt },
                algunDia = all.filter { it.plan.status == PlanStatus.ALGUN_DIA },
                corcho = corcho,
                memory = corcho.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(today().toEpochDay(), it.size.toLong()).toInt()] },
                suggestion = pickSuggestion(
                    enMarchaCount = all.count { it.plan.status == PlanStatus.EN_MARCHA },
                    ideas = all.filter { it.plan.status == PlanStatus.ALGUN_DIA },
                    today = today(),
                ),
                dumps = dumpList,
                stickers = stickersOnBoard(board, corcho),
                board = prefs.corchoBoard,
                intro = !prefs.introSeen,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    fun start(plan: Plan) = viewModelScope.launch {
        if (!plans.start(plan)) messages.show(R.string.message_full)
    }

    fun park(plan: Plan) = viewModelScope.launch {
        plans.park(plan)
        messages.show(R.string.message_parked)
    }

    fun achieve(plan: Plan) = viewModelScope.launch { plans.achieve(plan) }

    /** Con el nivel que dan los planes hechos de su categoría; sin nivel (o sin dibujo), no sale. */
    private suspend fun stickersOnBoard(board: List<BoardSticker>, done: List<PlanWithProgress>): List<StickerOnBoard> {
        val source = stickers ?: return emptyList()
        if (board.isEmpty()) return emptyList()
        val characters = source.characters().associateBy { it.category() }
        return board.mapNotNull { sticker ->
            val character = characters[sticker.category] ?: return@mapNotNull null
            val level = StickerLevels.level(done.count { it.plan.category == sticker.category })
            if (level == 0) return@mapNotNull null
            val file = character.file(level) ?: return@mapNotNull null
            StickerOnBoard(sticker, file, source.aspect(file) ?: 0.8f)
        }
    }

    fun placeOnBoard(positions: Map<String, Pair<Float, Float>>, raised: String?) = viewModelScope.launch {
        val (mine, rest) = positions.entries.partition { BoardSticker.categoryOfBoardId(it.key) != null }
        plans.placeOnBoard(rest.associate { it.key to it.value }, raised?.takeIf { BoardSticker.categoryOfBoardId(it) == null })
        if (mine.isNotEmpty()) {
            userData?.placeStickers(
                mine.associate { BoardSticker.categoryOfBoardId(it.key)!! to it.value },
                raised?.let(BoardSticker::categoryOfBoardId),
                System.currentTimeMillis(),
            )
        }
    }

    fun clearBoard() = viewModelScope.launch {
        plans.clearBoard()
        userData?.clearStickerPositions()
    }

    fun introDone() = viewModelScope.launch { userData?.updateSettings { it.copy(introSeen = true) } }

    fun setBoard(board: Boolean) = viewModelScope.launch { userData?.updateSettings { it.copy(corchoBoard = board) } }

    fun removeSticker(category: Category) = viewModelScope.launch { userData?.setStickerOnBoard(category, false) }

    fun addMemories(planId: String, uris: List<Uri>) = viewModelScope.launch {
        if (!plans.addMemories(planId, uris)) messages.show(R.string.message_file_failed)
    }

    fun saveNote(plan: Plan, note: String) = viewModelScope.launch {
        plans.plans.first().firstOrNull { it.plan.id == plan.id }?.let { plans.save(it.plan.copy(memoryNote = note)) }
    }

    /** Apunta los pasos de un plan: uno por línea, el de arriba es el siguiente. */
    fun setSteps(plan: Plan, text: String) = viewModelScope.launch {
        current(plan.id)?.let { plans.save(it.copy(nextStep = Steps.clean(text))) }
    }

    /**
     * Un paso hecho: se guarda como avance de hoy (así sale en la historia) y sube el
     * siguiente. Una pequeña celebración: un mensaje y la vibración.
     */
    fun completeStep(plan: Plan) = viewModelScope.launch {
        val current = current(plan.id) ?: return@launch
        val step = current.firstStep.ifBlank { return@launch }
        plans.addProgress(current.id, today().toEpochDay(), step, null)
        plans.save(current.copy(nextStep = Steps.dropFirst(current.nextStep)))
        messages.show(R.string.message_step_done)
    }

    /** "Deshacer" en la hoja de Conseguido, por si se pulsó sin querer. */
    fun unachieve(plan: Plan) = viewModelScope.launch {
        current(plan.id)?.let { plans.unachieve(it) }
    }

    private suspend fun current(id: String): Plan? = plans.plans.first().firstOrNull { it.plan.id == id }?.plan

    fun addProgress(planId: String, epochDay: Long, note: String, uri: Uri?) = viewModelScope.launch {
        if (!plans.addProgress(planId, epochDay, note, uri)) messages.show(R.string.message_file_failed)
    }


}

/**
 * La pestaña con la que se abre la app: En marcha si hay algo en marcha; si no, Algún día si hay
 * ideas; si no, El corcho si hay recuerdos. Con todo vacío, En marcha (que invita a apuntar algo).
 */
fun HomeUiState.Success.startTab(): HomeTab = when {
    enMarcha.isNotEmpty() -> HomeTab.EN_MARCHA
    algunDia.isNotEmpty() -> HomeTab.EN_MARCHA
    corcho.isNotEmpty() -> HomeTab.CORCHO
    else -> HomeTab.EN_MARCHA
}

/**
 * La idea que se propone hoy: solo si cabe otra en marcha. Cambia cada día (no a cada vistazo:
 * así no parece una ruleta) y no insiste con ninguna en concreto.
 */
fun pickSuggestion(enMarchaCount: Int, ideas: List<PlanWithProgress>, today: LocalDate): PlanWithProgress? {
    if (enMarchaCount >= MAX_EN_MARCHA || ideas.isEmpty()) return null
    return ideas[Math.floorMod(today.toEpochDay() * 7 + 3, ideas.size.toLong()).toInt()]
}
