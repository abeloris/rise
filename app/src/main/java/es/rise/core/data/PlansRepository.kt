package es.rise.core.data

import android.net.Uri
import es.rise.core.database.PlanDao
import es.rise.core.database.asEntity
import es.rise.core.database.asModel
import es.rise.core.model.MAX_EN_MARCHA
import es.rise.core.model.MAX_PINNED
import es.rise.core.model.MediaType
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.PlanResource
import es.rise.core.model.Progress
import es.rise.core.model.ResourceKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

interface PlansRepository {
    /** Todos los planes con sus avances, de más nuevo a más antiguo. */
    val plans: Flow<List<PlanWithProgress>>

    suspend fun save(plan: Plan)

    /** Lo pone en marcha si cabe (como mucho [MAX_EN_MARCHA]). Devuelve si lo ha hecho. */
    suspend fun start(plan: Plan): Boolean

    suspend fun park(plan: Plan)

    suspend fun achieve(plan: Plan)

    /** Lo saca del corcho: vuelve a En marcha si cabe y, si no, a Algún día. */
    suspend fun unachieve(plan: Plan)

    /** Fotos del recuerdo (se copian dentro de la app). Devuelve si han entrado todas. */
    suspend fun addMemories(planId: String, uris: List<Uri>): Boolean

    suspend fun delete(plan: Plan)

    suspend fun addProgress(planId: String, epochDay: Long, note: String, uri: Uri?): Boolean

    suspend fun deleteProgress(progress: Progress)

    /** Copia la foto dentro de la app y la añade al plan ([kind]: FOTO o RECUERDO). Devuelve si ha podido. */
    suspend fun addPhotoResource(planId: String, uri: Uri, kind: ResourceKind = ResourceKind.FOTO): Boolean

    /** Elige qué foto del recuerdo va en la polaroid (null: la primera). */
    suspend fun setCover(planId: String, name: String?)

    /**
     * Coloca en el tablero del corcho: [positions] (id → x, y en dp) de una vez; [raised], la pieza
     * que se acaba de mover, queda encima de las demás.
     */
    suspend fun placeOnBoard(positions: Map<String, Pair<Float, Float>>, raised: String?)

    /** Que Rise vuelva a colocarlas todas en orden. */
    suspend fun clearBoard()

    /** Guarda la página de un recuerdo (JSON de [es.rise.core.model.MemoryPages]); null: la coloca Rise. */
    suspend fun setPage(planId: String, page: String?) {}

    /** Guarda una foto que ya está en `media/` (por ejemplo, copiada de los assets). */
    suspend fun addResource(resource: PlanResource)

    /** [url] ya normalizada (ver `Links.normalize`). */
    suspend fun addLink(planId: String, url: String, label: String)

    suspend fun deleteResource(resource: PlanResource)
}

