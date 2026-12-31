package es.rise.testing

import android.net.Uri
import es.rise.core.data.BackupRepository
import es.rise.core.data.Decision
import es.rise.core.data.PlansRepository
import es.rise.core.data.UserDataRepository
import es.rise.core.data.WrapRepository
import es.rise.core.model.AccentChoice
import es.rise.core.model.BoardSticker
import es.rise.core.model.Category
import es.rise.core.model.MAX_EN_MARCHA
import es.rise.core.model.Settings
import es.rise.core.model.ThemeMode
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.PlanResource
import es.rise.core.model.Progress
import es.rise.core.model.ResourceKind
import es.rise.core.model.WrapContent
import es.rise.core.model.WrapProposal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** Pone un dispatcher de pruebas como Main (el de viewModelScope). */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)

    override fun finished(description: Description) = Dispatchers.resetMain()
}

/** Planes en memoria, con las mismas reglas que el de verdad (máximo en marcha). */
class FakePlansRepository(initial: List<Plan> = emptyList()) : PlansRepository {
    private val state = MutableStateFlow(initial)
    private val resourceState = MutableStateFlow(emptyList<PlanResource>())

    val current: List<Plan> get() = state.value
    val resources: List<PlanResource> get() = resourceState.value

    override val plans: Flow<List<PlanWithProgress>> = combine(state, resourceState) { list, res ->
        list.map { plan -> PlanWithProgress(plan, emptyList(), res.filter { it.planId == plan.id }) }
    }

    override suspend fun save(plan: Plan) = state.update { list -> list.filterNot { it.id == plan.id } + plan }

    override suspend fun start(plan: Plan): Boolean {
        val active = state.value.count { it.status == PlanStatus.EN_MARCHA && it.id != plan.id }
        if (active >= MAX_EN_MARCHA) return false
        save(plan.copy(status = PlanStatus.EN_MARCHA, startedAt = 1))
        return true
    }

    override suspend fun park(plan: Plan) = save(plan.copy(status = PlanStatus.ALGUN_DIA, startedAt = null))

    override suspend fun achieve(plan: Plan) = save(plan.copy(status = PlanStatus.CONSEGUIDO, achievedAt = 1))

    override suspend fun unachieve(plan: Plan) = save(plan.copy(status = PlanStatus.EN_MARCHA, achievedAt = null))

    override suspend fun addMemories(planId: String, uris: List<Uri>): Boolean {
        uris.forEach { addPhotoResource(planId, it, ResourceKind.RECUERDO) }
        return true
    }

    override suspend fun delete(plan: Plan) = state.update { list -> list.filterNot { it.id == plan.id } }

    override suspend fun addProgress(planId: String, epochDay: Long, note: String, uri: Uri?) = true

    override suspend fun deleteProgress(progress: Progress) = Unit

    private var photoCount = 0

    override suspend fun addPhotoResource(planId: String, uri: Uri, kind: ResourceKind): Boolean {
        resourceState.update { it + PlanResource(planId = planId, kind = kind, value = "foto${photoCount++}.jpg") }
        return true
    }

    override suspend fun placeOnBoard(positions: Map<String, Pair<Float, Float>>, raised: String?) = state.update { list ->
        list.map { plan ->
            val p = positions[plan.id]
            var next = if (p != null) plan.copy(boardX = p.first, boardY = p.second) else plan
            if (plan.id == raised) next = next.copy(boardZ = System.currentTimeMillis())
            next
        }
    }

    override suspend fun clearBoard() = state.update { list -> list.map { it.copy(boardX = null, boardY = null, boardZ = 0) } }

    override suspend fun setCover(planId: String, name: String?) = state.update { list ->
        list.map { plan ->
            if (plan.id != planId) return@map plan
            val pinned = if (name != null && plan.pinned.isNotEmpty()) listOf(name) + (plan.pinned - name) else plan.pinned
            plan.copy(photo = name, pinned = pinned)
        }
    }

