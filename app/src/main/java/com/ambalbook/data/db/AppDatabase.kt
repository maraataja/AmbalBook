package com.ambalbook.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.ambalbook.domain.model.MuscleLoad
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun musclesToString(list: List<MuscleLoad>): String = json.encodeToString(list)

    @TypeConverter
    fun stringToMuscles(s: String): List<MuscleLoad> =
        runCatching { json.decodeFromString<List<MuscleLoad>>(s) }.getOrDefault(emptyList())
}

@Database(
    entities = [
        ProfileEntity::class,
        TargetEntity::class,
        NoteEntity::class,
        BlockEntity::class,
        ExerciseEntity::class,
        ExerciseLogEntity::class,
        BodyPartEntity::class,
        MeasureLogEntity::class,
        FoodEntity::class,
        FoodLogEntity::class,
        StepLogEntity::class,
        ProgramEntity::class,
        ProgramItemEntity::class,
        ReminderEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun targetDao(): TargetDao
    abstract fun noteDao(): NoteDao
    abstract fun blockDao(): BlockDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun measureDao(): MeasureDao
    abstract fun foodDao(): FoodDao
    abstract fun stepDao(): StepDao
    abstract fun programDao(): ProgramDao
    abstract fun reminderDao(): ReminderDao
}
