package com.ambalbook.data.repo

import com.ambalbook.data.db.ExerciseDao
import com.ambalbook.data.db.ExerciseEntity
import com.ambalbook.data.db.ExerciseLogEntity
import com.ambalbook.data.db.ExerciseLogRow
import com.ambalbook.data.db.UsageCount
import com.ambalbook.data.remote.AiService
import com.ambalbook.di.ApplicationScope
import com.ambalbook.domain.model.AiStatus
import com.ambalbook.domain.model.BlockType
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.Muscle
import com.ambalbook.domain.model.MuscleLoad
import com.ambalbook.util.capitalizeFirst
import com.ambalbook.util.normalizeKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExerciseRepository @Inject constructor(
    private val dao: ExerciseDao,
    private val journal: JournalRepository,
    private val ai: AiService,
    @ApplicationScope private val scope: CoroutineScope,
) {
    val all: Flow<List<ExerciseEntity>> = dao.observeAll()
    val usage: Flow<List<UsageCount>> = dao.observeUsage()

    private val _enriching = MutableStateFlow<Set<Long>>(emptySet())
    val enriching: StateFlow<Set<Long>> = _enriching

    fun observe(id: Long) = dao.observe(id)
    fun logsForBlock(blockId: Long): Flow<List<ExerciseLogRow>> = dao.observeLogsForBlock(blockId)
    fun logsBetween(from: Long, to: Long): Flow<List<ExerciseLogRow>> = dao.observeLogsBetween(from, to)
    fun logsFor(exerciseId: Long): Flow<List<ExerciseLogEntity>> = dao.observeLogsFor(exerciseId)

    /** Находит упражнение по названию или создаёт новое и отправляет его в нейросеть за справкой. */
    suspend fun getOrCreate(rawName: String, kind: ExerciseKind? = null): ExerciseEntity {
        val name = rawName.trim().capitalizeFirst()
        val key = normalizeKey(name)
        dao.byKey(key)?.let { return it }
        val id = dao.insert(ExerciseEntity(name = name, nameKey = key, kind = kind ?: ExerciseKind.guess(name)))
        enrich(id)
        return dao.get(id)!!
    }

    fun enrich(id: Long) {
        if (id in _enriching.value) return
        _enriching.update { it + id }
        scope.launch {
            try {
                val e = dao.get(id) ?: return@launch
                val info = runCatching { ai.exerciseInfo(e.name, e.kind) }.getOrNull()
                val fresh = dao.get(id) ?: return@launch
                if (info == null) {
                    dao.update(fresh.copy(aiStatus = AiStatus.FAILED))
                } else {
                    val muscles = info.muscles.mapNotNull { m ->
                        Muscle.entries.firstOrNull { it.name.equals(m.muscle.trim(), ignoreCase = true) }
                            ?.let { MuscleLoad(it, m.load.coerceIn(0.1, 1.0)) }
                    }.distinctBy { it.muscle }
                    dao.update(
                        fresh.copy(
                            met = info.met?.coerceIn(1.0, 20.0),
                            muscles = muscles.ifEmpty { fresh.muscles },
                            weeklySetsLose = info.weeklySetsLose,
                            weeklySetsGain = info.weeklySetsGain,
                            repsLose = info.repsLose,
                            repsGain = info.repsGain,
                            description = info.description,
                            tips = info.tips,
                            aiStatus = AiStatus.DONE,
                        )
                    )
                }
            } finally {
                _enriching.update { it - id }
            }
        }
    }

    suspend fun retryFailed() {
        dao.notEnriched().forEach { enrich(it.id) }
    }

    suspend fun update(e: ExerciseEntity) = dao.update(e)
    /** Удаление невозможно, если упражнение есть в записях — история важнее справочника. */
    suspend fun delete(e: ExerciseEntity): Boolean = runCatching { dao.delete(e) }.isSuccess

    suspend fun rename(e: ExerciseEntity, newName: String) {
        val name = newName.trim().capitalizeFirst()
        if (name.isBlank()) return
        val key = normalizeKey(name)
        if (dao.byKey(key)?.let { it.id != e.id } == true) return
        dao.update(e.copy(name = name, nameKey = key))
    }

    /** Добавляет строку упражнения в блок, подставляя значения из прошлого раза. */
    suspend fun addLog(
        blockId: Long,
        epochDay: Long,
        exercise: ExerciseEntity,
        sets: Int? = null,
        reps: Int? = null,
        weightKg: Double? = null,
        durationMin: Double? = null,
        distanceKm: Double? = null,
        prefill: Boolean = true,
    ): Long {
        val last = if (prefill) dao.lastLogFor(exercise.id) else null
        val k = exercise.kind
        return dao.insertLog(
            ExerciseLogEntity(
                blockId = blockId,
                epochDay = epochDay,
                exerciseId = exercise.id,
                position = dao.maxPosition(blockId) + 1,
                sets = (sets ?: last?.sets ?: if (k.usesSets) 3 else null),
                reps = (reps ?: last?.reps).takeIf { k.usesReps },
                weightKg = (weightKg ?: last?.weightKg).takeIf { k.usesWeight },
                durationMin = (durationMin ?: last?.durationMin).takeIf { k.usesDuration },
                distanceKm = (distanceKm ?: last?.distanceKm).takeIf { k.usesDistance },
            )
        )
    }

    suspend fun addToDay(
        day: Long,
        exercise: ExerciseEntity,
        sets: Int?, reps: Int?, weightKg: Double?, durationMin: Double?, distanceKm: Double?,
    ) {
        val blockId = journal.findOrCreateBlock(day, BlockType.EXERCISE)
        addLog(blockId, day, exercise, sets, reps, weightKg, durationMin, distanceKm, prefill = false)
    }

    suspend fun updateLog(l: ExerciseLogEntity) = dao.updateLog(l)
    suspend fun deleteLog(id: Long) = dao.deleteLog(id)
    suspend fun lastLogFor(exerciseId: Long) = dao.lastLogFor(exerciseId)
}
