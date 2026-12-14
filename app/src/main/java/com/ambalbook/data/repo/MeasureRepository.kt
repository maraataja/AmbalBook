package com.ambalbook.data.repo

import com.ambalbook.data.db.BodyPartEntity
import com.ambalbook.data.db.MeasureDao
import com.ambalbook.data.db.MeasureLogEntity
import com.ambalbook.data.db.MeasureLogRow
import com.ambalbook.domain.model.BlockType
import com.ambalbook.util.capitalizeFirst
import com.ambalbook.util.normalizeKey
import com.ambalbook.util.today
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeasureRepository @Inject constructor(
    private val dao: MeasureDao,
    private val journal: JournalRepository,
    private val profile: ProfileRepository,
) {
    val parts: Flow<List<BodyPartEntity>> = dao.observeParts()
    val allLogs: Flow<List<MeasureLogRow>> = dao.observeAllLogs()

    fun logsForBlock(blockId: Long) = dao.observeLogsForBlock(blockId)

    suspend fun getOrCreatePart(rawName: String, unit: String = "см"): BodyPartEntity {
        val name = rawName.trim().capitalizeFirst()
        val key = normalizeKey(name)
        dao.partByKey(key)?.let { return it }
        dao.insertPart(BodyPartEntity(name = name, nameKey = key, unit = unit))
        return dao.partByKey(key)!!
    }

    suspend fun deletePart(p: BodyPartEntity): Boolean = runCatching { dao.deletePart(p) }.isSuccess

    suspend fun lastValue(partId: Long): Double? = dao.lastFor(partId)?.value

    suspend fun addLog(blockId: Long, epochDay: Long, part: BodyPartEntity, value: Double): Long {
        val id = dao.insertLog(
            MeasureLogEntity(
                blockId = blockId,
                epochDay = epochDay,
                partId = part.id,
                position = dao.maxPosition(blockId) + 1,
                value = value,
            )
        )
        syncProfile(part, epochDay, value)
        return id
    }

    suspend fun updateLog(log: MeasureLogEntity, part: BodyPartEntity) {
        dao.updateLog(log)
        syncProfile(part, log.epochDay, log.value)
    }

    suspend fun deleteLog(id: Long) = dao.deleteLog(id)

    suspend fun addToDay(day: Long, part: BodyPartEntity, value: Double) {
        val blockId = journal.findOrCreateBlock(day, BlockType.MEASURE)
        addLog(blockId, day, part, value)
    }

    /** Свежие замеры веса/шеи/талии/бёдер обновляют профиль и пересчитывают норму КБЖУ. */
    private suspend fun syncProfile(part: BodyPartEntity, day: Long, value: Double) {
        val key = part.systemKey ?: return
        if (value <= 0) return
        // старые записи не перетирают более свежий замер
        val newest = dao.lastFor(part.id)
        if (newest != null && newest.epochDay > day) return
        if (day > today()) return
        profile.applyMeasurement(key, value)
    }
}
