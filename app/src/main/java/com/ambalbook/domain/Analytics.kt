package com.ambalbook.domain

import com.ambalbook.data.db.ExerciseLogRow
import com.ambalbook.data.db.FoodLogRow
import com.ambalbook.data.db.MeasureLogRow
import com.ambalbook.data.db.TargetEntity
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.Goal
import com.ambalbook.domain.model.Muscle
import com.ambalbook.util.fmt
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Severity { GOOD, INFO, WARN, BAD }

data class Advice(val title: String, val text: String, val severity: Severity)

data class DayNutrition(
    val day: Long, val kcal: Double, val protein: Double, val fat: Double, val carbs: Double, val target: TargetEntity?,
)

data class NutritionSummary(
    val days: List<DayNutrition>,
    val loggedDays: Int,
    val avgKcal: Double, val avgProtein: Double, val avgFat: Double, val avgCarbs: Double,
    val avgTargetKcal: Double?, val avgTargetProtein: Double?, val avgTargetFat: Double?, val avgTargetCarbs: Double?,
    val advice: List<Advice>,
)

enum class LoadStatus(val title: String) { NONE("нет"), LOW("мало"), OPTIMAL("норма"), HIGH("перегруз") }

data class MuscleStat(val muscle: Muscle, val weeklySets: Double, val low: Int, val high: Int) {
    val status: LoadStatus
        get() = when {
            weeklySets < 0.5 -> LoadStatus.NONE
            weeklySets < low -> LoadStatus.LOW
            weeklySets <= high -> LoadStatus.OPTIMAL
            else -> LoadStatus.HIGH
        }
    /** 0..1+ — доля от верхней границы нормы, для заливки карты тела. */
    val intensity: Float get() = (weeklySets / high).toFloat()
}

data class TrainingSummary(
    val muscles: List<MuscleStat>,
    val trainingDays: Int,
    val totalSets: Int,
    val tonnage: Double,
    val advice: List<Advice>,
)

data class PartTrend(
    val partId: Long, val name: String, val unit: String,
    val points: List<Pair<Long, Double>>,
    val first: Double, val last: Double, val lowerIsLeaner: Boolean,
) {
    val delta get() = last - first
    val deltaPct get() = if (first != 0.0) delta / first * 100 else 0.0
}

object Analytics {

    // ── Питание ───────────────────────────────────────────────────────────

    fun nutrition(logs: List<FoodLogRow>, targets: List<TargetEntity>, from: Long, to: Long, goal: Goal): NutritionSummary {
        val byDay = logs.groupBy { it.log.epochDay }
        val days = (from..to).map { d ->
            val l = byDay[d].orEmpty()
            DayNutrition(
                d, l.sumOf { it.log.kcal }, l.sumOf { it.log.protein }, l.sumOf { it.log.fat }, l.sumOf { it.log.carbs },
                ProfileRepository.targetFor(d, targets),
            )
        }
        // Сегодняшний день ещё не закончен — не тянем им средние вниз, если есть другие дни.
        val today = com.ambalbook.util.today()
        val loggedAll = days.filter { it.kcal > 0 }
        val logged = loggedAll.filter { it.day < today }.ifEmpty { loggedAll }
        val partial = logged.all { it.day >= today }
        fun avg(sel: (DayNutrition) -> Double) = if (logged.isEmpty()) 0.0 else logged.sumOf(sel) / logged.size
        fun avgT(sel: (TargetEntity) -> Int): Double? =
            logged.mapNotNull { it.target }.takeIf { it.isNotEmpty() }?.let { t -> t.sumOf(sel).toDouble() / t.size }

        val s = NutritionSummary(
            days = days, loggedDays = logged.size,
            avgKcal = avg { it.kcal }, avgProtein = avg { it.protein }, avgFat = avg { it.fat }, avgCarbs = avg { it.carbs },
            avgTargetKcal = avgT { it.kcal }, avgTargetProtein = avgT { it.protein },
            avgTargetFat = avgT { it.fat }, avgTargetCarbs = avgT { it.carbs },
            advice = emptyList(),
        )
        val advice = nutritionAdvice(s, goal).let {
            if (partial && logged.isNotEmpty()) listOf(
                Advice("День ещё идёт", "Оценка по сегодняшнему дню предварительная — итог будет вечером.", Severity.INFO)
            ) + it.map { a -> if (a.severity == Severity.BAD) a.copy(severity = Severity.WARN) else a } else it
        }
        return s.copy(advice = advice)
    }

