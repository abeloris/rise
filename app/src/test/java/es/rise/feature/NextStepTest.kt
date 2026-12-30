package es.rise.feature

import es.rise.core.data.UserMessages
import es.rise.core.model.Category
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.model.Steps
import es.rise.core.model.firstStep
import es.rise.core.model.steps
import es.rise.feature.home.HomeViewModel
import es.rise.testing.FakePlansRepository
import es.rise.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NextStepTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val camping = Plan(
        id = "p",
        title = "Acampar en la montaña",
        category = Category.AVENTURAS,
        status = PlanStatus.EN_MARCHA,
        nextStep = "Planificar la ruta\nReservar el refugio",
    )

    @Test
    fun aDoneStepLeavesTheNextOnTopAndThePlanEnMarcha() {
        val plans = FakePlansRepository(listOf(camping))
        val vm = HomeViewModel(plans, UserMessages())

        vm.completeStep(camping)
        val after = plans.current.single()
        assertEquals(PlanStatus.EN_MARCHA, after.status)
        assertEquals("Reservar el refugio", after.firstStep)

        vm.completeStep(after)
        assertEquals("", plans.current.single().nextStep)

        vm.setSteps(plans.current.single(), "  Mirar el tiempo \n\n Preparar la mochila ")
        assertEquals(listOf("Mirar el tiempo", "Preparar la mochila"), plans.current.single().steps)
    }

    @Test
    fun undoingAchievedPutsItBackEnMarcha() {
        val plans = FakePlansRepository(listOf(camping))
        val vm = HomeViewModel(plans, UserMessages())

        vm.achieve(camping)
        assertEquals(PlanStatus.CONSEGUIDO, plans.current.single().status)
        vm.unachieve(camping)
        assertEquals(PlanStatus.EN_MARCHA, plans.current.single().status)
        assertEquals(camping.nextStep, plans.current.single().nextStep)
    }

    @Test
    fun changingTheFirstStepKeepsTheRest() {
        assertEquals("Mirar mapas\nB", Steps.withFirst("A\nB", " Mirar mapas "))
        assertEquals("B", Steps.withFirst("A\nB", ""))
        assertEquals("Nuevo", Steps.withFirst("", "Nuevo"))
    }
}
