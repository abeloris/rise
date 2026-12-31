package es.rise

import es.rise.core.model.Category
import es.rise.core.model.Figure
import es.rise.core.model.PinPiece
import es.rise.core.model.Plan
import es.rise.core.model.PlanResource
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.ResourceKind
import es.rise.core.model.figure
import es.rise.core.model.withPinFrom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinPieceTest {
    private fun plan(category: Category, piece: PinPiece? = null) =
        Plan(id = "p", title = "Rise", category = category, status = PlanStatus.CONSEGUIDO, piece = piece)

    private fun photos(vararg names: String) = names.mapIndexed { i, name ->
        PlanResource(planId = "p", kind = ResourceKind.RECUERDO, value = name, createdAt = i.toLong())
    }

    @Test
    fun eachCategoryHasItsPiece() {
        assertEquals(PinPiece.POLAROID, PlanWithProgress(plan(Category.AVENTURAS), emptyList()).piece)
        assertEquals(PinPiece.PEGATINA, PlanWithProgress(plan(Category.PROYECTOS), emptyList()).piece)
    }

    @Test
    fun yoPicksWhatThePlanHas() {
        assertEquals(PinPiece.NOTA, PlanWithProgress(plan(Category.YO), emptyList()).piece)
        assertEquals(PinPiece.POLAROID, PlanWithProgress(plan(Category.YO), emptyList(), photos("a.jpg")).piece)
        assertEquals(PinPiece.ANTES_DESPUES, PlanWithProgress(plan(Category.YO), emptyList(), photos("a.jpg", "b.jpg")).piece)
        val withFigure = plan(Category.YO).copy(figureFrom = "82", figureTo = "75", figureUnit = "kg")
        assertEquals(PinPiece.CIFRA, PlanWithProgress(withFigure, emptyList(), photos("a.jpg", "b.jpg")).piece)
    }

    @Test
    fun aFigureWithoutNumbersShowsAsANote() {
        val item = PlanWithProgress(plan(Category.AVENTURAS, PinPiece.CIFRA).copy(figureFrom = "5"), emptyList())
        assertEquals(PinPiece.CIFRA, item.chosenPiece)
        assertEquals(PinPiece.NOTA, item.piece)
    }

    @Test
    fun beforeAndAfterUsesChosenPhotosOrOldestAndCover() {
        val chosen = PlanWithProgress(plan(Category.YO).copy(pinned = listOf("c.jpg", "a.jpg")), emptyList(), photos("a.jpg", "b.jpg", "c.jpg"))
        assertEquals("c.jpg" to "a.jpg", chosen.beforeAfter)
        val auto = PlanWithProgress(plan(Category.YO), emptyList(), photos("a.jpg", "b.jpg", "c.jpg"))
        assertEquals("b.jpg" to "a.jpg", auto.beforeAfter)
        val one = PlanWithProgress(plan(Category.YO), emptyList(), photos("a.jpg"))
        assertEquals(null to "a.jpg", one.beforeAfter)
    }

    @Test
    fun stickerFollowsThePlansFirstLinkUnlessOneIsChosen() {
        val link = PlanResource(planId = "p", kind = ResourceKind.ENLACE, value = "https://rise.app")
        val item = PlanWithProgress(plan(Category.PROYECTOS), emptyList(), listOf(link))
        assertEquals("https://rise.app", item.stickerLink)
        assertNull(item.stickerIcon)
        val chosen = item.copy(plan = item.plan.copy(pinLink = "https://otra.es"))
        assertEquals("https://otra.es", chosen.stickerLink)
    }

    @Test
    fun noteSaysTheBestPartElseTheTitle() {
        assertEquals("Rise", PlanWithProgress(plan(Category.YO), emptyList()).noteText)
        // El porqué ya no sale (se quitó de la vista).
        assertEquals("Rise", PlanWithProgress(plan(Category.YO).copy(reason = "Por mí"), emptyList()).noteText)
        assertEquals("Todo", PlanWithProgress(plan(Category.YO).copy(reason = "Por mí", memoryNote = "Todo"), emptyList()).noteText)
    }

    @Test
    fun figureDirection() {
        assertEquals(true, Figure("5", "21", "km").rising)
        assertEquals(false, Figure("82", "75,5", "kg").rising)
        assertEquals(true, Figure("0", "1.000", "descargas").rising)
        assertEquals(false, Figure("6:10", "5:30", "min/km").rising)
        assertNull(Figure("nada", "todo", "").rising)
        assertNull(plan(Category.YO).copy(figureFrom = "5").figure)
    }

    @Test
    fun savingThePieceKeepsTheRestOfThePlan() {
        val current = plan(Category.YO).copy(title = "Nuevo título", reason = "Por mí")
        val draft = plan(Category.YO, PinPiece.CIFRA).copy(title = "Viejo", figureFrom = "1", figureTo = "2", blurPhotos = true)
        val saved = current.withPinFrom(draft)
        assertEquals("Nuevo título", saved.title)
        assertEquals("Por mí", saved.reason)
        assertEquals(PinPiece.CIFRA, saved.piece)
        assertEquals(true, saved.blurPhotos)
        assertEquals("2", saved.figureTo)
    }
}
