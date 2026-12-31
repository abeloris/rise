package es.rise.feature.edit

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.rise.R
import es.rise.core.data.PlansRepository
import es.rise.core.data.UserMessages
import es.rise.core.model.Category
import es.rise.core.model.MAX_EN_MARCHA
import es.rise.core.model.Plan
import es.rise.core.model.PhotoDate
import es.rise.core.model.PhotoDates
import es.rise.core.model.PlanResource
import es.rise.core.model.PlanStatus
import es.rise.core.model.ResourceKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Una foto o un enlace en el editor: lo ya guardado o lo nuevo, que se guarda al guardar el plan. */
sealed interface DraftResource {
    val key: String

    data class Saved(val resource: PlanResource) : DraftResource {
        override val key get() = resource.id
    }

    /** [kind]: FOTO (para prepararlo) o RECUERDO (de cuando se hizo). */
    data class NewPhoto(
        val uri: Uri,
        val kind: ResourceKind = ResourceKind.FOTO,
        override val key: String = UUID.randomUUID().toString(),
    ) : DraftResource

    data class NewLink(val url: String, val label: String, override val key: String = UUID.randomUUID().toString()) : DraftResource

    val isMemory: Boolean
        get() = when (this) {
            is Saved -> resource.kind == ResourceKind.RECUERDO
            is NewPhoto -> kind == ResourceKind.RECUERDO
            is NewLink -> false
        }
}

sealed interface PlanEditUiState {
    data object Loading : PlanEditUiState

    data object NotFound : PlanEditUiState

    /**
     * [isNew]: se está creando. [canStart]: cabe en En marcha. [done]: se está guardando algo
     * que ya se hizo (va directo al corcho).
     */
    data class Ready(
        val plan: Plan,
        val isNew: Boolean,
        val canStart: Boolean,
        val resources: List<DraftResource> = emptyList(),
        val done: Boolean = false,
        /** El día que dicen las fotos del recuerdo (y de dónde sale), si lo dicen. */
        val photoDate: PhotoDate? = null,
        /** Las fotos del recuerdo nuevas cuya fecha aún se está leyendo. */
        val readingDates: Boolean = false,
        /** Los días distintos que dicen las fotos del recuerdo, del más antiguo al más nuevo (para elegir uno). */
        val photoDays: List<LocalDate> = emptyList(),
        /** Las etiquetas de con quién ya usadas en otros planes. */
        val knownPeople: List<es.rise.core.model.Person> = emptyList(),
    ) : PlanEditUiState {
        val memories: List<DraftResource> get() = resources.filter { it.isMemory }
        val planning: List<DraftResource> get() = resources.filterNot { it.isMemory }
    }
}

/**
 * [appScope]: el guardado sigue aunque la pantalla se cierre en seguida (copiar fotos tarda).
 * [startDone]: abrir ya en "Ya lo he hecho" (desde el corcho).
 */
