package com.ambalbook.domain

import com.ambalbook.domain.model.ActivityLevel
import com.ambalbook.domain.model.Goal
import com.ambalbook.domain.model.Sex
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToInt

data class BodyInput(
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val neckCm: Double?,
    val waistCm: Double?,
    val hipCm: Double?,
    val activity: ActivityLevel,
    val goal: Goal,
)

enum class FatMethod(val title: String, val description: String) {
    NAVY("US Navy", "Формула ВМС США по обхватам шеи, талии (и бёдер). Погрешность ~3–4% относительно DEXA."),
    RFM("RFM", "Relative Fat Mass по росту и талии (Woolcott & Bergman, 2018). Точнее ИМТ-формул."),
    DEURENBERG("Deurenberg", "Оценка по ИМТ и возрасту. Наименее точная — добавьте обхваты шеи и талии."),
}

data class BodyReport(
    val bmi: Double,
    val bodyFatPct: Double,
    val fatMethod: FatMethod,
    val fatMassKg: Double,
    val leanMassKg: Double,
    val skeletalMuscleKg: Double,
    val musclePct: Double,
    val bmr: Int,
    val bmrMethod: String,
    val tdee: Int,
    val targetKcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val notes: List<String>,
)

/**
 * Расчёт состава тела и нормы КБЖУ.
 *
 * Жир:    US Navy (Hodgdon & Beckett, 1984) → RFM (Woolcott & Bergman, 2018) → Deurenberg (1991),
 *         выбирается самая точная формула, для которой хватает данных.
 * Мышцы:  скелетная мышечная масса по антропометрическому уравнению Lee et al. (2000),
 *         валидированному по МРТ.
 * Обмен:  Katch–McArdle (через безжировую массу), если жир посчитан по обхватам, иначе Mifflin–St Jeor.
 * Норма:  TDEE = BMR × коэффициент активности; дефицит 20–25% / профицит 5–10%.
 * БЖУ:    белок от безжировой массы (Helms 2014: 2.3–3.1 г/кг FFM на дефиците; ISSN 1.6–2.2 г/кг),
 *         жиры 25% калорий (не ниже 0.6 г/кг), углеводы — остаток.
 */
object BodyCalculator {