class OfflinePlansRepository(
    private val dao: PlanDao,
    private val media: MediaFiles,
) : PlansRepository {
    override val plans: Flow<List<PlanWithProgress>> =
        combine(dao.observePlans(), dao.observeProgress(), dao.observeResources()) { plans, progress, resources ->
            val progressByPlan = progress.map { it.asModel() }.groupBy { it.planId }
            val resourcesByPlan = resources.map { it.asModel() }.groupBy { it.planId }
            plans.map { PlanWithProgress(it.asModel(), progressByPlan[it.id].orEmpty(), resourcesByPlan[it.id].orEmpty()) }
        }

    override suspend fun save(plan: Plan) = dao.upsert(plan.copy(title = plan.title.trim()).asEntity())

    override suspend fun start(plan: Plan): Boolean {
        val current = dao.plan(plan.id)
        if (current?.status != PlanStatus.EN_MARCHA && dao.countEnMarcha() >= MAX_EN_MARCHA) return false
        save(plan.copy(status = PlanStatus.EN_MARCHA, startedAt = plan.startedAt ?: System.currentTimeMillis()))
        return true
    }

    override suspend fun park(plan: Plan) = save(plan.copy(status = PlanStatus.ALGUN_DIA, startedAt = null))

    override suspend fun achieve(plan: Plan) =
        save(plan.copy(status = PlanStatus.CONSEGUIDO, achievedAt = System.currentTimeMillis()))

    override suspend fun unachieve(plan: Plan) {
        val back = if (dao.countEnMarcha() < MAX_EN_MARCHA) PlanStatus.EN_MARCHA else PlanStatus.ALGUN_DIA
        save(plan.copy(status = back, achievedAt = null))
    }

    override suspend fun addMemories(planId: String, uris: List<Uri>): Boolean {
        var ok = true
        uris.forEach { if (!addPhotoResource(planId, it, ResourceKind.RECUERDO)) ok = false }
        return ok
    }

    override suspend fun delete(plan: Plan) {
        val files = listOfNotNull(plan.photo) + dao.progressOf(plan.id).mapNotNull { it.media } +
            dao.resourcesOf(plan.id).filter { it.kind != ResourceKind.ENLACE }.map { it.value }
        dao.delete(plan.asEntity())
        files.forEach { media.delete(it) }
    }

    override suspend fun addProgress(planId: String, epochDay: Long, note: String, uri: Uri?): Boolean {
        val copied = uri?.let { media.copyIn(it) ?: return false }
        val progress = Progress(
            planId = planId,
            epochDay = epochDay,
            note = note.trim(),
            media = copied?.first,
            mediaType = copied?.second,
        )
        dao.upsert(progress.asEntity())
        return true
    }

    override suspend fun deleteProgress(progress: Progress) {
        dao.delete(progress.asEntity())
        media.delete(progress.media)
    }

    override suspend fun addPhotoResource(planId: String, uri: Uri, kind: ResourceKind): Boolean {
        val (name, type) = media.copyIn(uri) ?: return false
        // Los recuerdos también guardan vídeos; las fotos para prepararlo, solo fotos.
        if ((type != MediaType.FOTO && kind != ResourceKind.RECUERDO) || dao.plan(planId) == null) {
            media.delete(name)
            return false
        }
        dao.upsert(PlanResource(planId = planId, kind = kind, value = name).asEntity())
        return true
    }

    override suspend fun placeOnBoard(positions: Map<String, Pair<Float, Float>>, raised: String?) =
        dao.placeOnBoard(positions, raised, System.currentTimeMillis())

    override suspend fun clearBoard() = dao.clearBoard()

    override suspend fun setPage(planId: String, page: String?) = dao.setPage(planId, page)

    override suspend fun setCover(planId: String, name: String?) {
        val current = dao.plan(planId)?.asModel() ?: return
        val old = current.photo
        // Si hay varias fotos en el corcho, la nueva portada pasa delante.
        val pinned = if (name != null && current.pinned.isNotEmpty()) {
            (listOf(name) + (current.pinned - name)).take(MAX_PINNED)
        } else {
            current.pinned
        }
        save(current.copy(photo = name, pinned = pinned))
        // Una foto antigua de portada que no es de la lista se borra; las de la lista se quedan.
        if (old != null && old != name && dao.resourcesOf(planId).none { it.value == old }) media.delete(old)
    }

    override suspend fun addResource(resource: PlanResource) {
        if (dao.plan(resource.planId) != null) dao.upsert(resource.asEntity())
    }

    override suspend fun addLink(planId: String, url: String, label: String) {
        if (dao.plan(planId) == null) return
        dao.upsert(PlanResource(planId = planId, kind = ResourceKind.ENLACE, value = url, label = label.trim()).asEntity())
    }

    override suspend fun deleteResource(resource: PlanResource) {
        dao.delete(resource.asEntity())
        if (resource.kind == ResourceKind.ENLACE) return
        val plan = dao.plan(resource.planId)?.asModel()
        if (plan?.photo == resource.value) save(plan.copy(photo = null))
        media.delete(resource.value)
    }
}
