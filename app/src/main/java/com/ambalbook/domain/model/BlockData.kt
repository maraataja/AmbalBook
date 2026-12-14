package com.ambalbook.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Содержимое блока заметки, хранится как JSON в таблице blocks.
 * Данные спец-блоков (упражнения, замеры, еда, шаги) лежат в отдельных таблицах-журналах,
 * чтобы по ним можно было строить статистику; здесь только их заголовок.
 */
@Serializable
sealed interface BlockData {
    @Serializable @SerialName("text")
    data class Text(val html: String = "") : BlockData

    @Serializable @SerialName("heading")
    data class Heading(val text: String = "", val level: Int = 1) : BlockData

    @Serializable @SerialName("photos")
    data class Photos(val paths: List<String> = emptyList(), val caption: String = "") : BlockData

    @Serializable @SerialName("table")
    data class Table(val rows: List<List<String>> = listOf(listOf("", ""), listOf("", ""))) : BlockData

    @Serializable @SerialName("checklist")
    data class Checklist(val items: List<CheckItem> = listOf(CheckItem())) : BlockData

    @Serializable @SerialName("bullets")
    data class Bullets(val items: List<String> = listOf(""), val ordered: Boolean = false) : BlockData

    @Serializable @SerialName("exercise")
    data class Exercise(val title: String = "Тренировка") : BlockData

    @Serializable @SerialName("measure")
    data class Measure(val title: String = "Замеры") : BlockData

    @Serializable @SerialName("food")
    data class Food(val title: String = "Приём пищи") : BlockData

    @Serializable @SerialName("steps")
    data class Steps(val title: String = "Прогулка") : BlockData

    companion object {
        fun empty(type: BlockType): BlockData = when (type) {
            BlockType.TEXT -> Text()
            BlockType.HEADING -> Heading()
            BlockType.PHOTOS -> Photos()
            BlockType.TABLE -> Table()
            BlockType.CHECKLIST -> Checklist()
            BlockType.BULLETS -> Bullets()
            BlockType.EXERCISE -> Exercise()
            BlockType.MEASURE -> Measure()
            BlockType.FOOD -> Food()
            BlockType.STEPS -> Steps()
        }
    }
}

@Serializable
data class CheckItem(val text: String = "", val checked: Boolean = false)
