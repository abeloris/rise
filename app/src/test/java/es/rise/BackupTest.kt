package es.rise

import es.rise.core.data.Backup
import es.rise.core.data.BackupData
import es.rise.core.data.BackupException
import es.rise.core.model.Category
import es.rise.core.model.MediaType
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanResource
import es.rise.core.model.Progress
import es.rise.core.model.ResourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupTest {
    @Test
    fun roundTripKeepsDataAndMedia() {
        val source = Files.createTempDirectory("media").toFile()
        source.resolve("foto.jpg").writeText("jpg")
        source.resolve("suelto.jpg").writeText("no va en la copia")
        val plan = Plan(title = "Surf", category = Category.AVENTURAS, status = PlanStatus.CONSEGUIDO, photo = "foto.jpg")
        val progress = Progress(planId = plan.id, epochDay = 20_000, note = "primer día", media = "nofalta.mp4", mediaType = MediaType.VIDEO)
        source.resolve("captura.png").writeText("png")
        val resources = listOf(
            PlanResource(planId = plan.id, kind = ResourceKind.FOTO, value = "captura.png"),
            PlanResource(planId = plan.id, kind = ResourceKind.ENLACE, value = "https://a.es", label = "A"),
        )
        val data = BackupData(plans = listOf(plan), progress = listOf(progress), resources = resources, wrapDecided = listOf("x"))

        val out = ByteArrayOutputStream()
        Backup.write(data, source, out)
        val target = Files.createTempDirectory("import").toFile()
        val read = Backup.read(ByteArrayInputStream(out.toByteArray()), target)

        assertEquals(data, read)
        assertEquals("jpg", target.resolve("foto.jpg").readText())
        assertEquals("png", target.resolve("captura.png").readText())
        assertFalse(target.resolve("suelto.jpg").exists())
    }

    /** Las copias de antes de las fotos y enlaces se siguen leyendo. */
    @Test
    fun readsFormatOne() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("rise.json"))
            zip.write("""{"format":1,"plans":[],"progress":[]}""".toByteArray())
            zip.closeEntry()
        }
        val read = Backup.read(ByteArrayInputStream(out.toByteArray()), Files.createTempDirectory("import").toFile())
        assertTrue(read.resources.isEmpty())
    }

    @Test
    fun ignoresPathsOutsideMedia() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("rise.json"))
            zip.write("""{"plans":[],"progress":[]}""".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("media/../../malo.txt"))
            zip.write("x".toByteArray())
            zip.closeEntry()
        }
        val target = Files.createTempDirectory("import").toFile()
        Backup.read(ByteArrayInputStream(out.toByteArray()), target)
        assertTrue(target.listFiles()!!.isEmpty())
        assertFalse(target.parentFile!!.resolve("malo.txt").exists())
    }

    @Test(expected = BackupException::class)
    fun rejectsOtherZips() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("otra.txt"))
            zip.closeEntry()
        }
        Backup.read(ByteArrayInputStream(out.toByteArray()), Files.createTempDirectory("import").toFile())
    }
}
