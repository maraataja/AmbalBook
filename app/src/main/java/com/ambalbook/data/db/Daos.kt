package com.ambalbook.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.ambalbook.domain.model.BlockType
import kotlinx.coroutines.flow.Flow

data class ExerciseLogRow(
    @Embedded val log: ExerciseLogEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: ExerciseEntity,
)

data class MeasureLogRow(
    @Embedded val log: MeasureLogEntity,
    @Relation(parentColumn = "partId", entityColumn = "id") val part: BodyPartEntity,
)

data class FoodLogRow(
    @Embedded val log: FoodLogEntity,
    @Relation(parentColumn = "foodId", entityColumn = "id") val food: FoodEntity,
)

data class ProgramItemRow(
    @Embedded val item: ProgramItemEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: ExerciseEntity,
)

data class NoteSummary(
    val id: Long,
    val epochDay: Long,
    val title: String,
    val blocks: Int,
    val kcal: Double?,
    val exercises: Int,
    val steps: Int?,
)

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)
}

@Dao
interface TargetDao {
    @Insert
    suspend fun insert(t: TargetEntity): Long

    @Query("SELECT * FROM targets ORDER BY epochDay DESC, id DESC LIMIT 1")
    fun observeLatest(): Flow<TargetEntity?>

    @Query("SELECT * FROM targets ORDER BY epochDay ASC, id ASC")
    fun observeAll(): Flow<List<TargetEntity>>

    @Query("DELETE FROM targets WHERE epochDay = :day")
    suspend fun deleteForDay(day: Long)
}

@Dao
interface NoteDao {
    @Query(
        """
        SELECT n.id, n.epochDay, n.title,
            (SELECT COUNT(*) FROM blocks b WHERE b.noteId = n.id) AS blocks,
            (SELECT SUM(f.kcal) FROM food_logs f JOIN blocks b ON f.blockId = b.id WHERE b.noteId = n.id) AS kcal,
            (SELECT COUNT(*) FROM exercise_logs e JOIN blocks b ON e.blockId = b.id WHERE b.noteId = n.id) AS exercises,
            (SELECT SUM(s.steps) FROM step_logs s JOIN blocks b ON s.blockId = b.id WHERE b.noteId = n.id) AS steps
        FROM notes n ORDER BY n.epochDay DESC
        """
    )
    fun observeSummaries(): Flow<List<NoteSummary>>

