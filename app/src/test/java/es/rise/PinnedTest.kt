package es.rise

import es.rise.core.model.Category
import es.rise.core.model.PinLayout
import es.rise.core.model.Plan
import es.rise.core.model.PlanResource
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.ResourceKind
import org.junit.Assert.assertEquals
import org.junit.Test

class PinnedTest {
    private fun item(pinned: List<String>, layout: PinLayout) = PlanWithProgress(
        Plan(id = "p", title = "Viaje", category = Category.AVENTURAS, status = PlanStatus.CONSEGUIDO, pinned = pinned, pinLayout = layout),
        progress = emptyList(),
        resources = listOf("a.jpg", "b.jpg", "c.jpg").map { PlanResource(planId = "p", kind = ResourceKind.RECUERDO, value = it) },
    )

    @Test
    fun withoutChoiceOnlyTheCoverIsPinned() {
        val item = item(emptyList(), PinLayout.ABANICO)
        assertEquals(listOf("a.jpg"), item.pinned)
        assertEquals(PinLayout.SOLA, item.layout)
    }

    @Test
    fun chosenPhotosKeepTheirOrderAndTheFirstIsTheCover() {
        val item = item(listOf("c.jpg", "borrada.jpg", "a.jpg"), PinLayout.MONTON)
        assertEquals(listOf("c.jpg", "a.jpg"), item.pinned)
        assertEquals("c.jpg", item.cover)
        assertEquals(PinLayout.MONTON, item.layout)
    }
}
