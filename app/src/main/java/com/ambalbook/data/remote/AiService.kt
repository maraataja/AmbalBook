package com.ambalbook.data.remote

import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.Muscle
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ParsedFood(
    val name: String,
    val amount: Double = 1.0,
    val unit: String = "pcs",
)

@Serializable
private data class ParsedFoodList(val items: List<ParsedFood> = emptyList())

@Serializable
data class AiFood(
    val name: String,
    @SerialName("kcal_100g") val kcal100: Double = 0.0,
    @SerialName("protein_100g") val protein100: Double = 0.0,
    @SerialName("fat_100g") val fat100: Double = 0.0,
    @SerialName("carbs_100g") val carbs100: Double = 0.0,
    @SerialName("piece_grams") val pieceGrams: Double? = null,
    val category: String? = null,
    val source: String? = null,
)

@Serializable
private data class AiFoodList(val foods: List<AiFood> = emptyList())

@Serializable
data class AiMuscle(val muscle: String, val load: Double = 1.0)

@Serializable
data class AiExercise(
    val met: Double? = null,
    val muscles: List<AiMuscle> = emptyList(),
    @SerialName("weekly_sets_lose") val weeklySetsLose: Int? = null,
    @SerialName("weekly_sets_gain") val weeklySetsGain: Int? = null,
    @SerialName("reps_lose") val repsLose: String? = null,
    @SerialName("reps_gain") val repsGain: String? = null,
    val description: String? = null,
    val tips: String? = null,
)

/** Промпты к gpt-oss-120b (Groq). Все ответы — строго JSON. */
@Singleton
class AiService @Inject constructor(
    private val groq: GroqClient,
    private val json: Json,
) {
    val available get() = groq.isConfigured

    suspend fun parseFoodText(text: String): List<ParsedFood> {
        val system = """
            Ты — ассистент дневника питания. Разбери запись о съеденном на отдельные позиции.
            Правила:
            - Каждое блюдо или продукт — отдельная позиция. Уточнения рецепта («со сметаной», «с сахаром») и бренд оставляй в названии.
            - Название всегда по-русски (даже если запись на другом языке): именительный падеж, единственное число, с заглавной буквы; бренд в кавычках-ёлочках (Конфета «Отломи»).
            - unit: "g" — граммы, "ml" — миллилитры, "pcs" — штуки/порции/куски/тарелки.
            - Ложки и стаканы переводи в граммы/мл (ч. л. сахара ≈ 5 г, ст. л. ≈ 15 г, стакан ≈ 250 мл).
            - Если количество не указано — amount 1, unit "pcs".
            Верни ТОЛЬКО JSON: {"items":[{"name":string,"amount":number,"unit":"g"|"ml"|"pcs"}]}
        """.trimIndent()
        val raw = groq.completeJson(system, text, effort = "low")
        return json.decodeFromString(ParsedFoodList.serializer(), raw).items
            .filter { it.name.isNotBlank() && it.amount > 0 }
    }

    suspend fun nutrition(items: List<Pair<String, List<OffProduct>>>): List<AiFood> {
        val system = """
            Ты — справочник пищевой ценности (российские продукты и домашняя кухня).
            Для каждой позиции верни КБЖУ на 100 г (для напитков — на 100 мл) и piece_grams — типичный вес
            одной штуки/порции в граммах (конфета, сосиска, яйцо, кусок хлеба, тарелка супа, чашка напитка).
            Если для позиции даны кандидаты из OpenFoodFacts — проверь их правдоподобие и используй, если продукт
            совпадает (source "off"); иначе оцени по типичной рецептуре (source "estimate").
            Проверь согласованность: ккал ≈ 4·Б + 9·Ж + 4·У.
            category: одно из DISH, PRODUCT, SWEET, DRINK, SNACK.
            Верни ТОЛЬКО JSON в том же порядке и с теми же названиями:
            {"foods":[{"name":string,"kcal_100g":number,"protein_100g":number,"fat_100g":number,"carbs_100g":number,"piece_grams":number|null,"category":string,"source":"off"|"estimate"}]}
        """.trimIndent()
        val user = buildString {
            items.forEachIndexed { i, (name, off) ->
                append("${i + 1}. $name\n")
                off.take(3).forEach { p ->
                    append("   OFF: ${p.name}${p.brand?.let { " ($it)" } ?: ""} — ")
                    append("${p.kcal100.r()} ккал, Б ${p.protein100?.r()}, Ж ${p.fat100?.r()}, У ${p.carbs100?.r()}")
                    p.servingGrams?.let { append(", порция ${it.r()} г") }
                    append('\n')
                }
            }
        }
        val raw = groq.completeJson(system, user, effort = "medium")
        return json.decodeFromString(AiFoodList.serializer(), raw).foods
    }

    suspend fun exerciseInfo(name: String, kind: ExerciseKind): AiExercise {
        val muscles = Muscle.entries.joinToString { "${it.name} (${it.title})" }
        val system = """
            Ты — тренер и спортивный физиолог. Дай справку по упражнению для дневника тренировок.
            Поля:
            - met: метаболический эквивалент (Compendium of Physical Activities) при обычной интенсивности.
            - muscles: нагружаемые мышцы, load = 1.0 для основных, 0.5 для вспомогательных, 0.25 для стабилизаторов.
              Разрешённые ключи: $muscles. Для кардио тоже укажи работающие мышцы.
            - weekly_sets_lose / weekly_sets_gain: рекомендуемое число рабочих подходов в неделю с этим упражнением
              при похудении и при наборе массы (для кардио — число сессий в неделю).
            - reps_lose / reps_gain: диапазон повторений (для кардио — длительность сессии, например "30-45 мин").
            - description: 1–2 предложения, что это за упражнение и его польза.
            - tips: 2–3 коротких совета по технике через «; ».
            Отвечай по-русски. Верни ТОЛЬКО JSON:
            {"met":number,"muscles":[{"muscle":string,"load":number}],"weekly_sets_lose":int,"weekly_sets_gain":int,"reps_lose":string,"reps_gain":string,"description":string,"tips":string}
        """.trimIndent()
        val raw = groq.completeJson(system, "Упражнение: $name (тип: ${kind.title})", effort = "low")
        return json.decodeFromString(AiExercise.serializer(), raw)
    }

    private fun Double.r() = "%.1f".format(this)
}
