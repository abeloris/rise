package es.rise.feature.home

import kotlin.math.max

/** Una pieza para el tablero: dónde la dejó el usuario (null, sin colocar) y si es ancha. */
data class BoardInput(val id: String, val wide: Boolean, val x: Float? = null, val y: Float? = null, val z: Long = 0)

/** Dónde se dibuja: en dp, desde la esquina de arriba a la izquierda del tablero. */
data class BoardSpot(val id: String, val x: Float, val y: Float, val wide: Boolean, val placed: Boolean)

/**
 * El tablero del corcho: más ancho que la pantalla, con huecos de [CELL_W] × [CELL_H]. Las piezas
 * que se han movido a mano se quedan donde se dejaron; las demás van a los huecos libres, de la
 * más nueva (arriba a la izquierda) a la más vieja, un poco descolocadas, como clavadas a mano.
 */
object Board {
    const val COLS = 5
    const val CELL_W = 196f
    const val CELL_H = 264f
    const val MARGIN = 24f
    const val PIECE_W = 168f

    /** Lo que se cuenta como alto de una pieza para saber si se ve (va sobrado: las hay más altas). */
    const val PIECE_H = 300f

    const val WIDTH = MARGIN * 2 + COLS * CELL_W

    /** Ancho de un personaje colgado. */
    const val STICKER_W = 118f

    /** Donde va un personaje recién colgado: a la vista al entrar, montado sobre las esquinas de las piezas. */
    fun stickerHome(category: es.rise.core.model.Category): Pair<Float, Float> = when (category.ordinal % 3) {
        0 -> MARGIN + CELL_W * 0.62f to CELL_H * 0.6f
        1 -> MARGIN + CELL_W * 1.45f to CELL_H * 1.55f
        else -> MARGIN + CELL_W * 0.1f to CELL_H * 2.45f
    }

    fun stickerTilt(category: es.rise.core.model.Category): Float = when (category.ordinal % 3) {
        0 -> -6f
        1 -> 5f
        else -> -3f
    }

    fun width(wide: Boolean) = if (wide) CELL_W + PIECE_W else PIECE_W

    /**
     * Coloca [items] (en el orden del corcho, lo más nuevo primero). Devuelve el orden de dibujo:
     * debajo las que coloca Rise (las viejas al fondo), encima las movidas, la última movida arriba.
     */
    fun arrange(items: List<BoardInput>): List<BoardSpot> {
        val taken = HashSet<Long>()
        fun cell(row: Int, col: Int) = row.toLong() * COLS + col
        items.filter { it.x != null && it.y != null }.forEach { item ->
            val col = ((item.x!! - MARGIN + PIECE_W / 2) / CELL_W).toInt().coerceIn(0, COLS - 1)
            val row = max(0, ((item.y!! - MARGIN + CELL_H / 3) / CELL_H).toInt())
            taken += cell(row, col)
            if (item.wide && col + 1 < COLS) taken += cell(row, col + 1)
        }
        val auto = ArrayList<BoardSpot>()
        var row = 0
        var col = 0
        items.filter { it.x == null || it.y == null }.forEach { item ->
            // El primer hueco libre (dos seguidos si es ancha), mirando fila a fila.
            fun fits(r: Int, c: Int) = cell(r, c) !in taken && (!item.wide || (c + 1 < COLS && cell(r, c + 1) !in taken))
            var r = row
            var c = col
            while (!fits(r, c)) {
                c++
                if (c >= COLS) { c = 0; r++ }
            }
            taken += cell(r, c)
            if (item.wide) taken += cell(r, c + 1)
            // Lo ya recorrido sin huecos no se vuelve a mirar.
            while (cell(row, col) in taken) {
                col++
                if (col >= COLS) { col = 0; row++ }
            }
            val seed = item.id.hashCode()
            val jx = Math.floorMod(seed, 21) - 10
            val jy = Math.floorMod(seed / 21, 25)
            auto += BoardSpot(
                item.id,
                x = MARGIN + c * CELL_W + (CELL_W - PIECE_W) / 2 + jx,
                y = MARGIN + r * CELL_H + jy,
                wide = item.wide,
                placed = false,
            )
        }
        val placed = items.filter { it.x != null && it.y != null }
            .sortedBy { it.z }
            .map { BoardSpot(it.id, clampX(it.x!!, it.wide), max(0f, it.y!!), it.wide, placed = true) }
        return auto.asReversed() + placed
    }

    /** Alto del tablero: hasta la pieza más baja y una fila más, para poder llevar cosas abajo. */
    fun height(spots: List<BoardSpot>): Float = (spots.maxOfOrNull { it.y } ?: 0f) + CELL_H + PIECE_H

    fun clampX(x: Float, wide: Boolean) = x.coerceIn(0f, WIDTH - width(wide))
}
