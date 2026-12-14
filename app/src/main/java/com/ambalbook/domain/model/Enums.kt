package com.ambalbook.domain.model

import kotlinx.serialization.Serializable

enum class Sex(val title: String) { MALE("Мужской"), FEMALE("Женский") }

enum class Goal(val title: String, val subtitle: String) {
    LOSE("Похудение", "Сжечь жир, сохранив мышцы"),
    GAIN("Набор мышц", "Рост силы и мышечной массы"),
    MAINTAIN("Поддержание", "Держать форму и рекомпозицию"),
}

enum class ActivityLevel(val title: String, val hint: String, val factor: Double) {
    SEDENTARY("Минимальная", "Сидячая работа, без тренировок", 1.2),
    LIGHT("Лёгкая", "1–3 тренировки в неделю", 1.375),
    MODERATE("Средняя", "3–5 тренировок в неделю", 1.55),
    HIGH("Высокая", "6–7 тренировок в неделю", 1.725),
    EXTREME("Экстремальная", "Физическая работа + тренировки", 1.9),
}

enum class ExerciseKind(val title: String) {
    STRENGTH("Силовое"),
    BODYWEIGHT("Свой вес"),
    CARDIO("Кардио"),
    TIMED("На время");

    val usesSets get() = this == STRENGTH || this == BODYWEIGHT || this == TIMED
    val usesReps get() = this == STRENGTH || this == BODYWEIGHT
    val usesWeight get() = this == STRENGTH || this == BODYWEIGHT
    val usesDuration get() = this == CARDIO || this == TIMED
    val usesDistance get() = this == CARDIO

    companion object {
        private val cardioWords = listOf(
            "бег", "ходьб", "прогул", "вело", "эллипс", "скакал", "плаван", "гребл", "степпер",
            "лыж", "кардио", "дорожк", "run", "walk", "bike", "cycl", "swim", "row",
        )
        private val timedWords = listOf("планк", "вис", "стойк", "растяж", "йога", "plank", "hold")
        private val bodyweightWords = listOf("подтяг", "отжим", "брусь", "пресс", "скручив", "выпады без", "бёрпи", "берпи", "pull-up", "push-up")

        fun guess(name: String): ExerciseKind {
            val n = name.lowercase()
            return when {
                cardioWords.any { it in n } -> CARDIO
                timedWords.any { it in n } -> TIMED
                bodyweightWords.any { it in n } -> BODYWEIGHT
                else -> STRENGTH
            }
        }
    }
}

/** Мышечные группы. Названия ключей используются в промптах к ИИ. */
enum class Muscle(val title: String) {
    CHEST("Грудь"),
    SHOULDERS("Плечи"),
    TRAPS("Трапеции"),
    BACK("Широчайшие"),
    LOWER_BACK("Поясница"),
    BICEPS("Бицепс"),
    TRICEPS("Трицепс"),
    FOREARMS("Предплечья"),
    ABS("Пресс"),
    OBLIQUES("Косые"),
    GLUTES("Ягодицы"),
    QUADS("Квадрицепс"),
    HAMSTRINGS("Бицепс бедра"),
    CALVES("Икры"),
}

@Serializable
data class MuscleLoad(val muscle: Muscle, val load: Double)

enum class FoodUnit(val short: String) {
    GRAM("г"), ML("мл"), PIECE("шт");
}

enum class FoodCategory(val title: String) {
    DISH("Блюда"),
    PRODUCT("Продукты"),
    SWEET("Сладости"),
    DRINK("Напитки"),
    SNACK("Перекусы"),
}

enum class FoodSource(val title: String) { AI("ИИ"), OFF("OpenFoodFacts"), MANUAL("Вручную") }

enum class AiStatus { PENDING, DONE, FAILED }

enum class BlockType(val title: String) {
    TEXT("Текст"),
    HEADING("Заголовок"),
    PHOTOS("Фото"),
    TABLE("Таблица"),
    CHECKLIST("Чек-лист"),
    BULLETS("Список"),
    EXERCISE("Упражнения"),
    MEASURE("Замеры"),
    FOOD("Еда"),
    STEPS("Прогулка"),
}