    @Query("SELECT * FROM notes WHERE epochDay = :day")
    suspend fun byDay(day: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE epochDay = :day")
    fun observeByDay(day: Long): Flow<NoteEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Query("UPDATE notes SET updatedAt = :ts WHERE id = :id")
    suspend fun touch(id: Long, ts: Long = System.currentTimeMillis())

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface BlockDao {
    @Query("SELECT * FROM blocks WHERE noteId = :noteId ORDER BY position")
    fun observeForNote(noteId: Long): Flow<List<BlockEntity>>

    @Query("SELECT * FROM blocks WHERE id = :id")
    suspend fun get(id: Long): BlockEntity?

    @Query("SELECT * FROM blocks WHERE noteId = :noteId AND type = :type ORDER BY position DESC LIMIT 1")
    suspend fun lastOfType(noteId: Long, type: BlockType): BlockEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM blocks WHERE noteId = :noteId")
    suspend fun maxPosition(noteId: Long): Int

    @Insert
    suspend fun insert(block: BlockEntity): Long

    @Update
    suspend fun update(block: BlockEntity)

    @Update
    suspend fun updateAll(blocks: List<BlockEntity>)

    @Query("UPDATE blocks SET data = :data WHERE id = :id")
    suspend fun updateData(id: Long, data: String)

    @Query("DELETE FROM blocks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT data FROM blocks WHERE type = 'PHOTOS'")
    suspend fun allPhotoBlocks(): List<String>
}

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY isFavorite DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observe(id: Long): Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun get(id: Long): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE nameKey = :key")
    suspend fun byKey(key: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE aiStatus != 'DONE'")
    suspend fun notEnriched(): List<ExerciseEntity>

    @Insert
    suspend fun insert(e: ExerciseEntity): Long

    @Update
    suspend fun update(e: ExerciseEntity)

    @Delete
    suspend fun delete(e: ExerciseEntity)

    @Transaction
    @Query("SELECT * FROM exercise_logs WHERE blockId = :blockId ORDER BY position")
    fun observeLogsForBlock(blockId: Long): Flow<List<ExerciseLogRow>>

    @Transaction
    @Query("SELECT * FROM exercise_logs WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay")
    fun observeLogsBetween(from: Long, to: Long): Flow<List<ExerciseLogRow>>

    @Query("SELECT * FROM exercise_logs WHERE exerciseId = :exerciseId ORDER BY epochDay, id")
    fun observeLogsFor(exerciseId: Long): Flow<List<ExerciseLogEntity>>

    @Query("SELECT * FROM exercise_logs WHERE exerciseId = :exerciseId ORDER BY epochDay DESC, id DESC LIMIT 1")
    suspend fun lastLogFor(exerciseId: Long): ExerciseLogEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM exercise_logs WHERE blockId = :blockId")
    suspend fun maxPosition(blockId: Long): Int

    @Insert
    suspend fun insertLog(l: ExerciseLogEntity): Long

    @Update
    suspend fun updateLog(l: ExerciseLogEntity)

    @Query("DELETE FROM exercise_logs WHERE id = :id")
    suspend fun deleteLog(id: Long)

    @Query("SELECT exerciseId, COUNT(*) AS cnt FROM exercise_logs GROUP BY exerciseId")
    fun observeUsage(): Flow<List<UsageCount>>
}

data class UsageCount(val exerciseId: Long, val cnt: Int)

@Dao
interface MeasureDao {
    @Query("SELECT * FROM body_parts ORDER BY id")
    fun observeParts(): Flow<List<BodyPartEntity>>

    @Query("SELECT * FROM body_parts WHERE nameKey = :key")
    suspend fun partByKey(key: String): BodyPartEntity?

    @Query("SELECT * FROM body_parts WHERE systemKey = :key")
    suspend fun partBySystemKey(key: String): BodyPartEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPart(p: BodyPartEntity): Long

    @Delete
    suspend fun deletePart(p: BodyPartEntity)

    @Transaction
    @Query("SELECT * FROM measure_logs WHERE blockId = :blockId ORDER BY position")
    fun observeLogsForBlock(blockId: Long): Flow<List<MeasureLogRow>>

    @Transaction
    @Query("SELECT * FROM measure_logs ORDER BY epochDay, id")
    fun observeAllLogs(): Flow<List<MeasureLogRow>>

    @Query("SELECT * FROM measure_logs WHERE partId = :partId ORDER BY epochDay DESC, id DESC LIMIT 1")
    suspend fun lastFor(partId: Long): MeasureLogEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM measure_logs WHERE blockId = :blockId")
    suspend fun maxPosition(blockId: Long): Int

    @Insert
    suspend fun insertLog(l: MeasureLogEntity): Long

    @Update
    suspend fun updateLog(l: MeasureLogEntity)

    @Query("DELETE FROM measure_logs WHERE id = :id")
    suspend fun deleteLog(id: Long)
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods ORDER BY isFavorite DESC, usageCount DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM foods WHERE id = :id")
    suspend fun get(id: Long): FoodEntity?

    @Query("SELECT * FROM foods WHERE nameKey = :key")
    suspend fun byKey(key: String): FoodEntity?

    @Insert
    suspend fun insert(f: FoodEntity): Long

    @Update
    suspend fun update(f: FoodEntity)

    @Delete
    suspend fun delete(f: FoodEntity)

    @Query("UPDATE foods SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun bumpUsage(id: Long)

    @Transaction
    @Query("SELECT * FROM food_logs WHERE blockId = :blockId ORDER BY position")
    fun observeLogsForBlock(blockId: Long): Flow<List<FoodLogRow>>

    @Transaction
    @Query("SELECT * FROM food_logs WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay")
    fun observeLogsBetween(from: Long, to: Long): Flow<List<FoodLogRow>>

    @Query("SELECT * FROM food_logs WHERE id = :id")
    suspend fun getLog(id: Long): FoodLogEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM food_logs WHERE blockId = :blockId")
    suspend fun maxPosition(blockId: Long): Int

    @Insert
    suspend fun insertLog(l: FoodLogEntity): Long

    @Update
    suspend fun updateLog(l: FoodLogEntity)

    @Query("DELETE FROM food_logs WHERE id = :id")
    suspend fun deleteLog(id: Long)
}

@Dao
interface StepDao {
    @Query("SELECT * FROM step_logs WHERE blockId = :blockId ORDER BY startedAt")
    fun observeForBlock(blockId: Long): Flow<List<StepLogEntity>>

    @Query("SELECT * FROM step_logs WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay")
    fun observeBetween(from: Long, to: Long): Flow<List<StepLogEntity>>

    @Insert
    suspend fun insert(s: StepLogEntity): Long

    @Query("DELETE FROM step_logs WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ProgramDao {
    @Query("SELECT * FROM programs ORDER BY position, id")
    fun observePrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM programs WHERE id = :id")
    suspend fun get(id: Long): ProgramEntity?

    @Insert
    suspend fun insert(p: ProgramEntity): Long

    @Update
    suspend fun update(p: ProgramEntity)

    @Query("DELETE FROM programs WHERE id = :id")
    suspend fun delete(id: Long)

    @Transaction
    @Query("SELECT * FROM program_items WHERE programId = :programId ORDER BY position")
    fun observeItems(programId: Long): Flow<List<ProgramItemRow>>

    @Transaction
    @Query("SELECT * FROM program_items ORDER BY programId, position")
    fun observeAllItems(): Flow<List<ProgramItemRow>>

    @Transaction
    @Query("SELECT * FROM program_items WHERE programId = :programId ORDER BY position")
    suspend fun items(programId: Long): List<ProgramItemRow>

    @Query("SELECT COALESCE(MAX(position), -1) FROM program_items WHERE programId = :programId")
    suspend fun maxPosition(programId: Long): Int

    @Insert
    suspend fun insertItem(i: ProgramItemEntity): Long

    @Update
    suspend fun updateItem(i: ProgramItemEntity)

    @Update
    suspend fun updateItems(i: List<ProgramItemEntity>)

    @Query("DELETE FROM program_items WHERE id = :id")
    suspend fun deleteItem(id: Long)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY hour, minute")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun all(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Long): ReminderEntity?

    @Insert
    suspend fun insert(r: ReminderEntity): Long

    @Update
    suspend fun update(r: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)
}
