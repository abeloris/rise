package es.rise.core.data

import android.content.res.AssetManager
import es.rise.core.model.Links
import es.rise.core.model.MemoryPages
import es.rise.core.model.MAX_EN_MARCHA
import es.rise.core.model.PlanResource
import es.rise.core.model.ResourceKind
import es.rise.core.model.PlanStatus
import es.rise.core.model.WrapContent
import es.rise.core.model.WrapParser
import es.rise.core.model.WrapProposal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class Decision { ME_APUNTO, ALGUN_DIA, QUITAR }

interface WrapRepository {
    /** null si no hay Wrap o el archivo no se entiende. */
    suspend fun content(): WrapContent?

    suspend fun pendingProposals(content: WrapContent): List<WrapProposal>

    /** Guarda la respuesta y devuelve dónde ha quedado el plan (null si se ha quitado). */
    suspend fun decide(proposal: WrapProposal, decision: Decision): PlanStatus?

    /** Mete en el corcho los recuerdos que aún no están (cada uno una sola vez). */
    suspend fun addMemories(content: WrapContent)

    /** Un fichero de texto del Wrap (los personajes y sus SVG); null si no está. */
    suspend fun readText(name: String): String?

    /**
     * Dónde están las fotos y vídeos del Wrap, acabado en «/»: el regalo descargado
     * (`files/regalo/`) o, si no hay, `assets/wrap` (solo en la de pruebas).
     */
    fun mediaBase(): String = "file:///android_asset/wrap/"

    /** Los `textos` del regalo, al día cada vez que se lee [content]. */
    val texts: kotlinx.coroutines.flow.StateFlow<Map<String, String>> get() = NO_TEXTS
}

private val NO_TEXTS = kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, String>())

/** Los recuerdos ya metidos se apuntan con este prefijo junto a las propuestas contestadas. */
internal const val MEMORY_PREFIX = "recuerdo:"

class AssetsWrapRepository(
    private val assets: AssetManager,
    private val plans: PlansRepository,
    private val userData: UserDataRepository,
    private val media: MediaFiles,
    /** El regalo descargado (si lo hay, manda él; si no, el de `assets/wrap`, que solo trae la de pruebas). */
    private val giftDir: java.io.File? = null,
) : WrapRepository {
    private fun open(name: String): java.io.InputStream? {
        val gift = giftDir?.let { java.io.File(it, "historia.json") }
        if (gift != null && gift.isFile) return runCatching { java.io.File(giftDir, name).inputStream() }.getOrNull()
        return runCatching { assets.open("wrap/$name") }.getOrNull()
    }

    override fun mediaBase(): String {
        val dir = giftDir?.takeIf { java.io.File(it, "historia.json").isFile } ?: return super.mediaBase()
        return android.net.Uri.fromFile(dir).toString().trimEnd('/') + "/"
    }

    private val _texts = kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, String>())
    override val texts: kotlinx.coroutines.flow.StateFlow<Map<String, String>> = _texts

    override suspend fun content(): WrapContent? = withContext(Dispatchers.IO) {
        runCatching { open("historia.json")?.bufferedReader()?.use { WrapParser.parse(it.readText()) } }.getOrNull()
            .also { _texts.value = it?.textos.orEmpty() }
    }

    override suspend fun pendingProposals(content: WrapContent): List<WrapProposal> {
        val decided = userData.wrapDecided()
        return content.planes.filter { it.id !in decided }
    }

    override suspend fun decide(proposal: WrapProposal, decision: Decision): PlanStatus? {
        userData.addWrapDecided(proposal.id)
        val status = when (decision) {
            Decision.QUITAR -> return null
            Decision.ALGUN_DIA -> PlanStatus.ALGUN_DIA
            Decision.ME_APUNTO -> {
                val active = plans.plans.first().count { it.plan.status == PlanStatus.EN_MARCHA }
                if (active < MAX_EN_MARCHA) PlanStatus.EN_MARCHA else PlanStatus.ALGUN_DIA
            }
        }
        val plan = proposal.toPlan(status)
        plans.save(plan)
        proposal.fotos.forEach { photo -> copyAsset(photo)?.let { plans.addResource(PlanResource(planId = plan.id, kind = ResourceKind.FOTO, value = it)) } }
        proposal.enlaces.forEach { link -> Links.normalize(link.url)?.let { plans.addLink(plan.id, it, link.nombre) } }
        return status
    }

    override suspend fun addMemories(content: WrapContent) {
        val done = userData.wrapDecided()
        content.recuerdos.filter { MEMORY_PREFIX + it.id !in done }.forEach { memory ->
            val plan = memory.toPlan()
            plans.save(plan)
            val copied = mutableMapOf<String, String>()
            memory.fotos.forEachIndexed { i, photo ->
                val name = copyAsset(photo) ?: return@forEachIndexed
                copied[photo] = name
                // Para que salgan en orden aunque se copien en el mismo milisegundo.
                plans.addResource(PlanResource(planId = plan.id, kind = ResourceKind.RECUERDO, value = name, createdAt = plan.createdAt + i))
            }
            // Su corchito, con los nombres de las fotos ya copiadas.
            memory.pagina?.let { page ->
                val items = page.items.mapNotNull { item ->
                    if (item.photo == null) item else copied[item.photo]?.let { item.copy(photo = it) }
                }
                val hidden = page.hidden.map { copied[it] ?: it }
                plans.setPage(plan.id, MemoryPages.write(page.copy(items = items, hidden = hidden)))
            }
            userData.addWrapDecided(MEMORY_PREFIX + memory.id)
        }
    }

    override suspend fun readText(name: String): String? = withContext(Dispatchers.IO) {
        if (!MediaFiles.isSafeName(name)) return@withContext null
        runCatching { open(name)?.bufferedReader()?.use { it.readText() } }.getOrNull()
    }

    private suspend fun copyAsset(name: String): String? {
        if (!MediaFiles.isSafeName(name)) return null
        val input = withContext(Dispatchers.IO) { open(name) } ?: return null
        return media.copyIn(input, name.substringAfterLast('.', "jpg"))
    }
}