    fun calculate(i: BodyInput): BodyReport {
        val male = i.sex == Sex.MALE
        val hM = i.heightCm / 100.0
        val bmi = i.weightKg / (hM * hM)
        val notes = mutableListOf<String>()

        val navyPossible = i.neckCm != null && i.waistCm != null &&
            (male && i.waistCm > i.neckCm || !male && i.hipCm != null && i.waistCm + i.hipCm > i.neckCm)

        val (bfRaw, method) = when {
            navyPossible -> navy(i) to FatMethod.NAVY
            i.waistCm != null -> rfm(i) to FatMethod.RFM
            else -> deurenberg(bmi, i.age, male) to FatMethod.DEURENBERG
        }
        val bf = bfRaw.coerceIn(if (male) 3.0 else 9.0, 60.0)
        val fatMass = i.weightKg * bf / 100.0
        val lean = i.weightKg - fatMass

        // Lee et al. 2000: SMM = 0.244·W + 7.8·H − 0.098·age + 6.6·sex − 3.3
        val smm = (0.244 * i.weightKg + 7.8 * hM - 0.098 * i.age + (if (male) 6.6 else 0.0) - 3.3)
            .coerceIn(lean * 0.35, lean * 0.65)
        val musclePct = smm / i.weightKg * 100.0

        val mifflin = 10 * i.weightKg + 6.25 * i.heightCm - 5 * i.age + if (male) 5 else -161
        val katch = 370 + 21.6 * lean
        val useKatch = method != FatMethod.DEURENBERG
        val bmr = if (useKatch) katch else mifflin
        val tdee = bmr * i.activity.factor

        val obese = bf > if (male) 30 else 38
        val lean_ = bf < if (male) 12 else 20
        val target = when (i.goal) {
            Goal.LOSE -> {
                val deficit = when {
                    obese -> 0.25
                    lean_ -> 0.15
                    else -> 0.20
                }
                notes += "Дефицит ${(deficit * 100).roundToInt()}% от расхода — безопасный темп ~0.5–1% веса в неделю."
                max(tdee * (1 - deficit), max(bmr, if (male) 1500.0 else 1200.0))
            }
            Goal.GAIN -> {
                val surplus = if (bf > (if (male) 20 else 30)) 0.05 else 0.10
                notes += "Профицит ${(surplus * 100).roundToInt()}% — «чистый» набор ~0.25–0.5% веса в неделю."
                if (surplus < 0.1) notes += "Процент жира высоковат: профицит уменьшен, чтобы набирать мышцы, а не жир."
                tdee * (1 + surplus)
            }
            Goal.MAINTAIN -> {
                notes += "Калорийность на уровне расхода — поддержание и рекомпозиция."
                tdee
            }
        }

        val proteinPerLean = when (i.goal) {
            Goal.LOSE -> 2.5
            Goal.GAIN -> 2.3
            Goal.MAINTAIN -> 2.1
        }
        val protein = lean * proteinPerLean
        val fat = max(target * 0.25 / 9.0, 0.6 * i.weightKg)
        val carbs = max((target - protein * 4 - fat * 9) / 4.0, 0.0)

        if (method == FatMethod.DEURENBERG) notes += "Добавьте обхваты шеи и талии — расчёт жира станет точнее."
        if (bmi >= 30 && method != FatMethod.DEURENBERG && bf < (if (male) 25 else 32))
            notes += "ИМТ высокий, но жира немного — у вас много мышц, ИМТ тут вводит в заблуждение."

        return BodyReport(
            bmi = bmi,
            bodyFatPct = bf,
            fatMethod = method,
            fatMassKg = fatMass,
            leanMassKg = lean,
            skeletalMuscleKg = smm,
            musclePct = musclePct,
            bmr = bmr.roundToInt(),
            bmrMethod = if (useKatch) "Katch–McArdle" else "Mifflin–St Jeor",
            tdee = tdee.roundToInt(),
            targetKcal = target.roundToInt(),
            proteinG = protein.roundToInt(),
            fatG = fat.roundToInt(),
            carbsG = carbs.roundToInt(),
            notes = notes,
        )
    }

    private fun navy(i: BodyInput): Double {
        val h = i.heightCm
        val neck = i.neckCm!!
        val waist = i.waistCm!!
        return if (i.sex == Sex.MALE) {
            495.0 / (1.0324 - 0.19077 * log10(waist - neck) + 0.15456 * log10(h)) - 450.0
        } else {
            495.0 / (1.29579 - 0.35004 * log10(waist + i.hipCm!! - neck) + 0.22100 * log10(h)) - 450.0
        }
    }

    private fun rfm(i: BodyInput): Double =
        (if (i.sex == Sex.MALE) 64.0 else 76.0) - 20.0 * (i.heightCm / i.waistCm!!)

    private fun deurenberg(bmi: Double, age: Int, male: Boolean): Double =
        1.20 * bmi + 0.23 * age - 10.8 * (if (male) 1 else 0) - 5.4
}

/** Расход калорий упражнением по MET. */
object ExerciseMath {
    /** Оценка длительности силового подхода вместе с отдыхом, мин. */
    private const val MIN_PER_SET = 2.5

    fun kcal(met: Double?, weightKg: Double, sets: Int?, durationMin: Double?): Double {
        val m = met ?: return 0.0
        val minutes = durationMin ?: ((sets ?: 0) * MIN_PER_SET)
        return m * weightKg * minutes / 60.0
    }

    /** Одноповторный максимум по Эпли. */
    fun oneRepMax(weight: Double?, reps: Int?): Double? {
        if (weight == null || reps == null || weight <= 0 || reps <= 0) return null
        return if (reps == 1) weight else weight * (1 + reps / 30.0)
    }

    fun stepsKcal(steps: Int, weightKg: Double): Double = steps * 0.0005 * weightKg
    fun stepsKm(steps: Int, heightCm: Double): Double = steps * heightCm * 0.415 / 100_000.0
}
