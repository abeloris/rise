package es.rise.core.model

import java.time.LocalDate

/**
 * Convierte los planes creados en la app en el contenido del Wrap del regalo:
 * lo conseguido pasa a recuerdos (y a diapositivas con su foto) y lo pendiente, a propuestas.
 * Devuelve también qué ficheros de `media/` hay que llevar a `assets/wrap/`.
 */
object GiftBuilder {
    data class Gift(val content: WrapContent, val files: Set<String>)

    fun build(plans: List<PlanWithProgress>): Gift {
        val files = mutableSetOf<String>()
        val done = plans.filter { it.plan.status == PlanStatus.CONSEGUIDO }.sortedBy { it.plan.achievedAt }
        val pending = plans.filter { it.plan.status != PlanStatus.CONSEGUIDO }.sortedBy { it.plan.createdAt }

        val memories = done.map { item ->
            val plan = item.plan
            // La polaroid primero, luego el resto de fotos del recuerdo.
            val photos = (listOfNotNull(item.cover) + item.memories.map { it.value }).distinct()
            files += photos
            WrapMemory(
                id = idOf(plan),
                titulo = plan.title,
                categoria = plan.category.key,
                fecha = plan.achievedAt?.let { Dates.dateOf(it).toString() },
                conQuien = plan.withWhom,
                motivo = plan.reason,
                loMejor = plan.memoryNote,
                fotos = photos,
            )
        }
        val proposals = pending.map { item ->
            val plan = item.plan
            val photos = item.planning.filter { it.kind == ResourceKind.FOTO }.map { it.value }
            files += photos
            WrapProposal(
                id = idOf(plan),
                titulo = plan.title,
                categoria = plan.category.key,
                tipo = if (plan.kind == PlanKind.PROGRESO) "progreso" else "puntual",
                motivo = plan.reason,
                conQuien = plan.withWhom,
                cuando = when (plan.whenKind) {
                    WhenKind.ESTE_FINDE -> "este_finde"
                    WhenKind.ESTE_MES -> "este_mes"
                    WhenKind.ESTE_VERANO -> "este_verano"
                    WhenKind.DIA -> plan.whenEpochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: "sin_fecha"
                    WhenKind.SIN_FECHA -> "sin_fecha"
                },
                siguientePaso = plan.nextStep,
                fotos = photos,
                enlaces = item.planning.filter { it.kind == ResourceKind.ENLACE }.map { WrapLink(it.value, it.label) },
            )
        }
        // Diapositivas de partida: una por recuerdo con su foto. Los textos se retocan a mano.
        val slides = buildList {
            add(WrapSlide(texto = "Esto va de nosotros", detalle = "Un repaso antes de empezar", segundos = 4.0))
            memories.forEach { m ->
                add(
                    WrapSlide(
                        texto = m.titulo,
                        detalle = listOf(m.fecha?.let { Dates.short(LocalDate.parse(it)) }, m.loMejor.ifBlank { null })
                            .filterNotNull().joinToString(" · "),
                        foto = m.fotos.firstOrNull(),
                    ),
                )
            }
            if (proposals.isNotEmpty()) {
                add(WrapSlide(texto = "Y ahora, lo que viene", detalle = "Te propongo unos planes. Tú decides.", segundos = 4.0))
            }
        }
        return Gift(WrapContent(diapositivas = slides, planes = proposals, recuerdos = memories), files)
    }

    /** El id de una propuesta o recuerdo: el del Wrap del que salió o el del plan. */
    private fun idOf(plan: Plan) = plan.sourceId ?: plan.id
}

/** El nombre de la categoría en el JSON del Wrap. */
val Category.key: String
    get() = when (this) {
        Category.AVENTURAS -> "aventuras"
        Category.YO -> "yo"
        Category.PROYECTOS -> "proyectos"
    }
