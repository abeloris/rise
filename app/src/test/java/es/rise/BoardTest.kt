package es.rise

import es.rise.feature.home.Board
import es.rise.feature.home.BoardInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardTest {
    private fun cellOf(x: Float, y: Float) =
        ((y - Board.MARGIN) / Board.CELL_H).toInt() to ((x - Board.MARGIN + Board.PIECE_W / 2) / Board.CELL_W).toInt()

    @Test
    fun autoPiecesFillRowsNewestFirst() {
        val spots = Board.arrange(List(7) { BoardInput("p$it", wide = false) }).associateBy { it.id }
        assertEquals(0 to 0, cellOf(spots.getValue("p0").x, spots.getValue("p0").y))
        assertEquals(0 to 4, cellOf(spots.getValue("p4").x, spots.getValue("p4").y))
        assertEquals(1 to 0, cellOf(spots.getValue("p5").x, spots.getValue("p5").y))
    }

    @Test
    fun placedPiecesStayAndAutoOnesSkipTheirCell() {
        val x = Board.MARGIN + (Board.CELL_W - Board.PIECE_W) / 2
        val spots = Board.arrange(
            listOf(BoardInput("new", false), BoardInput("moved", false, x = x, y = Board.MARGIN, z = 5)),
        )
        val moved = spots.first { it.id == "moved" }
        assertEquals(x, moved.x)
        assertEquals(0 to 1, cellOf(spots.first { it.id == "new" }.x, spots.first { it.id == "new" }.y))
        // Lo movido se dibuja encima.
        assertEquals("moved", spots.last().id)
    }

    @Test
    fun widePiecesNeedTwoCellsInARow() {
        val spots = Board.arrange(List(4) { BoardInput("p$it", false) } + BoardInput("w", wide = true)).associateBy { it.id }
        val w = spots.getValue("w")
        assertEquals(1, cellOf(w.x, w.y).first)
        assertTrue(w.x + Board.width(true) <= Board.WIDTH)
    }

    @Test
    fun piecesCannotLeaveTheBoard() {
        val spot = Board.arrange(listOf(BoardInput("a", true, x = 5000f, y = -40f))).single()
        assertEquals(Board.WIDTH - Board.width(true), spot.x)
        assertEquals(0f, spot.y)
    }
}
