package es.rise

import es.rise.core.model.Category
import es.rise.core.model.GiftBuilder
import es.rise.core.model.Plan
import es.rise.core.model.PlanResource
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.ResourceKind
import es.rise.core.model.WhenKind
import es.rise.core.model.WrapParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GiftBuilderTest {
    private fun millis(date: LocalDate) = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun doneBecomeMemoriesAndPendingBecomeProposals() {
        val trip = Plan(title = "Aquel viaje", category = Category.AVENTURAS, status = PlanStatus.CONSEGUIDO, achievedAt = millis(LocalDate.of(2025, 7, 1)), memoryNote = "El atardecer")
        val idea = Plan(title = "Ir a un concierto", category = Category.YO, whenKind = WhenKind.ESTE_VERANO)
        val gift = GiftBuilder.build(
            listOf(
                PlanWithProgress(
                    trip,
                    emptyList(),
                    listOf(
                        PlanResource(planId = trip.id, kind = ResourceKind.RECUERDO, value = "a.jpg"),
                        PlanResource(planId = trip.id, kind = ResourceKind.RECUERDO, value = "b.jpg"),
                    ),
                ),
                PlanWithProgress(idea, emptyList(), listOf(PlanResource(planId = idea.id, kind = ResourceKind.ENLACE, value = "https://a.es"))),
            ),
        )
        val memory = gift.content.recuerdos.single()
        assertEquals("2025-07-01", memory.fecha)
        assertEquals(listOf("a.jpg", "b.jpg"), memory.fotos)
        assertEquals("El atardecer", memory.loMejor)
        val proposal = gift.content.planes.single()
        assertEquals("yo", proposal.categoria)
        assertEquals("este_verano", proposal.cuando)
        assertEquals("https://a.es", proposal.enlaces.single().url)
        assertEquals(setOf("a.jpg", "b.jpg"), gift.files)
        // Una diapositiva por recuerdo, con su foto, entre la de entrada y la de salida.
        assertEquals("a.jpg", gift.content.diapositivas[1].foto)

        // Lo que se exporta se vuelve a leer igual, y el recuerdo vuelve al corcho con su día.
        val again = WrapParser.parse(WrapParser.write(gift.content))
        assertEquals(gift.content.recuerdos, again.recuerdos)
        val plan = again.recuerdos.single().toPlan()
        assertEquals(PlanStatus.CONSEGUIDO, plan.status)
        assertEquals(millis(LocalDate.of(2025, 7, 1)), plan.achievedAt)
    }
}
