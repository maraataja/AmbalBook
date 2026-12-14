package com.ambalbook.data.repo

import com.ambalbook.data.db.ProfileDao
import com.ambalbook.data.db.ProgramDao
import com.ambalbook.data.db.ProgramEntity
import com.ambalbook.data.db.ProgramItemEntity
import com.ambalbook.data.db.ProgramItemRow
import com.ambalbook.data.db.ReminderDao
import com.ambalbook.data.db.ReminderEntity
import com.ambalbook.data.db.StepDao
import com.ambalbook.data.db.StepLogEntity
import com.ambalbook.domain.ExerciseMath
import com.ambalbook.domain.model.BlockData
import com.ambalbook.domain.model.BlockType
import com.ambalbook.service.reminders.AlarmScheduler
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StepRepository @Inject constructor(
    private val dao: StepDao,
    private val journal: JournalRepository,
    private val profileDao: ProfileDao,
) {
    fun logsForBlock(blockId: Long) = dao.observeForBlock(blockId)
    fun logsBetween(from: Long, to: Long): Flow<List<StepLogEntity>> = dao.observeBetween(from, to)

    /** Завершённая прогулка записывается отдельным блоком в заметку дня, когда она началась. */
    suspend fun saveWalk(startedAt: Long, endedAt: Long, steps: Int) {
        val p = profileDao.get()
        val weight = p?.weightKg ?: 70.0
        val height = p?.heightCm ?: 175.0
        val day = Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val blockId = journal.addBlockToDay(day, BlockType.STEPS, BlockData.Steps())
        dao.insert(
            StepLogEntity(
                blockId = blockId,
                epochDay = day,
                startedAt = startedAt,
                durationMin = (endedAt - startedAt) / 60000.0,
                steps = steps,
                distanceKm = ExerciseMath.stepsKm(steps, height),
                kcal = ExerciseMath.stepsKcal(steps, weight),
            )
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class ProgramRepository @Inject constructor(
    private val dao: ProgramDao,
    private val journal: JournalRepository,
    private val exercises: ExerciseRepository,
) {
    val programs: Flow<List<ProgramEntity>> = dao.observePrograms()
    val allItems: Flow<List<ProgramItemRow>> = dao.observeAllItems()

    fun items(programId: Long) = dao.observeItems(programId)

    suspend fun get(id: Long): ProgramEntity? = dao.get(id)
    suspend fun create(name: String): Long = dao.insert(ProgramEntity(name = name.trim()))
    suspend fun update(p: ProgramEntity) = dao.update(p)
    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun addItem(programId: Long, exerciseId: Long, sets: Int?, reps: Int?, weight: Double?, duration: Double?) {
        dao.insertItem(
            ProgramItemEntity(
                programId = programId, exerciseId = exerciseId, position = dao.maxPosition(programId) + 1,
                sets = sets, reps = reps, weightKg = weight, durationMin = duration,
            )
        )
    }

    suspend fun updateItem(i: ProgramItemEntity) = dao.updateItem(i)
    suspend fun deleteItem(id: Long) = dao.deleteItem(id)
    suspend fun reorder(items: List<ProgramItemEntity>) = dao.updateItems(items.mapIndexed { i, it -> it.copy(position = i) })

    /** Программа → новый блок упражнений в заметке дня с заранее заполненными подходами. */
    suspend fun applyToDay(programId: Long, day: Long) {
        val program = dao.get(programId) ?: return
        val items = dao.items(programId)
        val blockId = journal.addBlockToDay(day, BlockType.EXERCISE, BlockData.Exercise(program.name))
        items.forEach { row ->
            exercises.addLog(
                blockId, day, row.exercise,
                sets = row.item.sets, reps = row.item.reps, weightKg = row.item.weightKg,
                durationMin = row.item.durationMin, prefill = true,
            )
        }
    }
}

@Singleton
class ReminderRepository @Inject constructor(
    private val dao: ReminderDao,
    private val scheduler: AlarmScheduler,
) {
    val all: Flow<List<ReminderEntity>> = dao.observeAll()

    suspend fun add(hour: Int, minute: Int, label: String, daysMask: Int) {
        val id = dao.insert(ReminderEntity(hour = hour, minute = minute, label = label, daysMask = daysMask))
        dao.get(id)?.let(scheduler::schedule)
    }

    suspend fun update(r: ReminderEntity) {
        dao.update(r)
        if (r.enabled) scheduler.schedule(r) else scheduler.cancel(r.id)
    }

    suspend fun delete(r: ReminderEntity) {
        scheduler.cancel(r.id)
        dao.delete(r.id)
    }

    suspend fun rescheduleAll() = dao.all().forEach { if (it.enabled) scheduler.schedule(it) else scheduler.cancel(it.id) }
}
