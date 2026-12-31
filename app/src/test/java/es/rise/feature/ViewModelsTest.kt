package es.rise.feature

import es.rise.R
import es.rise.core.data.Decision
import es.rise.core.data.UserMessages
import es.rise.core.model.Category
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.model.WrapContent
import es.rise.core.model.WrapProposal
import es.rise.core.model.WrapSlide
import es.rise.feature.edit.PlanEditUiState
import es.rise.feature.edit.PlanEditViewModel
import es.rise.feature.home.HomeUiState
import es.rise.feature.home.HomeViewModel
import es.rise.feature.wrap.DecisionResult
import es.rise.feature.wrap.WrapUiState
import es.rise.feature.wrap.WrapViewModel
import es.rise.testing.FakeBackupRepository
import es.rise.testing.FakePlansRepository
import es.rise.testing.FakeUserDataRepository
import es.rise.testing.FakeWrapRepository
import es.rise.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ViewModelsTest {
    @get:Rule
    val main = MainDispatcherRule()

    private fun plan(title: String, status: PlanStatus, achievedAt: Long? = null) =
        Plan(title = title, category = Category.AVENTURAS, status = status, achievedAt = achievedAt)

    private val content = WrapContent(
        diapositivas = listOf(WrapSlide(texto = "Hola")),
        planes = listOf(WrapProposal(id = "a", titulo = "Uno"), WrapProposal(id = "b", titulo = "Dos")),
    )

    @Test
    fun homeSplitsPlansBySection() = runTest(main.dispatcher) {
        val plans = FakePlansRepository(
            listOf(
                plan("idea", PlanStatus.ALGUN_DIA),
                plan("viejo", PlanStatus.CONSEGUIDO, achievedAt = 1),
                plan("nuevo", PlanStatus.CONSEGUIDO, achievedAt = 2),
                plan("ahora", PlanStatus.EN_MARCHA),
            ),
        )
        val vm = HomeViewModel(plans, UserMessages())
        backgroundScope.launch { vm.uiState.collect {} }
        val state = vm.uiState.value as HomeUiState.Success
        assertEquals(listOf("ahora"), state.enMarcha.map { it.plan.title })
        assertEquals(listOf("idea"), state.algunDia.map { it.plan.title })
        assertEquals(listOf("nuevo", "viejo"), state.corcho.map { it.plan.title })
    }

    @Test
    fun startingWithManyInMarchaStillStarts() = runTest(main.dispatcher) {
        val full = List(3) { plan("p$it", PlanStatus.EN_MARCHA) }
        val idea = plan("idea", PlanStatus.ALGUN_DIA)
        val plans = FakePlansRepository(full + idea)
        val messages = UserMessages()
        val received = mutableListOf<Int>()
        backgroundScope.launch { messages.messages.collect { received += it } }
        HomeViewModel(plans, messages).start(idea)
        // Sin límite: cada uno sabe cuántos puede llevar a la vez.
        assertEquals(PlanStatus.EN_MARCHA, plans.current.first { it.id == idea.id }.status)
        assertTrue(R.string.message_full !in received)
    }

    @Test
    fun wrapGoesFromStoryToProposalsAndRemembersAnswers() = runTest(main.dispatcher) {
        val plans = FakePlansRepository()
        val userData = FakeUserDataRepository()
        val vm = WrapViewModel(FakeWrapRepository(content, plans, userData), userData)
        assertTrue(userData.wrapSeen.first())
        assertTrue(vm.uiState.value is WrapUiState.Story)

        vm.storyFinished()
        vm.decide(Decision.ME_APUNTO)
        vm.decide(Decision.QUITAR)
        val state = vm.uiState.value as WrapUiState.Proposals
        assertEquals(2, state.index)
        assertEquals(DecisionResult.QUITADO, state.last)
        assertEquals(listOf(PlanStatus.EN_MARCHA), plans.current.map { it.status })
        assertEquals(setOf("a", "b"), userData.wrapDecided())

        // La segunda vez ya no hay nada que proponer.
        val again = WrapViewModel(FakeWrapRepository(content, plans, userData), userData)
        again.storyFinished()
        assertEquals(WrapUiState.Done, again.uiState.value)
    }

    @Test
    fun meApuntoWithManyInMarchaStartsIt() = runTest(main.dispatcher) {
        val plans = FakePlansRepository(List(3) { plan("p$it", PlanStatus.EN_MARCHA) })
        val userData = FakeUserDataRepository()
        val vm = WrapViewModel(FakeWrapRepository(content.copy(diapositivas = emptyList()), plans, userData), userData)
        // Sin diapositivas se va directo a las propuestas.
        assertTrue(vm.uiState.value is WrapUiState.Proposals)
        vm.decide(Decision.ME_APUNTO)
        assertEquals(DecisionResult.EN_MARCHA, (vm.uiState.value as WrapUiState.Proposals).last)
        assertEquals(PlanStatus.EN_MARCHA, plans.current.first { it.sourceId == "a" }.status)
    }

    @Test
    fun wrapWithoutContentIsEmpty() = runTest(main.dispatcher) {
        val userData = FakeUserDataRepository()
        val vm = WrapViewModel(FakeWrapRepository(null, FakePlansRepository(), userData), userData)
        assertEquals(WrapUiState.Empty, vm.uiState.value)
    }

    @Test
    fun newPlanCanAlwaysStart() = runTest(main.dispatcher) {
        val plans = FakePlansRepository(List(3) { plan("p$it", PlanStatus.EN_MARCHA) })
        val messages = UserMessages()
        val received = mutableListOf<Int>()
        backgroundScope.launch { messages.messages.collect { received += it } }
        val vm = PlanEditViewModel(null, plans, messages, backgroundScope)
        backgroundScope.launch { vm.uiState.collect {} }
        val ready = vm.uiState.value as PlanEditUiState.Ready
        assertTrue(ready.isNew)
        assertTrue(ready.canStart)

        vm.saveAndStart(ready.plan.copy(title = "Nuevo"))
        assertEquals(PlanStatus.EN_MARCHA, plans.current.first { it.title == "Nuevo" }.status)
        assertTrue(R.string.message_full_saved !in received)
    }

    @Test
    fun newPlanSavesItsLinksAndRemovedOnesAreDropped() = runTest(main.dispatcher) {
        val plans = FakePlansRepository()
        val vm = PlanEditViewModel(null, plans, UserMessages(), backgroundScope)
        backgroundScope.launch { vm.uiState.collect {} }
        vm.addLink("https://a.es", "A")
        vm.addLink("https://b.es", "")
        val ready = vm.uiState.value as PlanEditUiState.Ready
        vm.remove(ready.resources.last().key)
        vm.save(ready.plan.copy(title = "Viaje"))
        assertEquals(listOf("https://a.es"), plans.resources.map { it.value })
        assertEquals(ready.plan.id, plans.resources.single().planId)
    }

    @Test
    fun editingDeletesTheResourcesThatWereRemoved() = runTest(main.dispatcher) {
        val existing = plan("viaje", PlanStatus.ALGUN_DIA)
        val plans = FakePlansRepository(listOf(existing))
        plans.addLink(existing.id, "https://a.es", "")
        val vm = PlanEditViewModel(existing.id, plans, UserMessages(), backgroundScope)
        backgroundScope.launch { vm.uiState.collect {} }
        val ready = vm.uiState.value as PlanEditUiState.Ready
        assertEquals(1, ready.resources.size)
        vm.remove(ready.resources.single().key)
        vm.save(existing)
        assertTrue(plans.resources.isEmpty())
    }

    @Test
    fun donePlanGoesStraightToTheCorcho() = runTest(main.dispatcher) {
        val plans = FakePlansRepository()
        val vm = PlanEditViewModel(null, plans, UserMessages(), backgroundScope)
        backgroundScope.launch { vm.uiState.collect {} }
        val ready = vm.uiState.value as PlanEditUiState.Ready
        val day = java.time.LocalDate.of(2026, 8, 15)
        vm.setDone(true)
        vm.saveDone(ready.plan.copy(title = "Ver el mar"), day.toEpochDay())
        val saved = plans.current.single()
        assertEquals(PlanStatus.CONSEGUIDO, saved.status)
        assertEquals(day, es.rise.core.model.Dates.dateOf(saved.achievedAt!!))
    }

    @Test
    fun saveAndAnotherStartsACleanFormInTheSameMode() = runTest(main.dispatcher) {
        val plans = FakePlansRepository()
        val vm = PlanEditViewModel(null, plans, UserMessages(), backgroundScope, startDone = true)
        backgroundScope.launch { vm.uiState.collect {} }
        val first = vm.uiState.value as PlanEditUiState.Ready
        assertTrue(first.done)
        vm.addLink("https://a.es", "")
        vm.saveDone(first.plan.copy(title = "Uno", category = Category.YO), java.time.LocalDate.of(2026, 1, 1).toEpochDay(), another = true)
        val second = vm.uiState.value as PlanEditUiState.Ready
        assertTrue(second.done)
        assertTrue(second.plan.id != first.plan.id)
        assertTrue(second.resources.isEmpty())
        // Se queda la categoría, para apuntar varios parecidos seguidos.
        assertEquals(Category.YO, second.plan.category)
        assertEquals(1, plans.current.size)
    }

    @Test
    fun memoryOfTheDayComesFromTheCorcho() = runTest(main.dispatcher) {
        val plans = FakePlansRepository(listOf(plan("a", PlanStatus.CONSEGUIDO, 1), plan("b", PlanStatus.CONSEGUIDO, 2), plan("c", PlanStatus.ALGUN_DIA)))
        val vm = HomeViewModel(plans, UserMessages(), today = { java.time.LocalDate.ofEpochDay(1) })
        backgroundScope.launch { vm.uiState.collect {} }
        val state = vm.uiState.value as HomeUiState.Success
        assertEquals(PlanStatus.CONSEGUIDO, state.memory!!.plan.status)
    }

    @Test
    fun wrapPutsItsMemoriesInTheCorchoOnce() = runTest(main.dispatcher) {
        val plans = FakePlansRepository()
        val userData = FakeUserDataRepository()
        val withMemories = content.copy(recuerdos = listOf(es.rise.core.model.WrapMemory(id = "m", titulo = "Aquel viaje", fecha = "2025-07-01")))
        WrapViewModel(FakeWrapRepository(withMemories, plans, userData), userData)
        WrapViewModel(FakeWrapRepository(withMemories, plans, userData), userData)
        assertEquals(listOf("Aquel viaje"), plans.current.filter { it.status == PlanStatus.CONSEGUIDO }.map { it.title })
    }
}
