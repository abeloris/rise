package es.rise

import es.rise.core.model.Category
import es.rise.core.model.GalleryDates
import es.rise.core.model.MediaType
import es.rise.core.model.Plan
import es.rise.core.model.PlanResource
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.Progress
import es.rise.core.model.ResourceKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class GalleryDatesTest {
    private val zone = ZoneOffset.UTC
    private fun noon(day: LocalDate) = day.atTime(12, 0).toInstant(zone).toEpochMilli()

    @Test
    fun memoriesKeepTheAchievedDayAndProgressItsOwnDay() {
        val achieved = noon(LocalDate.of(2025, 7, 1))
        val plan = Plan(id = "p", title = "Viaje", category = Category.AVENTURAS, status = PlanStatus.CONSEGUIDO, achievedAt = achieved)
        val item = PlanWithProgress(
            plan,
            progress = listOf(
                Progress(planId = "p", epochDay = LocalDate.of(2025, 6, 20).toEpochDay(), media = "avance.jpg", mediaType = MediaType.FOTO, createdAt = achieved),
            ),
            resources = listOf(
                PlanResource(planId = "p", kind = ResourceKind.RECUERDO, value = "a.jpg"),
                PlanResource(planId = "p", kind = ResourceKind.RECUERDO, value = "b.jpg"),
                PlanResource(planId = "p", kind = ResourceKind.FOTO, value = "idea.jpg"),
            ),
        )

        val entries = GalleryDates.entries(item, zone = zone)

        assertEquals(listOf("avance.jpg", "a.jpg", "b.jpg"), entries.map { it.name })
        assertEquals(noon(LocalDate.of(2025, 6, 20)), entries[0].takenAt)
        assertEquals(achieved, entries[1].takenAt)
        assertEquals(achieved + 1_000, entries[2].takenAt)
    }
}
