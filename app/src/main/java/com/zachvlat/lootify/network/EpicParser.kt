package com.zachvlat.lootify.network

import com.zachvlat.lootify.data.FreeGame
import com.zachvlat.lootify.data.Store
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class EpicParser {

    fun parse(json: String): List<FreeGame> {
        val elements = JSONObject(json)
            .optJSONObject("data")
            ?.optJSONObject("Catalog")
            ?.optJSONObject("searchStore")
            ?.optJSONArray("elements")
            ?: return emptyList()

        val games = mutableListOf<FreeGame>()
        for (index in 0 until elements.length()) {
            val item = elements.optJSONObject(index) ?: continue
            val title = item.optString("title")
            val slug = listOf(
                item.optString("productSlug"),
                item.optString("urlSlug"),
                item.optString("id")
            ).firstOrNull { it.isNotBlank() && it != "[]" } ?: continue
            if (title.isBlank() || slug.isBlank()) continue

            val startDate = currentFreeOfferStart(item) ?: continue
            games.add(
                FreeGame(
                    id = "epic:$slug",
                    title = title,
                    gameLink = storeUrl(slug),
                    postLink = "https://store.epicgames.com/en-US/free-games",
                    author = "Epic Games",
                    publishedDate = formatDate(startDate),
                    source = Store.EPIC
                )
            )
        }
        return games.distinctBy { it.id }
    }

    private fun currentFreeOfferStart(item: JSONObject): String? {
        val groups = item.optJSONObject("promotions")?.optJSONArray("promotionalOffers") ?: return null
        val now = Date()
        for (groupIndex in 0 until groups.length()) {
            val offers = groups.optJSONObject(groupIndex)?.optJSONArray("promotionalOffers") ?: continue
            for (offerIndex in 0 until offers.length()) {
                val offer = offers.optJSONObject(offerIndex) ?: continue
                val discount = offer.optJSONObject("discountSetting") ?: continue
                if (!discount.optString("discountType").equals("PERCENTAGE", ignoreCase = true)) continue
                if (discount.optInt("discountPercentage", -1) != 0) continue
                val start = offer.optString("startDate")
                val end = offer.optString("endDate")
                val startDate = parseIsoDate(start) ?: continue
                val endDate = parseIsoDate(end) ?: continue
                if (!now.before(startDate) && !now.after(endDate)) return start
            }
        }
        return null
    }

    private fun storeUrl(slug: String): String {
        return if (slug.startsWith("products/")) {
            "https://store.epicgames.com/en-US/bundles/" + slug.removePrefix("products/")
        } else {
            "https://store.epicgames.com/en-US/p/$slug"
        }
    }

    private val isoFormats = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'"
    )

    private fun parseIsoDate(rawDate: String): Date? {
        for (pattern in isoFormats) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }
                parser.parse(rawDate)?.let { return it }
            } catch (e: Exception) {
                // try next pattern
            }
        }
        return null
    }

    private fun formatDate(rawDate: String): String {
        val date = parseIsoDate(rawDate) ?: return rawDate.take(10)
        return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(date)
    }
}