class PlanEditViewModel(
    private val planId: String?,
    private val plans: PlansRepository,
    private val messages: UserMessages,
    private val appScope: CoroutineScope,
    startDone: Boolean = false,
    /** Lee cuándo se hizo una foto (EXIF, galería, nombre, archivo). */
    private val readDate: suspend (Uri) -> PhotoDate? = { null },
    /** Un plan del que tomar la categoría y con quién, para "apuntar otro" como ese. */
    likeId: String? = null,
    /** Fotos compartidas desde otra app: van al recuerdo (o, en un plan, a sus fotos). */
    shared: List<Uri> = emptyList(),
    /** Dónde está una foto ya guardada (para leer su fecha al editar un recuerdo). */
    private val savedUri: (String) -> Uri? = { null },
) : ViewModel() {
    // El borrador de un plan nuevo; "Guardar y añadir otro" lo cambia por uno limpio.
    private val draft = MutableStateFlow(newDraft())
    private val done = MutableStateFlow(planId == null && startDone)

    /** Lo que había guardado al abrir (para saber qué se ha quitado). */
    private var original: List<PlanResource> = emptyList()
    private val resources = MutableStateFlow<List<DraftResource>?>(if (planId == null) emptyList() else null)

    /** La fecha leída de cada foto nueva del recuerdo (por su clave); null: no dice ninguna. */
    private val photoDates = MutableStateFlow<Map<String, PhotoDate?>>(emptyMap())

    init {
        if (planId == null && likeId != null) {
            viewModelScope.launch {
                plans.plans.first().firstOrNull { it.plan.id == likeId }?.plan?.let { like ->
                    draft.value = newDraft(like.category).copy(withWhom = like.withWhom)
                }
            }
        }
        if (planId == null && shared.isNotEmpty()) {
            if (startDone) addMemories(shared) else addPhotos(shared)
        }
        if (planId != null) {
            viewModelScope.launch {
                val item = plans.plans.first().firstOrNull { it.plan.id == planId }
                original = item?.resources.orEmpty()
                // La portada, la primera (es la que se elige aquí).
                val cover = item?.cover
                resources.value = original.sortedBy { if (it.kind == ResourceKind.RECUERDO && it.value == cover) 0 else 1 }.map(DraftResource::Saved)
                // Al editar un recuerdo, los días de sus fotos, para poder elegir uno.
                original.filter { it.kind == ResourceKind.RECUERDO }.forEach { saved ->
                    launch {
                        val date = savedUri(saved.value)?.let { uri -> runCatching { readDate(uri) }.getOrNull() }
                        photoDates.update { it + (saved.id to date) }
                    }
                }
            }
        }
    }

    val uiState: StateFlow<PlanEditUiState> =
        combine(plans.plans, resources.filterNotNull(), draft, done, photoDates) { all, drafts, newPlan, isDone, dates ->
            val active = all.count { it.plan.status == PlanStatus.EN_MARCHA }
            if (planId == null) {
                val memories = drafts.filter { it is DraftResource.NewPhoto && it.isMemory }.map { it.key }
                PlanEditUiState.Ready(
                    newPlan,
                    isNew = true,
                    canStart = active < MAX_EN_MARCHA,
                    resources = drafts,
                    done = isDone,
                    photoDate = PhotoDates.best(memories.mapNotNull { dates[it] }),
                    readingDates = memories.any { it !in dates },
                    photoDays = days(memories, dates),
                    knownPeople = es.rise.core.model.People.known(all.map { it.plan }),
                )
            } else {
                val plan = all.firstOrNull { it.plan.id == planId }?.plan ?: return@combine PlanEditUiState.NotFound
                val isMemory = plan.status == PlanStatus.CONSEGUIDO
                val memories = drafts.filter { it.isMemory }.map { it.key }
                PlanEditUiState.Ready(
                    plan,
                    isNew = false,
                    canStart = false,
                    resources = drafts,
                    done = isMemory,
                    photoDate = if (isMemory) PhotoDates.best(memories.mapNotNull { dates[it] }) else null,
                    photoDays = if (isMemory) days(memories, dates) else emptyList(),
                    knownPeople = es.rise.core.model.People.known(all.map { it.plan }),
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanEditUiState.Loading)

    private fun days(keys: List<String>, dates: Map<String, PhotoDate?>): List<LocalDate> =
        keys.mapNotNull { dates[it]?.date }.distinct().sorted()

    fun setDone(value: Boolean) {
        if (planId == null) done.value = value
    }

    fun addPhotos(uris: List<Uri>) = resources.update { it.orEmpty() + uris.map { uri -> DraftResource.NewPhoto(uri) } }

    fun addMemories(uris: List<Uri>) {
        val added = uris.map { uri -> DraftResource.NewPhoto(uri, ResourceKind.RECUERDO) }
        resources.update { it.orEmpty() + added }
        added.forEach { photo ->
            viewModelScope.launch {
                val date = runCatching { readDate(photo.uri) }.getOrNull()
                photoDates.update { it + (photo.key to date) }
            }
        }
    }

    /** Esa foto del recuerdo pasa a ser la primera (la portada). */
    fun makeCover(key: String) = resources.update { list ->
        val all = list.orEmpty()
        val chosen = all.firstOrNull { it.key == key && it.isMemory } ?: return@update all
        val rest = all - chosen
        val at = rest.indexOfFirst { it.isMemory }.let { if (it < 0) rest.size else it }
        rest.take(at) + chosen + rest.drop(at)
    }

    fun addLink(url: String, label: String) = resources.update { it.orEmpty() + DraftResource.NewLink(url, label) }

    fun remove(key: String) = resources.update { list -> list?.filterNot { it.key == key } }

    /** [another]: después, un formulario limpio para crear otro (se queda en el mismo modo). */
    fun save(plan: Plan, another: Boolean = false) {
        // Un recuerdo guarda también sus fotos; un plan, solo las de prepararlo.
        val drafts = if (plan.status == PlanStatus.CONSEGUIDO) resources.value.orEmpty() else planningDrafts()
        appScope.launch {
            plans.save(plan)
            saveResources(plan.id, drafts)
        }
        if (another) startAnother(plan.category)
    }

    fun saveAndStart(plan: Plan) {
        val drafts = planningDrafts()
        appScope.launch {
            if (!plans.start(plan)) {
                plans.save(plan)
                messages.show(R.string.message_full_saved)
            }
            saveResources(plan.id, drafts)
        }
    }

    /** Un plan ya hecho: al corcho, con el día en que se hizo y sus fotos (la primera, a la polaroid). */
    fun saveDone(plan: Plan, epochDay: Long, another: Boolean = false) {
        val drafts = resources.value.orEmpty()
        appScope.launch {
            val achievedAt = LocalDate.ofEpochDay(epochDay).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            plans.save(plan.copy(status = PlanStatus.CONSEGUIDO, achievedAt = achievedAt, startedAt = null))
            saveResources(plan.id, drafts)
            messages.show(if (another) R.string.message_saved_another else R.string.message_saved_corcho)
        }
        if (another) startAnother(plan.category)
    }

    /** Sin las fotos de recuerdo nuevas (por si se puso "Ya lo he hecho" y se quitó); las guardadas se quedan. */
    private fun planningDrafts() = resources.value.orEmpty().filterNot { it is DraftResource.NewPhoto && it.isMemory }

    private fun startAnother(category: Category) {
        resources.value = emptyList()
        photoDates.value = emptyMap()
        draft.value = newDraft(category)
    }

    private fun newDraft(category: Category = Category.AVENTURAS) = Plan(title = "", category = category)

    private suspend fun saveResources(planId: String, drafts: List<DraftResource>) {
        val kept = drafts.filterIsInstance<DraftResource.Saved>().mapTo(HashSet()) { it.resource.id }
        original.filter { it.id !in kept }.forEach { plans.deleteResource(it) }
        var failed = false
        drafts.forEach { draft ->
            when (draft) {
                is DraftResource.Saved -> Unit
                is DraftResource.NewPhoto -> if (!plans.addPhotoResource(planId, draft.uri, draft.kind)) failed = true
                is DraftResource.NewLink -> plans.addLink(planId, draft.url, draft.label)
            }
        }
        if (failed) messages.show(R.string.message_file_failed)
        // La portada: la primera foto del recuerdo de la lista. Las nuevas se guardan en orden,
        // así que la n-ésima nueva es la n-ésima foto que no estaba.
        val memoryDrafts = drafts.filter { it.isMemory }
        val first = memoryDrafts.firstOrNull() ?: return
        val name = when (first) {
            is DraftResource.Saved -> first.resource.value
            is DraftResource.NewPhoto -> {
                val before = original.mapTo(HashSet()) { it.id }
                val added = plans.plans.first().firstOrNull { it.plan.id == planId }?.resources.orEmpty()
                    .filter { it.kind == ResourceKind.RECUERDO && it.id !in before }.sortedBy { it.createdAt }
                added.getOrNull(memoryDrafts.filterIsInstance<DraftResource.NewPhoto>().indexOf(first))?.value
            }
            is DraftResource.NewLink -> null
        } ?: return
        val current = plans.plans.first().firstOrNull { it.plan.id == planId }
        if (current != null && current.cover != name) plans.setCover(planId, name)
    }
}
