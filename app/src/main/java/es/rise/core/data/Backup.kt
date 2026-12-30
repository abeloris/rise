package es.rise.core.data

import android.content.ContentResolver
import android.net.Uri
import es.rise.core.database.PlanDao
import es.rise.core.database.asEntity
import es.rise.core.database.asModel
import es.rise.core.model.Dump
import es.rise.core.model.Plan
import es.rise.core.model.PlanResource
import es.rise.core.model.Progress
import es.rise.core.model.ResourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupData(
    val format: Int = Backup.FORMAT,
    val plans: List<Plan>,
    val progress: List<Progress>,
    /** Fotos y enlaces de los planes (desde el formato 2). */
    val resources: List<PlanResource> = emptyList(),
    /** Propuestas del Wrap ya contestadas, para no volver a ofrecerlas. */
    val wrapDecided: List<String> = emptyList(),
    /** Los dumps (qué fotos llevan; las fotos ya van con los planes). */
    val dumps: List<Dump> = emptyList(),
)

sealed class BackupException : Exception() {
    class Damaged : BackupException()
    class NotABackup : BackupException()
    class TooNew : BackupException()
}

/** Copia de seguridad: un .zip con `rise.json` y las fotos y vídeos en `media/`. */
object Backup {
    // 2: con fotos y enlaces. Una versión antigua de la app rechaza la copia en vez de perderlos.
    const val FORMAT = 2
    private const val JSON_NAME = "rise.json"
    private const val MEDIA_PREFIX = "media/"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun mediaOf(data: BackupData): Set<String> =
        (
            data.plans.mapNotNull { it.photo } + data.progress.mapNotNull { it.media } +
                data.resources.filter { it.kind != ResourceKind.ENLACE }.map { it.value }
            ).toSet()

    fun write(data: BackupData, mediaDir: File, out: OutputStream) {
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(JSON_NAME))
            zip.write(json.encodeToString(BackupData.serializer(), data).toByteArray())
            zip.closeEntry()
            for (name in mediaOf(data).sorted()) {
                val file = File(mediaDir, name)
                if (!MediaFiles.isSafeName(name) || !file.isFile) continue
                zip.putNextEntry(ZipEntry(MEDIA_PREFIX + name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** Lee la copia y deja sus ficheros en [mediaTarget]. No toca nada más. */
    fun read(input: InputStream, mediaTarget: File): BackupData {
        mediaTarget.mkdirs()
        var data: BackupData? = null
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                when {
                    entry.isDirectory -> Unit
                    name == JSON_NAME -> data = runCatching {
                        json.decodeFromString(BackupData.serializer(), zip.readBytes().decodeToString())
                    }.getOrElse { throw BackupException.Damaged() }
                    name.startsWith(MEDIA_PREFIX) -> {
                        val file = name.removePrefix(MEDIA_PREFIX)
                        if (MediaFiles.isSafeName(file)) {
                            File(mediaTarget, file).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
                zip.closeEntry()
            }
        }
        val result = data ?: throw BackupException.NotABackup()
        if (result.format > FORMAT) throw BackupException.TooNew()
        return result
    }
}

interface BackupRepository {
    suspend fun export(uri: Uri)

    /** Sustituye todo por lo de la copia. Si la copia no vale, no toca nada. */
    suspend fun import(uri: Uri)
}

class ZipBackupRepository(
    private val dao: PlanDao,
    private val media: MediaFiles,
    private val userData: UserDataRepository,
    private val resolver: ContentResolver,
    private val cacheDir: File,
) : BackupRepository {
    override suspend fun export(uri: Uri): Unit = withContext(Dispatchers.IO) {
        val data = BackupData(
            plans = dao.allPlans().map { it.asModel() },
            progress = dao.allProgress().map { it.asModel() },
            resources = dao.allResources().map { it.asModel() },
            wrapDecided = userData.wrapDecided().sorted(),
            dumps = dao.allDumps().map { it.asModel() },
        )
        resolver.openOutputStream(uri)!!.use { Backup.write(data, media.dir, it) }
    }

    override suspend fun import(uri: Uri): Unit = withContext(Dispatchers.IO) {
        val incoming = File(cacheDir, "import").apply { deleteRecursively() }
        try {
            val data = resolver.openInputStream(uri)!!.use { Backup.read(it, incoming) }
            dao.replaceAll(
                data.plans.map { it.asEntity() },
                data.progress.map { it.asEntity() },
                data.resources.map { it.asEntity() },
                data.dumps.map { it.asEntity() },
            )
            media.dir.listFiles()?.forEach { it.delete() }
            incoming.listFiles()?.forEach { file -> file.copyTo(media.file(file.name), overwrite = true) }
            userData.restoreWrap(decided = data.wrapDecided.toSet())
        } finally {
            incoming.deleteRecursively()
        }
    }
}