    private fun nutritionAdvice(s: NutritionSummary, goal: Goal): List<Advice> {
        val out = mutableListOf<Advice>()
        if (s.loggedDays == 0 || s.avgTargetKcal == null) {
            out += Advice("Нет данных", "Записывайте еду хотя бы 3–4 дня — тогда появится разбор питания.", Severity.INFO)
            return out
        }
        val r = s.avgKcal / s.avgTargetKcal
        val diff = (s.avgKcal - s.avgTargetKcal).roundToInt()
        when (goal) {
            Goal.LOSE -> out += when {
                r > 1.05 -> Advice(
                    "Дефицита нет",
                    "В среднем +$diff ккал к норме — жир так не уходит. Срежьте ~${abs(diff)} ккал в день: сладкое, соусы, жареное.",
                    Severity.BAD,
                )
                r < 0.8 -> Advice(
                    "Слишком жёсткий дефицит",
                    "Недобор ${abs(diff)} ккал в день (${((1 - r) * 100).roundToInt()}%). Это риск потери мышц и срывов — добавьте ~${(abs(diff) * 0.6).roundToInt()} ккал.",
                    Severity.WARN,
                )
                else -> Advice("Дефицит под контролем", "Калорийность в коридоре нормы для похудения. Так держать.", Severity.GOOD)
            }
            Goal.GAIN -> out += when {
                r < 0.95 -> Advice(
                    "Недобор калорий",
                    "Для роста мышц нужен профицит, а вы недоедаете ${abs(diff)} ккал в день. Добавьте перекус: каша, орехи, банан.",
                    Severity.BAD,
                )
                r > 1.15 -> Advice(
                    "Профицит великоват",
                    "+$diff ккал к норме — часть уйдёт в жир. Уменьшите порции на ~${(diff * 0.5).roundToInt()} ккал.",
                    Severity.WARN,
                )
                else -> Advice("Профицит в норме", "Калорий достаточно для «чистого» набора.", Severity.GOOD)
            }
            Goal.MAINTAIN -> out += if (abs(r - 1) > 0.1) Advice(
                if (r > 1) "Переедание" else "Недоедание",
                "Отклонение ${if (diff > 0) "+" else ""}$diff ккал от нормы поддержания.",
                Severity.WARN,
            ) else Advice("Баланс", "Калорийность соответствует поддержанию формы.", Severity.GOOD)
        }
        s.avgTargetProtein?.let { tp ->
            val pr = s.avgProtein / tp
            if (pr < 0.85) out += Advice(
                "Мало белка",
                "${s.avgProtein.fmt(0)} из ${tp.fmt(0)} г. Добавьте ~${(tp - s.avgProtein).fmt(0)} г: творог, курица, яйца, рыба, протеин.",
                if (goal == Goal.MAINTAIN) Severity.WARN else Severity.BAD,
            ) else out += Advice("Белка достаточно", "${s.avgProtein.fmt(0)} г в день — мышцы под защитой.", Severity.GOOD)
        }
        s.avgTargetFat?.let { tf ->
            val fr = s.avgFat / tf
            if (fr < 0.65) out += Advice("Мало жиров", "Жиры нужны для гормонов. Добавьте рыбу, орехи, растительное масло.", Severity.WARN)
            if (fr > 1.35) out += Advice(
                "Перебор жиров",
                "${s.avgFat.fmt(0)} г при норме ${tf.fmt(0)} г — это главный источник лишних калорий.",
                Severity.WARN,
            )
        }
        s.avgTargetCarbs?.let { tc ->
            val cr = s.avgCarbs / tc
            if (cr > 1.3 && (s.avgTargetProtein?.let { s.avgProtein / it < 0.9 } == true))
                out += Advice("Перекос в углеводы", "Замените часть углеводов на белковые продукты — калорийность та же, состав лучше.", Severity.INFO)
            if (cr < 0.6 && goal == Goal.GAIN)
                out += Advice("Мало углеводов", "Углеводы — топливо для тяжёлых тренировок. Добавьте крупы и макароны.", Severity.INFO)
        }
        return out
    }

    // ── Тренировки ────────────────────────────────────────────────────────

