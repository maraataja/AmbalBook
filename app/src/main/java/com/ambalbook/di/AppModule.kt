package com.ambalbook.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ambalbook.data.db.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun http(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    @ApplicationScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "ambal.db")
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    // name, nameKey, unit, systemKey, lowerIsLeaner
                    val parts = listOf(
                        arrayOf<Any?>("Вес", "вес", "кг", "weight", 1),
                        arrayOf<Any?>("Шея", "шея", "см", "neck", 0),
                        arrayOf<Any?>("Талия", "талия", "см", "waist", 1),
                        arrayOf<Any?>("Бёдра", "бедра", "см", "hip", 1),
                        arrayOf<Any?>("Живот", "живот", "см", null, 1),
                        arrayOf<Any?>("Грудь", "грудь", "см", null, 0),
                        arrayOf<Any?>("Плечи", "плечи", "см", null, 0),
                        arrayOf<Any?>("Бицепс", "бицепс", "см", null, 0),
                        arrayOf<Any?>("Предплечье", "предплечье", "см", null, 0),
                        arrayOf<Any?>("Бедро", "бедро", "см", null, 0),
                        arrayOf<Any?>("Икра", "икра", "см", null, 0),
                    )
                    parts.forEach {
                        db.execSQL(
                            "INSERT INTO body_parts(name, nameKey, unit, systemKey, lowerIsLeaner) VALUES (?,?,?,?,?)",
                            it,
                        )
                    }
                }
            })
            .build()

    @Provides fun profileDao(db: AppDatabase) = db.profileDao()
    @Provides fun targetDao(db: AppDatabase) = db.targetDao()
    @Provides fun noteDao(db: AppDatabase) = db.noteDao()
    @Provides fun blockDao(db: AppDatabase) = db.blockDao()
    @Provides fun exerciseDao(db: AppDatabase) = db.exerciseDao()
    @Provides fun measureDao(db: AppDatabase) = db.measureDao()
    @Provides fun foodDao(db: AppDatabase) = db.foodDao()
    @Provides fun stepDao(db: AppDatabase) = db.stepDao()
    @Provides fun programDao(db: AppDatabase) = db.programDao()
    @Provides fun reminderDao(db: AppDatabase) = db.reminderDao()
}
