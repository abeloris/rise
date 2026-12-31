package es.rise.core.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import es.rise.core.model.Category
import es.rise.core.model.Dump
import es.rise.core.model.DumpFormat
import es.rise.core.model.DumpPhoto
import es.rise.core.model.MediaType
import es.rise.core.model.Plan
import es.rise.core.model.PlanKind
import es.rise.core.model.PinLayout
import es.rise.core.model.PinPiece
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanResource
import es.rise.core.model.Progress
import es.rise.core.model.ResourceKind
import es.rise.core.model.WhenKind
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: Category,
    val kind: PlanKind,
    val status: PlanStatus,
    val reason: String,
    val withWhom: String,
    val whenKind: WhenKind,
    val whenEpochDay: Long?,
    val reminder: String,
    val nextStep: String,
    val obstacle: String,
    val photo: String?,
    val createdAt: Long,
    val startedAt: Long?,
    val achievedAt: Long?,
    val sourceId: String?,
    @ColumnInfo(defaultValue = "") val memoryNote: String,
    /** Nombres de las fotos del corcho, separados por saltos de línea. */
    @ColumnInfo(defaultValue = "") val pinned: String,
    @ColumnInfo(defaultValue = "SOLA") val pinLayout: PinLayout,
    val piece: PinPiece? = null,
    val pinIcon: String? = null,
    val pinLink: String? = null,
    @ColumnInfo(defaultValue = "") val figureFrom: String = "",
    @ColumnInfo(defaultValue = "") val figureTo: String = "",
    @ColumnInfo(defaultValue = "") val figureUnit: String = "",
    @ColumnInfo(defaultValue = "0") val blurPhotos: Boolean = false,
    val boardX: Float? = null,
    val boardY: Float? = null,
    @ColumnInfo(defaultValue = "0") val boardZ: Long = 0,
    val page: String? = null,
)

@Entity(
    tableName = "progress",
    foreignKeys = [
        ForeignKey(entity = PlanEntity::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("planId")],
)
data class ProgressEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val epochDay: Long,
    val note: String,
    val media: String?,
    val mediaType: MediaType?,
    val createdAt: Long,
)

@Entity(
    tableName = "resources",
    foreignKeys = [
        ForeignKey(entity = PlanEntity::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("planId")],
)
data class ResourceEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val kind: ResourceKind,
    val value: String,
    val label: String,
    val createdAt: Long,
)

/** Un dump del corcho. [photos]: "idDelPlan\tnombre", una por línea. */
@Entity(tableName = "dumps")
data class DumpEntity(
    @PrimaryKey val id: String,
    val year: Int,
    val month: Int?,
    val photos: String,
    val format: DumpFormat,
    val clean: Boolean,
    val createdAt: Long,
    val boardX: Float?,
    val boardY: Float?,
    val boardZ: Long,
)

fun DumpEntity.asModel() = Dump(
    id, year, month,
    photos = photos.split('\n').mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size == 2 && parts[1].isNotBlank()) DumpPhoto(parts[0], parts[1]) else null
    },
    format = format, clean = clean, createdAt = createdAt, boardX = boardX, boardY = boardY, boardZ = boardZ,
)

fun Dump.asEntity() = DumpEntity(
    id, year, month, photos.joinToString("\n") { "${it.planId}\t${it.name}" }, format, clean, createdAt, boardX, boardY, boardZ,
)

fun PlanEntity.asModel() = Plan(
    id, title, category, kind, status, reason, withWhom, whenKind, whenEpochDay, reminder, nextStep, obstacle,
    photo, createdAt, startedAt, achievedAt, sourceId, memoryNote,
    pinned = pinned.split('\n').filter { it.isNotBlank() },
    pinLayout = pinLayout,
    piece = piece,
    pinIcon = pinIcon,
    pinLink = pinLink,
    figureFrom = figureFrom,
    figureTo = figureTo,
    figureUnit = figureUnit,
    blurPhotos = blurPhotos,
    boardX = boardX,
    boardY = boardY,
    boardZ = boardZ,
    page = page,
)

fun Plan.asEntity() = PlanEntity(
    id, title, category, kind, status, reason, withWhom, whenKind, whenEpochDay, reminder, nextStep, obstacle,
    photo, createdAt, startedAt, achievedAt, sourceId, memoryNote,
    pinned = pinned.joinToString("\n"),
    pinLayout = pinLayout,
    piece = piece,
    pinIcon = pinIcon,
    pinLink = pinLink,
    figureFrom = figureFrom,
    figureTo = figureTo,
    figureUnit = figureUnit,
    blurPhotos = blurPhotos,
    boardX = boardX,
    boardY = boardY,
    boardZ = boardZ,
    page = page,
)

fun ProgressEntity.asModel() = Progress(id, planId, epochDay, note, media, mediaType, createdAt)

fun Progress.asEntity() = ProgressEntity(id, planId, epochDay, note, media, mediaType, createdAt)

fun ResourceEntity.asModel() = PlanResource(id, planId, kind, value, label, createdAt)

