package com.ambalbook.data.repo

import com.ambalbook.data.db.FoodDao
import com.ambalbook.data.db.FoodEntity
import com.ambalbook.data.db.FoodLogEntity
import com.ambalbook.data.db.FoodLogRow
import com.ambalbook.data.remote.AiService
import com.ambalbook.data.remote.OpenFoodFactsClient
import com.ambalbook.data.remote.ParsedFood
import com.ambalbook.domain.model.BlockType
import com.ambalbook.domain.model.FoodCategory
import com.ambalbook.domain.model.FoodSource
import com.ambalbook.domain.model.FoodUnit
import com.ambalbook.util.capitalizeFirst
import com.ambalbook.util.normalizeKey
import com.ambalbook.util.toDoubleOrNullLenient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

data class Nutrients(val grams: Double, val kcal: Double, val protein: Double, val fat: Double, val carbs: Double)

/** Черновик позиции из свободного текста: продукт уже в кэше, количество — из записи. */
data class FoodDraft(
    val food: FoodEntity,
    val amount: Double,
    val unit: FoodUnit,
    val fromCache: Boolean,
)

private const val SUGAR_G_PER_TSP = 5.0

/** КБЖУ на 100 г с учётом добавленного сахара (для чая/кофе). */
data class Per100(val kcal: Double, val protein: Double, val fat: Double, val carbs: Double)

fun FoodEntity.per100(): Per100 {
    val tsp = sugarTsp ?: 0.0
    val portion = pieceGrams ?: 250.0
    if (tsp <= 0 || portion <= 0) return Per100(kcal100, protein100, fat100, carbs100)
    val sugarPer100 = tsp * SUGAR_G_PER_TSP * 100.0 / portion
    return Per100(kcal100 + sugarPer100 * 4.0, protein100, fat100, carbs100 + sugarPer100)
}

fun FoodEntity.nutrients(amount: Double, unit: FoodUnit): Nutrients {
    val grams = when (unit) {
        FoodUnit.GRAM, FoodUnit.ML -> amount
        FoodUnit.PIECE -> amount * (pieceGrams ?: 100.0)
    }
    val p = per100()
    val k = grams / 100.0
    return Nutrients(grams, p.kcal * k, p.protein * k, p.fat * k, p.carbs * k)
}

