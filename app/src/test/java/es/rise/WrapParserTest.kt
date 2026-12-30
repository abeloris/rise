package es.rise

import es.rise.core.model.Category
import es.rise.core.model.PlanKind
import es.rise.core.model.PlanStatus
import es.rise.core.model.WhenKind
import es.rise.core.model.WrapParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.time.LocalDate

class WrapParserTest {
    @Test
    fun parsesAndCleans() {
        val content = WrapParser.parse(
            """
            {
              "diapositivas": [
                { "texto": "Hola", "color": "#112233", "otro": 1 },
                { "foto": "a.jpg" },
                { "detalle": "solo detalle no cuenta" }
              ],
              "planes": [
                { "id": "a", "titulo": "Surf", "categoria": "Yo", "tipo": "progreso", "con_quien": "Conmigo", "cuando": "2027-06-01" },
                { "id": "a", "titulo": "Repetido" },
                { "id": "b", "titulo": "  " }
              ]
            }
            """.trimIndent(),
        )
        assertEquals(2, content.diapositivas.size)
        assertEquals(1, content.planes.size)
        val plan = content.planes.single().toPlan(PlanStatus.EN_MARCHA, now = 5)
        assertEquals(Category.YO, plan.category)
        assertEquals(PlanKind.PROGRESO, plan.kind)
        assertEquals(WhenKind.DIA, plan.whenKind)
        assertEquals(LocalDate.of(2027, 6, 1).toEpochDay(), plan.whenEpochDay)
        assertEquals(5L, plan.startedAt)
        assertEquals("a", plan.sourceId)
    }

    @Test
    fun colors() {
        assertEquals(0xFF112233, WrapParser.parseColor("#112233"))
        assertEquals(0x80112233, WrapParser.parseColor("80112233"))
        assertNull(WrapParser.parseColor("#12"))
        assertNull(WrapParser.parseColor("verde"))
    }

    /** El archivo que va en la app tiene que leerse sin errores. */
    @Test
    fun bundledWrapIsValid() {
        // El de ejemplo solo va en la de pruebas: el de verdad llega cifrado con el regalo.
        val file = listOf("src/debug/assets/wrap/historia.json", "app/src/debug/assets/wrap/historia.json")
            .map(::File).first { it.exists() }
        val content = WrapParser.parse(file.readText())
        assert(content.diapositivas.isNotEmpty())
        assert(content.planes.isNotEmpty())
    }
}
