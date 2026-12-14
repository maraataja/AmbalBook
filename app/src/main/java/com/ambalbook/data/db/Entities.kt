package com.ambalbook.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ambalbook.domain.model.ActivityLevel
import com.ambalbook.domain.model.AiStatus
import com.ambalbook.domain.model.BlockType
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.FoodCategory
import com.ambalbook.domain.model.FoodSource
import com.ambalbook.domain.model.FoodUnit
import com.ambalbook.domain.model.Goal
import com.ambalbook.domain.model.MuscleLoad
import com.ambalbook.domain.model.Sex

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val sex: Sex,
    val birthYear: Int,
    val heightCm: Double,
    val weightKg: Double,
    val neckCm: Double?,
    val waistCm: Double?,
    val hipCm: Double?,
    val activity: ActivityLevel,
    val goal: Goal,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Снимок рассчитанных норм. Для каждого дня берётся последний снимок с epochDay ≤ дня. */
@Entity(tableName = "targets", indices = [Index("epochDay")])
data class TargetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val goal: Goal,
    val weightKg: Double,
    val bodyFatPct: Double,
    val musclePct: Double,
    val leanMassKg: Double,
    val bmr: Int,
    val tdee: Int,
    val kcal: Int,
    val protein: Int,
    val fat: Int,
    val carbs: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notes", indices = [Index(value = ["epochDay"], unique = true)])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val title: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "blocks",
    foreignKeys = [ForeignKey(NoteEntity::class, ["id"], ["noteId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("noteId")],
)
data class BlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val position: Int,
    val type: BlockType,
    val data: String,
)

@Entity(tableName = "exercises", indices = [Index(value = ["nameKey"], unique = true)])
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameKey: String,
    val kind: ExerciseKind,
    val met: Double? = null,
    val muscles: List<MuscleLoad> = emptyList(),
    val weeklySetsLose: Int? = null,
    val weeklySetsGain: Int? = null,
    val repsLose: String? = null,
    val repsGain: String? = null,
    val description: String? = null,
    val tips: String? = null,
    val aiStatus: AiStatus = AiStatus.PENDING,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "exercise_logs",
    foreignKeys = [
        ForeignKey(BlockEntity::class, ["id"], ["blockId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("blockId"), Index("exerciseId"), Index("epochDay")],
)
data class ExerciseLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val blockId: Long,
    val epochDay: Long,
    val exerciseId: Long,
    val position: Int,
    val sets: Int? = null,
    val reps: Int? = null,
    val weightKg: Double? = null,
    val durationMin: Double? = null,
    val distanceKm: Double? = null,
)

@Entity(tableName = "body_parts", indices = [Index(value = ["nameKey"], unique = true)])
data class BodyPartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameKey: String,
    val unit: String = "см",
    /** weight / neck / waist / hip — эти замеры обновляют профиль и пересчитывают нормы. */
    val systemKey: String? = null,
    /** true — уменьшение этого параметра считается прогрессом при похудении (талия, вес...). */
    val lowerIsLeaner: Boolean = false,
)

@Entity(
    tableName = "measure_logs",
    foreignKeys = [
        ForeignKey(BlockEntity::class, ["id"], ["blockId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(BodyPartEntity::class, ["id"], ["partId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("blockId"), Index("partId"), Index("epochDay")],
)
data class MeasureLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val blockId: Long,
    val epochDay: Long,
    val partId: Long,
    val position: Int,
    val value: Double,
)

@Entity(tableName = "foods", indices = [Index(value = ["nameKey"], unique = true)])
data class FoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameKey: String,
    val kcal100: Double,
    val protein100: Double,
    val fat100: Double,
    val carbs100: Double,
    /** Вес одной штуки/порции в граммах, если продукт считают штуками. */
    val pieceGrams: Double? = null,
    val defaultUnit: FoodUnit = FoodUnit.GRAM,
    val category: FoodCategory = FoodCategory.DISH,
    val source: FoodSource = FoodSource.AI,
    val isFavorite: Boolean = false,
    /** Для напитков: сколько чайных ложек сахара добавляется (уже учтено в КБЖУ). */
    val sugarTsp: Double? = null,
    val note: String? = null,
    val usageCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "food_logs",
    foreignKeys = [
        ForeignKey(BlockEntity::class, ["id"], ["blockId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(FoodEntity::class, ["id"], ["foodId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("blockId"), Index("foodId"), Index("epochDay")],
)
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val blockId: Long,
    val epochDay: Long,
    val foodId: Long,
    val position: Int,
    val amount: Double,
    val unit: FoodUnit,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
)

@Entity(
    tableName = "step_logs",
    foreignKeys = [ForeignKey(BlockEntity::class, ["id"], ["blockId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("blockId"), Index("epochDay")],
)
data class StepLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val blockId: Long,
    val epochDay: Long,
    val startedAt: Long,
    val durationMin: Double,
    val steps: Int,
    val distanceKm: Double,
    val kcal: Double,
)

@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val note: String = "",
    val position: Int = 0,
)

@Entity(
    tableName = "program_items",
    foreignKeys = [
        ForeignKey(ProgramEntity::class, ["id"], ["programId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("programId"), Index("exerciseId")],
)
data class ProgramItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val exerciseId: Long,
    val position: Int,
    val sets: Int? = null,
    val reps: Int? = null,
    val weightKg: Double? = null,
    val durationMin: Double? = null,
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int,
    val minute: Int,
    /** Битовая маска дней недели: бит 0 — понедельник … бит 6 — воскресенье. */
    val daysMask: Int = 0b1111111,
    val enabled: Boolean = true,
    val label: String = "",
)