@Singleton
class FoodRepository @Inject constructor(
    private val dao: FoodDao,
    private val journal: JournalRepository,
    private val ai: AiService,
    private val off: OpenFoodFactsClient,
) {
    val all: Flow<List<FoodEntity>> = dao.observeAll()
    val aiAvailable get() = ai.available

    fun logsForBlock(blockId: Long): Flow<List<FoodLogRow>> = dao.observeLogsForBlock(blockId)
    fun logsBetween(from: Long, to: Long): Flow<List<FoodLogRow>> = dao.observeLogsBetween(from, to)

    suspend fun byName(name: String): FoodEntity? = dao.byKey(normalizeKey(name))

    /**
     * Свободный текст → позиции с КБЖУ.
     * 1) ИИ разбирает текст на позиции (без ИИ — простой локальный разбор);
     * 2) уже известные блюда берутся из кэша;
     * 3) неизвестные ищутся в OpenFoodFacts, затем ИИ сверяет/оценивает КБЖУ на 100 г и вес штуки;
     * 4) результат сохраняется в кэш, чтобы в следующий раз подставиться мгновенно.
     */
    suspend fun resolve(text: String): List<FoodDraft> {
        val parsed = (if (ai.available) runCatching { ai.parseFoodText(text) }.getOrNull() else null)
            ?.takeIf { it.isNotEmpty() } ?: localParse(text)
        val known = parsed.map { it to dao.byKey(normalizeKey(it.name)) }
        val unknownNames = known.filter { it.second == null }.map { it.first.name.trim().capitalizeFirst() }
            .distinctBy { normalizeKey(it) }
        val created = lookup(unknownNames).associate { f ->
            val existing = dao.byKey(f.nameKey)
            f.nameKey to (existing ?: f.copy(id = dao.insert(f)))
        }
        return known.map { (p, f) ->
            val food = f ?: created.getValue(normalizeKey(p.name.trim().capitalizeFirst()))
            FoodDraft(food = food, amount = p.amount, unit = unitOf(p.unit, food), fromCache = f != null)
        }
    }

    /** Поиск КБЖУ для списка названий (без сохранения). */
    suspend fun lookup(names: List<String>): List<FoodEntity> {
        if (names.isEmpty()) return emptyList()
        val offResults = coroutineScope { names.map { async { off.search(it) } }.awaitAll() }
        val aiFoods = if (ai.available) {
            runCatching { ai.nutrition(names.zip(offResults)) }.getOrNull()
        } else null
        return names.mapIndexed { i, name ->
            val key = normalizeKey(name)
            val a = aiFoods?.firstOrNull { normalizeKey(it.name) == key } ?: aiFoods?.getOrNull(i)
            val o = offResults[i].firstOrNull()
            when {
                a != null && a.kcal100 > 0 -> FoodEntity(
                    name = name, nameKey = key,
                    kcal100 = a.kcal100, protein100 = a.protein100, fat100 = a.fat100, carbs100 = a.carbs100,
                    pieceGrams = a.pieceGrams?.takeIf { it > 0 } ?: o?.servingGrams,
                    category = a.category?.let { c -> FoodCategory.entries.firstOrNull { it.name == c.uppercase() } }
                        ?: FoodCategory.DISH,
                    source = if (a.source == "off") FoodSource.OFF else FoodSource.AI,
                )
                o != null -> FoodEntity(
                    name = name, nameKey = key,
                    kcal100 = o.kcal100, protein100 = o.protein100 ?: 0.0, fat100 = o.fat100 ?: 0.0,
                    carbs100 = o.carbs100 ?: 0.0, pieceGrams = o.servingGrams,
                    category = FoodCategory.PRODUCT, source = FoodSource.OFF,
                )
                else -> FoodEntity(
                    name = name, nameKey = key, kcal100 = 0.0, protein100 = 0.0, fat100 = 0.0, carbs100 = 0.0,
                    source = FoodSource.MANUAL, note = "Не удалось найти — заполните вручную",
                )
            }
        }
    }

    private fun unitOf(u: String, food: FoodEntity): FoodUnit = when (u.lowercase()) {
        "g", "г" -> FoodUnit.GRAM
        "ml", "мл" -> FoodUnit.ML
        "pcs", "шт" -> FoodUnit.PIECE
        else -> food.defaultUnit
    }

    fun localParse(text: String): List<ParsedFood> = FoodTextParser.parse(text)

    suspend fun save(f: FoodEntity): Long {
        val key = normalizeKey(f.name)
        val withKey = f.copy(nameKey = key, name = f.name.trim().capitalizeFirst(), updatedAt = System.currentTimeMillis())
        return if (f.id == 0L) {
            dao.byKey(key)?.let { existing ->
                dao.update(withKey.copy(id = existing.id, usageCount = existing.usageCount)); existing.id
            } ?: dao.insert(withKey)
        } else {
            dao.update(withKey); f.id
        }
    }

    /** Если блюдо есть в записях — не удаляем (история важнее), а только убираем из «Моего питания». */
    suspend fun delete(f: FoodEntity): Boolean = runCatching { dao.delete(f) }.isSuccess.also { ok ->
        if (!ok) dao.update(f.copy(isFavorite = false))
    }

    suspend fun addLog(blockId: Long, epochDay: Long, food: FoodEntity, amount: Double, unit: FoodUnit): Long {
        val n = food.nutrients(amount, unit)
        dao.bumpUsage(food.id)
        return dao.insertLog(
            FoodLogEntity(
                blockId = blockId, epochDay = epochDay, foodId = food.id,
                position = dao.maxPosition(blockId) + 1,
                amount = amount, unit = unit, grams = n.grams,
                kcal = n.kcal, protein = n.protein, fat = n.fat, carbs = n.carbs,
            )
        )
    }

    suspend fun addToDay(day: Long, food: FoodEntity, amount: Double, unit: FoodUnit) {
        val blockId = journal.findOrCreateBlock(day, BlockType.FOOD)
        addLog(blockId, day, food, amount, unit)
    }

    /** Пересчитать запись после изменения количества или КБЖУ продукта. */
    suspend fun updateLog(log: FoodLogEntity, food: FoodEntity, amount: Double, unit: FoodUnit) {
        val n = food.nutrients(amount, unit)
        dao.updateLog(
            log.copy(
                amount = amount, unit = unit, grams = n.grams,
                kcal = n.kcal, protein = n.protein, fat = n.fat, carbs = n.carbs,
            )
        )
    }

    /** Пользователь поправил КБЖУ продукта — запоминаем и пересчитываем текущую запись. */
    suspend fun correctFood(food: FoodEntity, log: FoodLogEntity?) {
        val updated = food.copy(source = FoodSource.MANUAL, note = null, updatedAt = System.currentTimeMillis())
        dao.update(updated)
        log?.let { updateLog(it, updated, it.amount, it.unit) }
    }

    suspend fun deleteLog(id: Long) = dao.deleteLog(id)
}

object FoodTextParser {
    /** Запасной разбор без ИИ: «Пюре - 300 г, 2 сосиски, чай». */
    fun parse(text: String): List<ParsedFood> {
        val num = "(\\d+(?:[.,]\\d+)?)"
        // \p{L}, а не \w: в Java-регулярках \w не матчит кириллицу («граммов», «штуки»)
        val unit = "(г|гр|грамм\\p{L}*|g|мл|ml|шт\\p{L}*|pcs)?"
        val tail = Regex("^(.*?)[\\s\\-–—:]+$num\\s*$unit\\.?$", RegexOption.IGNORE_CASE)
        val head = Regex("^$num\\s*$unit\\s+(.+)$", RegexOption.IGNORE_CASE)
        fun u(s: String?) = when {
            s == null || s.isBlank() -> "pcs"
            s.startsWith("г") || s == "g" -> "g"
            s.startsWith("м") || s == "ml" -> "ml"
            else -> "pcs"
        }
        // запятая между цифрами — десятичная («150,5 г»), а не разделитель позиций
        return text.split(Regex("[;\\n]|(?<!\\d),|,(?!\\d)")).map { it.trim() }.filter { it.isNotBlank() }.map { part ->
            tail.find(part)?.let { m ->
                ParsedFood(m.groupValues[1].trim(), m.groupValues[2].toDoubleOrNullLenient() ?: 1.0, u(m.groupValues[3].lowercase()))
            } ?: head.find(part)?.let { m ->
                ParsedFood(m.groupValues[3].trim(), m.groupValues[1].toDoubleOrNullLenient() ?: 1.0, u(m.groupValues[2].lowercase()))
            } ?: ParsedFood(part, 1.0, "pcs")
        }
    }
}
