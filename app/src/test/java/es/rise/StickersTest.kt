package es.rise

import es.rise.core.model.BoardSticker
import es.rise.core.model.Category
import es.rise.core.model.StickerLevels
import es.rise.core.model.StickerSvg
import es.rise.core.model.SvgFilter
import es.rise.core.model.SvgGeometry
import es.rise.core.model.SvgGroup
import es.rise.core.model.SvgShape
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StickersTest {
    @Test
    fun levelsFollowTheThresholds() {
        assertEquals(listOf(0, 1, 1, 2, 2, 2, 3, 3, 3, 3, 4, 4), (0..11).map(StickerLevels::level))
    }

    @Test
    fun leadersAreTheOnesWithMostDone() {
        val done = mapOf(Category.AVENTURAS to 4, Category.YO to 1, Category.PROYECTOS to 4)
        assertEquals(setOf(Category.AVENTURAS, Category.PROYECTOS), StickerLevels.leaders(done))
        assertEquals(setOf(Category.YO), StickerLevels.leaders(mapOf(Category.AVENTURAS to 0, Category.YO to 2, Category.PROYECTOS to 1)))
        assertEquals(Category.entries.toSet(), StickerLevels.leaders(Category.entries.associateWith { 0 }))
    }

    @Test
    fun parsesCharacters() {
        val list = StickerLevels.parse(
            """[{"categoria":"proyectos","nombre":"B","niveles":["b1.svg","b2.svg"]},
               {"categoria":"aventuras","nombre":"A","representa":"El bien","niveles":["a1.svg"]},
               {"categoria":"yo","nombre":"","niveles":["c.svg"]}]""",
        )
        assertEquals(listOf("A", "B"), list.map { it.nombre })
        assertEquals("b2.svg", list[1].file(4))
        assertEquals("a1.svg", list[0].file(0))
    }

    @Test
    fun boardStickerRoundTrip() {
        val s = BoardSticker(Category.YO, 12.5f, 300f, 99)
        assertEquals(s, BoardSticker.decode(s.encode()))
        assertEquals(BoardSticker(Category.AVENTURAS), BoardSticker.decode(BoardSticker(Category.AVENTURAS).encode()))
        assertEquals(Category.PROYECTOS, BoardSticker.categoryOfBoardId("sticker:PROYECTOS"))
        assertNull(BoardSticker.categoryOfBoardId("plan-1"))
    }

    @Test
    fun readsTheSvgSubset() {
        val doc = StickerSvg.parse(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="-10 -20 100 200" width="100" height="200"><defs>
              <filter id="borde"><feGaussianBlur in="SourceAlpha" stdDeviation="9"/><feComponentTransfer result="m"><feFuncA type="linear" slope="30" intercept="-1.2"/></feComponentTransfer><feFlood flood-color="#fff"/></filter>
              <filter id="s3"><feGaussianBlur stdDeviation="3"/></filter>
              <clipPath id="c"><path d="M0 0L10 0L10 10Z"/></clipPath></defs>
              <g filter="url(#borde)" stroke-linecap="round"><g clip-path="url(#c)" transform="translate(5 6)">
              <path d="M1 2C3 4 5 6 7 8Q9 10 11 12L-1.5-.5Z" fill="#a0b0c0" fill-opacity=".5" stroke="#000" stroke-width="2"/>
              <ellipse cx="3" cy="4" rx="5" ry="6" fill="none" stroke="#fff" filter="url(#s3)"/></g></g></svg>""",
        )
        assertEquals(-10f, doc.x)
        assertEquals(0.5f, doc.aspect)
        assertEquals(SvgFilter.Outline(9f, 30f, -1.2f, 0xFFFFFFFF.toInt()), doc.filters["borde"])
        assertEquals(SvgFilter.Blur(3f), doc.filters["s3"])
        assertEquals(1, doc.clips["c"]!!.size)
        val outer = doc.nodes.single() as SvgGroup
        assertEquals("borde", outer.filter)
        assertEquals(true, outer.roundCaps)
        val inner = outer.children.single() as SvgGroup
        assertEquals("c", inner.clip)
        assertArrayEquals(floatArrayOf(1f, 0f, 0f, 1f, 5f, 6f), inner.transform, 0.0001f)
        val path = inner.children[0] as SvgShape
        val geometry = path.geometry as SvgGeometry.Path
        assertEquals("MCQLZ", String(geometry.commands))
        assertArrayEquals(floatArrayOf(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f, -1.5f, -0.5f), geometry.coords, 0.0001f)
        assertEquals(0x80A0B0C0.toInt(), path.fill)
        assertEquals(0xFF000000.toInt(), path.stroke)
        val ellipse = inner.children[1] as SvgShape
        assertNull(ellipse.fill)
        assertEquals("s3", ellipse.filter)
        assertTrue(ellipse.geometry is SvgGeometry.Ellipse)
    }

    @Test
    fun rotateAroundAPoint() {
        val m = StickerSvg.transform("rotate(90 10 0)")
        // (20, 0) gira 90° alrededor de (10, 0) y queda en (10, 10).
        val x = m[0] * 20 + m[2] * 0 + m[4]
        val y = m[1] * 20 + m[3] * 0 + m[5]
        assertEquals(10f, x, 0.001f)
        assertEquals(10f, y, 0.001f)
    }

    /** Los de verdad, si están (no van en la repo): que se lean enteros. */
    @Test
    fun theRealStickersParse() {
        val dir = java.io.File("src/debug/assets/wrap")
        val files = dir.listFiles { f -> f.name.endsWith(".svg") }.orEmpty()
        files.forEach { f ->
            val doc = StickerSvg.parse(f.readText())
            assertTrue(f.name, doc.nodes.isNotEmpty())
            assertTrue(f.name, doc.filters.values.any { it is SvgFilter.Outline })
        }
        java.io.File(dir, "personajes.json").takeIf { it.isFile }?.let { json ->
            val list = StickerLevels.parse(json.readText())
            assertEquals(3, list.size)
            list.flatMap { it.niveles }.forEach { assertTrue(it, java.io.File(dir, it).isFile) }
        }
    }
}
