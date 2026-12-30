package es.rise.core.data

import android.content.ContentResolver
import android.net.Uri
import es.rise.core.model.GiftBuilder
import es.rise.core.model.WrapParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * "Preparar el regalo" (solo en la app de pruebas): un .zip con `historia.json` y las fotos,
 * listo para descomprimir en `app/src/main/assets/wrap/`.
 */
class GiftExporter(
    private val plans: PlansRepository,
    private val media: MediaFiles,
    private val resolver: ContentResolver,
) {
    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val gift = GiftBuilder.build(plans.plans.first())
        resolver.openOutputStream(uri)!!.use { out ->
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("historia.json"))
                zip.write(WrapParser.write(gift.content).toByteArray())
                zip.closeEntry()
                gift.files.sorted().forEach { name ->
                    val file = media.file(name)
                    if (!MediaFiles.isSafeName(name) || !file.isFile) return@forEach
                    zip.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }
}