fun PlanResource.asEntity() = ResourceEntity(id, planId, kind, value, label, createdAt)

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans ORDER BY createdAt DESC")
    fun observePlans(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM progress ORDER BY epochDay, createdAt")
    fun observeProgress(): Flow<List<ProgressEntity>>

    @Query("SELECT * FROM resources ORDER BY createdAt")
    fun observeResources(): Flow<List<ResourceEntity>>

    @Query("SELECT * FROM plans WHERE id = :id")
    suspend fun plan(id: String): PlanEntity?

    @Query("SELECT * FROM plans")
    suspend fun allPlans(): List<PlanEntity>

    @Query("SELECT * FROM progress")
    suspend fun allProgress(): List<ProgressEntity>

    @Query("SELECT * FROM resources")
    suspend fun allResources(): List<ResourceEntity>

    @Query("SELECT * FROM resources WHERE planId = :planId")
    suspend fun resourcesOf(planId: String): List<ResourceEntity>

    @Query("SELECT * FROM progress WHERE planId = :planId")
    suspend fun progressOf(planId: String): List<ProgressEntity>

    @Query("SELECT COUNT(*) FROM plans WHERE status = 'EN_MARCHA'")
    suspend fun countEnMarcha(): Int

    @Upsert
    suspend fun upsert(plan: PlanEntity)

    @Query("UPDATE plans SET page = :page WHERE id = :id")
    suspend fun setPage(id: String, page: String?)

    @Query("UPDATE plans SET boardX = :x, boardY = :y WHERE id = :id")
    suspend fun setBoardPosition(id: String, x: Float, y: Float)

    @Query("UPDATE plans SET boardZ = :z WHERE id = :id")
    suspend fun setBoardZ(id: String, z: Long)

    @Query("UPDATE plans SET boardX = NULL, boardY = NULL, boardZ = 0")
    suspend fun clearPlansBoard()

    @Query("UPDATE dumps SET boardX = :x, boardY = :y WHERE id = :id")
    suspend fun setDumpBoardPosition(id: String, x: Float, y: Float)

    @Query("UPDATE dumps SET boardZ = :z WHERE id = :id")
    suspend fun setDumpBoardZ(id: String, z: Long)

    @Query("UPDATE dumps SET boardX = NULL, boardY = NULL, boardZ = 0")
    suspend fun clearDumpsBoard()

    @Transaction
    suspend fun clearBoard() {
        clearPlansBoard()
        clearDumpsBoard()
    }

    /** Todo de una vez (una sola actualización del corcho, sin saltos). Las piezas son planes o dumps. */
    @Transaction
    suspend fun placeOnBoard(positions: Map<String, Pair<Float, Float>>, raised: String?, z: Long) {
        positions.forEach { (id, p) ->
            setBoardPosition(id, p.first, p.second)
            setDumpBoardPosition(id, p.first, p.second)
        }
        if (raised != null) {
            setBoardZ(raised, z)
            setDumpBoardZ(raised, z)
        }
    }

    @Query("SELECT * FROM dumps ORDER BY year DESC, month DESC")
    fun observeDumps(): Flow<List<DumpEntity>>

    @Query("SELECT * FROM dumps")
    suspend fun allDumps(): List<DumpEntity>

    @Upsert
    suspend fun upsert(dump: DumpEntity)

    @Query("DELETE FROM dumps WHERE id = :id")
    suspend fun deleteDump(id: String)

    @Query("DELETE FROM dumps")
    suspend fun deleteAllDumps()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDumps(dumps: List<DumpEntity>)

    @Delete
    suspend fun delete(plan: PlanEntity)

    @Upsert
    suspend fun upsert(progress: ProgressEntity)

    @Delete
    suspend fun delete(progress: ProgressEntity)

    @Upsert
    suspend fun upsert(resource: ResourceEntity)

    @Delete
    suspend fun delete(resource: ResourceEntity)

    @Query("DELETE FROM plans")
    suspend fun deleteAllPlans()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(plans: List<PlanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgress(progress: List<ProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResources(resources: List<ResourceEntity>)

    @Transaction
    suspend fun replaceAll(
        plans: List<PlanEntity>,
        progress: List<ProgressEntity>,
        resources: List<ResourceEntity>,
        dumps: List<DumpEntity> = emptyList(),
    ) {
        deleteAllPlans() // los avances y los recursos se van en cascada
        deleteAllDumps()
        insertPlans(plans)
        val ids = plans.mapTo(HashSet()) { it.id }
        insertProgress(progress.filter { it.planId in ids })
        insertResources(resources.filter { it.planId in ids })
        insertDumps(dumps)
    }
}

// v2: fotos y enlaces de los planes (tabla nueva). v3: "lo mejor fue" (columna nueva).
// v4: las fotos del corcho y su disposición (dos columnas nuevas).
// v5: la pieza del corcho (pegatina, antes y después, cifra, nota) y tapar las fotos.
// v6: dónde está cada pieza en el tablero. v7: los dumps (tabla nueva).
// Room hace las migraciones solo, a partir de los esquemas de app/schemas.
@Database(
    entities = [PlanEntity::class, ProgressEntity::class, ResourceEntity::class, DumpEntity::class],
    version = 8,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7), AutoMigration(from = 7, to = 8)],
)
abstract class RiseDatabase : RoomDatabase() {
    abstract fun plans(): PlanDao

    companion object {
        fun create(context: Context): RiseDatabase =
            Room.databaseBuilder(context, RiseDatabase::class.java, "rise.db").build()
    }
}
