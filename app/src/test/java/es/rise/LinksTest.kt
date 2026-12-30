package es.rise

import es.rise.core.model.Links
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinksTest {
    @Test
    fun addsHttpsWhenMissing() {
        assertEquals("https://es.wikipedia.org/wiki/Surf", Links.normalize("  es.wikipedia.org/wiki/Surf "))
        assertEquals("http://a.es", Links.normalize("http://a.es"))
    }

    @Test
    fun rejectsWhatIsNotAWebsite() {
        assertNull(Links.normalize(""))
        assertNull(Links.normalize("hola que tal"))
        assertNull(Links.normalize("javascript:alert(1)"))
        assertNull(Links.normalize("intent://x#Intent;end"))
        assertNull(Links.normalize("palabra"))
    }

    @Test
    fun showsTheHost() {
        assertEquals("youtube.com", Links.host("https://www.youtube.com/watch?v=1"))
    }
}
