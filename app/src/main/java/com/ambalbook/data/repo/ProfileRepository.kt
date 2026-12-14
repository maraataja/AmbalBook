package com.ambalbook.data.repo

import com.ambalbook.data.db.ProfileDao
import com.ambalbook.data.db.ProfileEntity
import com.ambalbook.data.db.TargetDao
import com.ambalbook.data.db.TargetEntity
import com.ambalbook.domain.BodyCalculator
import com.ambalbook.domain.BodyInput
import com.ambalbook.domain.BodyReport
import com.ambalbook.util.today
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepository @Inject constructor(
    private val profileDao: ProfileDao,
    private val targetDao: TargetDao,
) {
    val profile: Flow<ProfileEntity?> = profileDao.observe()
    val latestTarget: Flow<TargetEntity?> = targetDao.observeLatest()
    val targets: Flow<List<TargetEntity>> = targetDao.observeAll()

    suspend fun get(): ProfileEntity? = profileDao.get()

    /** Сохраняет параметры и пересчитывает нормы. Снимок норм привязан к дню, чтобы аналитика сравнивала с актуальной нормой. */
    suspend fun save(p: ProfileEntity) {
        val updated = p.copy(updatedAt = System.currentTimeMillis())
        profileDao.upsert(updated)
        val r = report(updated)
        val day = today()
        targetDao.deleteForDay(day)
        targetDao.insert(
            TargetEntity(
                epochDay = day,
                goal = updated.goal,
                weightKg = updated.weightKg,
                bodyFatPct = r.bodyFatPct,
                musclePct = r.musclePct,
                leanMassKg = r.leanMassKg,
                bmr = r.bmr,
                tdee = r.tdee,
                kcal = r.targetKcal,
                protein = r.proteinG,
                fat = r.fatG,
                carbs = r.carbsG,
            )
        )
    }

    /** Замер «системной» части тела из заметки обновляет профиль → пересчёт норм. */
    suspend fun applyMeasurement(systemKey: String, value: Double) {
        val p = profileDao.get() ?: return
        val updated = when (systemKey) {
            "weight" -> p.copy(weightKg = value)
            "neck" -> p.copy(neckCm = value)
            "waist" -> p.copy(waistCm = value)
            "hip" -> p.copy(hipCm = value)
            else -> return
        }
        if (updated != p) save(updated)
    }

    companion object {
        fun age(p: ProfileEntity): Int = (LocalDate.now().year - p.birthYear).coerceIn(10, 100)

        fun input(p: ProfileEntity) = BodyInput(
            sex = p.sex,
            age = age(p),
            heightCm = p.heightCm,
            weightKg = p.weightKg,
            neckCm = p.neckCm,
            waistCm = p.waistCm,
            hipCm = p.hipCm,
            activity = p.activity,
            goal = p.goal,
        )

        fun report(p: ProfileEntity): BodyReport = BodyCalculator.calculate(input(p))

        /** Норма, действовавшая в указанный день. */
        fun targetFor(day: Long, targets: List<TargetEntity>): TargetEntity? =
            targets.lastOrNull { it.epochDay <= day } ?: targets.firstOrNull()
    }
}