    private val minorMuscles = setOf(Muscle.FOREARMS, Muscle.LOWER_BACK, Muscle.OBLIQUES, Muscle.TRAPS, Muscle.CALVES)

    fun range(muscle: Muscle, goal: Goal): Pair<Int, Int> {
        val (lo, hi) = when (goal) {
            Goal.GAIN -> 10 to 20
            Goal.LOSE -> 8 to 16
            Goal.MAINTAIN -> 6 to 12
        }
        return if (muscle in minorMuscles) (lo / 2) to (hi * 3 / 4) else lo to hi
    }

    /** «Эффективные подходы»: основная мышца — 1.0, вспомогательная — 0.5. Кардио — условно 1 подход за 15 мин × 0.5. */
    fun training(logs: List<ExerciseLogRow>, from: Long, to: Long, goal: Goal): TrainingSummary {
        val weeks = ((to - from + 1) / 7.0).coerceAtLeast(1.0)
        val sets = mutableMapOf<Muscle, Double>()
        logs.forEach { r ->
            val base = when (r.exercise.kind) {
                ExerciseKind.CARDIO -> (r.log.durationMin ?: 0.0) / 15.0 * 0.5
                else -> (r.log.sets ?: 0).toDouble()
            }
            r.exercise.muscles.forEach { m -> sets[m.muscle] = (sets[m.muscle] ?: 0.0) + base * m.load }
        }
        val stats = Muscle.entries.map { m ->
            val (lo, hi) = range(m, goal)
            MuscleStat(m, (sets[m] ?: 0.0) / weeks, lo, hi)
        }
        val trainingDays = logs.map { it.log.epochDay }.distinct().size
        val totalSets = logs.sumOf { it.log.sets ?: 0 }
        val tonnage = logs.sumOf { (it.log.sets ?: 0) * (it.log.reps ?: 0) * (it.log.weightKg ?: 0.0) }
        return TrainingSummary(stats, trainingDays, totalSets, tonnage, trainingAdvice(stats, logs.isEmpty(), trainingDays, weeks, goal))
    }

    private fun trainingAdvice(stats: List<MuscleStat>, empty: Boolean, days: Int, weeks: Double, goal: Goal): List<Advice> {
        if (empty) return listOf(Advice("Нет тренировок", "Добавьте упражнения в заметки — появится карта нагрузки.", Severity.INFO))
        val out = mutableListOf<Advice>()
        val m = stats.associateBy { it.muscle }
        fun s(vararg ms: Muscle) = ms.sumOf { m.getValue(it).weeklySets }

        val high = stats.filter { it.status == LoadStatus.HIGH }
        if (high.isNotEmpty()) out += Advice(
            "Перегруз",
            high.joinToString { "${it.muscle.title} (${it.weeklySets.fmt(0)} подх/нед при норме до ${it.high})" } +
                ". Сократите объём — мышцы растут на восстановлении.",
            Severity.WARN,
        )
        val low = stats.filter { it.status == LoadStatus.LOW || it.status == LoadStatus.NONE }
            .filter { it.muscle !in minorMuscles || it.status == LoadStatus.NONE }
        if (low.isNotEmpty()) out += Advice(
            "Недогруз",
            low.take(5).joinToString { it.muscle.title } + (if (low.size > 5) " и ещё ${low.size - 5}" else "") +
                " — меньше ${low.first().low} подходов в неделю. Добавьте 2–4 рабочих подхода.",
            if (goal == Goal.GAIN) Severity.BAD else Severity.WARN,
        )
        val push = s(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS)
        val pull = s(Muscle.BACK, Muscle.BICEPS, Muscle.TRAPS)
        if (push > 4 && push > pull * 1.5) out += Advice(
            "Жмёте больше, чем тянете",
            "Толкающих подходов ${push.fmt(0)} против ${pull.fmt(0)} тянущих. Дисбаланс сутулит плечи — добавьте тяги.",
            Severity.WARN,
        )
        val upper = push + pull
        val lower = s(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES)
        if (upper > 10 && lower < upper * 0.35) out += Advice(
            "Не пропускайте день ног",
            "Ноги получают ${lower.fmt(0)} подходов против ${upper.fmt(0)} у верха. Ноги — самые крупные мышцы, они двигают метаболизм.",
            Severity.BAD,
        )
        val q = s(Muscle.QUADS); val h = s(Muscle.HAMSTRINGS)
        if (q > 6 && h < q * 0.5) out += Advice("Слабый бицепс бедра", "Добавьте румынскую тягу или сгибания ног — это бережёт колени.", Severity.INFO)
        val perWeek = days / weeks
        if (perWeek < 2) out += Advice("Мало тренировок", "${perWeek.fmt()} тренировочных дня в неделю. Для результата нужно 3+.", Severity.WARN)
        if (out.isEmpty()) out += Advice("Баланс", "Нагрузка распределена ровно. Арена довольна.", Severity.GOOD)
        return out
    }

