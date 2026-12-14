package com.ambalbook.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

data class OffProduct(
    val name: String,
    val brand: String?,
    val kcal100: Double,
    val protein100: Double?,
    val fat100: Double?,
    val carbs100: Double?,
    val servingGrams: Double?,
)

/** Бесплатный открытый API OpenFoodFacts — первичный источник для фабричных продуктов. */
@Singleton
class OpenFoodFactsClient @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json,
) {
    suspend fun search(query: String, limit: Int = 4): List<OffProduct> = withContext(Dispatchers.IO) {
        withTimeoutOrNull(5000) {
            runCatching {
                val url = "https://world.openfoodfacts.org/cgi/search.pl".toHttpUrl().newBuilder()
                    .addQueryParameter("search_terms", query)
                    .addQueryParameter("search_simple", "1")
                    .addQueryParameter("action", "process")
                    .addQueryParameter("json", "1")
                    .addQueryParameter("page_size", "8")
                    .addQueryParameter("fields", "product_name,product_name_ru,brands,nutriments,serving_quantity")
                    .build()
                val req = Request.Builder().url(url)
                    .header("User-Agent", "AmbalBook/1.0 (Android; fitness diary)")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val root = json.parseToJsonElement(resp.body.string()).jsonObject
                    val products = root["products"]?.jsonArray ?: return@use emptyList()
                    products.mapNotNull { el ->
                        val p = el.jsonObject
                        val n = p["nutriments"] as? JsonObject ?: return@mapNotNull null
                        val kcal = n.num("energy-kcal_100g") ?: n.num("energy_100g")?.let { it / 4.184 }
                            ?: return@mapNotNull null
                        val name = p.str("product_name_ru")?.takeIf { it.isNotBlank() }
                            ?: p.str("product_name")?.takeIf { it.isNotBlank() }
                            ?: return@mapNotNull null
                        OffProduct(
                            name = name,
                            brand = p.str("brands"),
                            kcal100 = kcal,
                            protein100 = n.num("proteins_100g"),
                            fat100 = n.num("fat_100g"),
                            carbs100 = n.num("carbohydrates_100g"),
                            servingGrams = p.num("serving_quantity"),
                        )
                    }.take(limit)
                }
            }.getOrDefault(emptyList())
        } ?: emptyList()
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.content
    private fun JsonObject.num(key: String): Double? =
        (this[key] as? JsonPrimitive)?.content?.replace(',', '.')?.toDoubleOrNull()
}