    override suspend fun addResource(resource: PlanResource) = resourceState.update { it + resource }

    override suspend fun addLink(planId: String, url: String, label: String) =
        resourceState.update { it + PlanResource(planId = planId, kind = ResourceKind.ENLACE, value = url, label = label) }

    override suspend fun deleteResource(resource: PlanResource) = resourceState.update { list -> list.filterNot { it.id == resource.id } }
}

class FakeUserDataRepository : UserDataRepository {
    private val seen = MutableStateFlow(false)
    private val decided = MutableStateFlow(emptySet<String>())

    override val wrapSeen: Flow<Boolean> = seen

    override suspend fun resetWrapSeen() {}

    override suspend fun setWrapSeen() {
        seen.value = true
    }

    override suspend fun wrapDecided(): Set<String> = decided.value

    override suspend fun addWrapDecided(id: String) = decided.update { it + id }

    override suspend fun restoreWrap(decided: Set<String>) {
        this.decided.value = decided
    }

    private val seenStickers = MutableStateFlow(emptyMap<Category, Int>())
    private val stickers = MutableStateFlow(emptyList<BoardSticker>())

    override suspend fun stickersSeen(): Map<Category, Int> = seenStickers.value

    override suspend fun setStickersSeen(levels: Map<Category, Int>) {
        seenStickers.value = levels
    }

    override val boardStickers: Flow<List<BoardSticker>> = stickers

    override suspend fun setStickerOnBoard(category: Category, onBoard: Boolean) = stickers.update { now ->
        now.filter { it.category != category } + listOfNotNull(BoardSticker(category).takeIf { onBoard })
    }

    override suspend fun placeStickers(positions: Map<Category, Pair<Float, Float>>, raised: Category?, z: Long) = stickers.update { now ->
        now.map { s -> positions[s.category]?.let { s.copy(x = it.first, y = it.second) } ?: s }
    }

    override suspend fun clearStickerPositions() = stickers.update { now -> now.map { it.copy(x = null, y = null) } }

    private val settingsState = MutableStateFlow(Settings())

    override val settings: Flow<Settings> = settingsState

    override suspend fun setTheme(theme: ThemeMode) = settingsState.update { it.copy(theme = theme) }

    override suspend fun setAccent(accent: AccentChoice) = settingsState.update { it.copy(accent = accent) }


    override suspend fun updateSettings(change: (Settings) -> Settings) = settingsState.update(change)
}

/** Como el de verdad, pero con el contenido en memoria. */
class FakeWrapRepository(
    private val content: WrapContent?,
    private val plans: PlansRepository,
    private val userData: UserDataRepository,
) : WrapRepository {
    override suspend fun content() = content

    override suspend fun pendingProposals(content: WrapContent): List<WrapProposal> {
        val decided = userData.wrapDecided()
        return content.planes.filter { it.id !in decided }
    }

    override suspend fun addMemories(content: WrapContent) {
        content.recuerdos.filter { "recuerdo:" + it.id !in userData.wrapDecided() }.forEach {
            plans.save(it.toPlan())
            userData.addWrapDecided("recuerdo:" + it.id)
        }
    }

    override suspend fun decide(proposal: WrapProposal, decision: Decision): PlanStatus? {
        userData.addWrapDecided(proposal.id)
        val status = when (decision) {
            Decision.QUITAR -> return null
            Decision.ALGUN_DIA -> PlanStatus.ALGUN_DIA
            Decision.ME_APUNTO ->
                if (plans.plans.first().count { it.plan.status == PlanStatus.EN_MARCHA } < MAX_EN_MARCHA) PlanStatus.EN_MARCHA else PlanStatus.ALGUN_DIA
        }
        plans.save(proposal.toPlan(status))
        return status
    }

    override suspend fun readText(name: String): String? = null
}

class FakeBackupRepository : BackupRepository {
    override suspend fun export(uri: Uri) = Unit

    override suspend fun import(uri: Uri) = Unit
}