    // ── Замеры ────────────────────────────────────────────────────────────

    fun measureTrends(logs: List<MeasureLogRow>): List<PartTrend> =
        logs.groupBy { it.part.id }.map { (_, rows) ->
            val part = rows.first().part
            val pts = rows.sortedWith(compareBy({ it.log.epochDay }, { it.log.id }))
                .groupBy { it.log.epochDay }.map { (d, r) -> d to r.last().log.value }
            PartTrend(part.id, part.name, part.unit, pts, pts.first().second, pts.last().second, part.lowerIsLeaner)
        }.sortedBy { it.partId }

    fun trendVerdict(t: PartTrend, goal: Goal): Advice {
        if (t.points.size < 2) return Advice(t.name, "Один замер — сделайте ещё, чтобы увидеть динамику.", Severity.INFO)
        val d = t.delta
        val sign = if (d > 0) "+" else ""
        val text = "$sign${d.fmt()} ${t.unit} (${sign}${t.deltaPct.fmt()}%) с ${t.points.size} замеров"
        if (abs(t.deltaPct) < 0.5) return Advice(t.name, "Без изменений: $text", Severity.INFO)
        val good = when {
            t.lowerIsLeaner -> when (goal) {
                Goal.LOSE -> d < 0
                Goal.GAIN -> t.name != "Вес" && d <= 0 || t.name == "Вес" && d > 0
                Goal.MAINTAIN -> d <= 0
            }
            else -> d > 0
        }
        return Advice(t.name, (if (good) "Прогресс: " else "Регресс: ") + text, if (good) Severity.GOOD else Severity.WARN)
    }

    /** Темп изменения веса, %/неделю — для оценки соответствия цели. */
    fun weightAdvice(weight: PartTrend?, goal: Goal): Advice? {
        if (weight == null || weight.points.size < 2) return null
        val days = (weight.points.last().first - weight.points.first().first).coerceAtLeast(1)
        val pctWeek = weight.deltaPct / days * 7
        return when (goal) {
            Goal.LOSE -> when {
                pctWeek > 0.1 -> Advice("Вес растёт", "+${pctWeek.fmt(2)}% в неделю при цели похудения — проверьте калорийность.", Severity.BAD)
                pctWeek < -1.2 -> Advice("Слишком быстро", "${pctWeek.fmt(2)}% в неделю — уходят мышцы и вода. Оптимум 0.5–1%.", Severity.WARN)
                pctWeek < -0.3 -> Advice("Темп отличный", "${pctWeek.fmt(2)}% в неделю — жир уходит в правильном темпе.", Severity.GOOD)
                else -> Advice("Плато", "Вес почти стоит. Уменьшите калорийность на 100–150 ккал или добавьте шагов.", Severity.INFO)
            }
            Goal.GAIN -> when {
                pctWeek < 0 -> Advice("Вес падает", "${pctWeek.fmt(2)}% в неделю при наборе — ешьте больше.", Severity.BAD)
                pctWeek > 0.7 -> Advice("Слишком быстрый набор", "+${pctWeek.fmt(2)}% в неделю — вероятно, растёт жир. Оптимум 0.25–0.5%.", Severity.WARN)
                pctWeek > 0.15 -> Advice("Темп набора верный", "+${pctWeek.fmt(2)}% в неделю.", Severity.GOOD)
                else -> Advice("Набор стоит", "Добавьте 150–200 ккал в день.", Severity.INFO)
            }
            Goal.MAINTAIN -> if (abs(pctWeek) > 0.5) Advice("Вес гуляет", "${pctWeek.fmt(2)}% в неделю.", Severity.WARN) else null
        }
    }
}
