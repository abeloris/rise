package es.rise

import es.rise.core.model.Category
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.feature.home.HomeTab
import es.rise.feature.home.HomeUiState
import es.rise.feature.home.startTab
import org.junit.Assert.assertEquals
import org.junit.Test

class StartTabTest {
    private fun item(status: PlanStatus) = PlanWithProgress(Plan(title = "x", category = Category.YO, status = status), emptyList())

    private fun state(enMarcha: Int, algunDia: Int, corcho: Int) = HomeUiState.Success(
        enMarcha = List(enMarcha) { item(PlanStatus.EN_MARCHA) },
        algunDia = List(algunDia) { item(PlanStatus.ALGUN_DIA) },
        corcho = List(corcho) { item(PlanStatus.CONSEGUIDO) },
    )

    @Test
    fun opensTheTabThatHasSomething() {
        assertEquals(HomeTab.EN_MARCHA, state(1, 5, 5).startTab())
        assertEquals(HomeTab.EN_MARCHA, state(0, 2, 5).startTab())
        assertEquals(HomeTab.CORCHO, state(0, 0, 3).startTab())
        assertEquals(HomeTab.EN_MARCHA, state(0, 0, 0).startTab())
    }
}

class SuggestionTest {
    private fun idea(title: String) = PlanWithProgress(Plan(title = title, category = Category.AVENTURAS, status = PlanStatus.ALGUN_DIA), emptyList())

    @Test
    fun alwaysSomeIdeaAndTheSameAllDay() {
        val ideas = listOf(idea("a"), idea("b"), idea("c"))
        val day = java.time.LocalDate.of(2027, 1, 1)
        // Sin límite en marcha: con muchos también se sugiere una.
        org.junit.Assert.assertNotNull(es.rise.feature.home.pickSuggestion(3, ideas, day))
        assertEquals(null, es.rise.feature.home.pickSuggestion(0, emptyList(), day))
        val today = es.rise.feature.home.pickSuggestion(1, ideas, day)
        assertEquals(today, es.rise.feature.home.pickSuggestion(2, ideas, day))
        org.junit.Assert.assertNotEquals(today, es.rise.feature.home.pickSuggestion(1, ideas, day.plusDays(1)))
    }
}
