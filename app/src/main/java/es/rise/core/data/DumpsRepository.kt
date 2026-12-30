package es.rise.core.data

import es.rise.core.database.PlanDao
import es.rise.core.database.asEntity
import es.rise.core.database.asModel
import es.rise.core.model.Dump
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Los dumps del corcho. Dónde van en el tablero lo guarda [PlansRepository.placeOnBoard]. */
interface DumpsRepository {
    val dumps: Flow<List<Dump>>

    suspend fun save(dump: Dump)

    suspend fun delete(id: String)
}

class OfflineDumpsRepository(private val dao: PlanDao) : DumpsRepository {
    override val dumps: Flow<List<Dump>> = dao.observeDumps().map { list -> list.map { it.asModel() } }

    override suspend fun save(dump: Dump) = dao.upsert(dump.asEntity())

    override suspend fun delete(id: String) = dao.deleteDump(id)
}
