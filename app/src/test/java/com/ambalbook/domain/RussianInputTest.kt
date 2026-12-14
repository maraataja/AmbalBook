package com.ambalbook.domain

import com.ambalbook.data.remote.ParsedFood
import com.ambalbook.data.repo.FoodTextParser
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.util.normalizeKey
import org.junit.Assert.assertEquals
import org.junit.Test

class RussianInputTest {

    @Test fun cacheKeyIgnoresCaseYoAndQuotes() {
        assertEquals(normalizeKey("Жим лёжа"), normalizeKey("жим  ЛЕЖА "))
        assertEquals(normalizeKey("Конфета «Отломи»"), normalizeKey("конфета \"Отломи\""))
    }

    @Test fun localParserHandlesRussianUnits() {
        val r = FoodTextParser.parse("Пюре со сметаной - 300 граммов, 2 сосиски, конфета Отломи - 1 штука; чай 250 мл")
        assertEquals(
            listOf(
                ParsedFood("Пюре со сметаной", 300.0, "g"),
                ParsedFood("сосиски", 2.0, "pcs"),
                ParsedFood("конфета Отломи", 1.0, "pcs"),
                ParsedFood("чай", 250.0, "ml"),
            ),
            r,
        )
    }

    @Test fun localParserDecimalCommaAndShortUnits() {
        assertEquals(listOf(ParsedFood("Гречка", 150.5, "g")), FoodTextParser.parse("Гречка 150,5 г"))
        assertEquals(listOf(ParsedFood("банан", 1.0, "pcs")), FoodTextParser.parse("банан"))
    }

    @Test fun exerciseKindGuessRussian() {
        assertEquals(ExerciseKind.CARDIO, ExerciseKind.guess("Бег на дорожке"))
        assertEquals(ExerciseKind.CARDIO, ExerciseKind.guess("Велотренажёр"))
        assertEquals(ExerciseKind.TIMED, ExerciseKind.guess("Планка"))
        assertEquals(ExerciseKind.BODYWEIGHT, ExerciseKind.guess("Подтягивания"))
        assertEquals(ExerciseKind.STRENGTH, ExerciseKind.guess("Жим лёжа"))
    }
}
