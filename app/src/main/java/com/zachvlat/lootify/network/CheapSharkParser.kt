package com.zachvlat.lootify.network

import com.zachvlat.lootify.data.FreeGame
import com.zachvlat.lootify.data.Store
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CheapSharkParser {

    private val storeIds = mapOf(
        "1" to Store.STEAM,
        "7" to Store.GOG,
        "25" to Store.EPIC,
        "15" to Store.FANATICAL
    )

    fun parse(json: String): List<FreeGame> {
        val array = JSONArray(json)
        val games = mutableListOf<FreeGame>()

        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val dealId = item.optString("dealID")
            val title = item.optString("title")
            val salePrice = item.optString("salePrice").toDoubleOrNull() ?: continue
            val normalPrice = item.optString("normalPrice").toDoubleOrNull() ?: continue

            if (dealId.isBlank() || title.isBlank()) continue
            if (salePrice != 0.0 || normalPrice <= 0.0) continue

            val storeId = item.optInt("storeID", -1).toString()
            val timestamp = item.optLong("lastChange", 0L).takeIf { it > 0L }
                ?: item.optLong("releaseDate", 0L)
            val publishedDate = formatDate(timestamp)

            games.add(
                FreeGame(
                    id = "cs:$dealId",
                    title = title,
                    gameLink = "https://www.cheapshark.com/redirect?dealID=$dealId",
                    postLink = "https://www.cheapshark.com/",
                    author = "CheapShark",
                    publishedDate = publishedDate,
                    source = storeIds[storeId] ?: Store.OTHER
                )
            )
        }
        return games.distinctBy { it.id }
    }

    private fun formatDate(epochSeconds: Long): String {
        if (epochSeconds <= 0L) return ""
        return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(epochSeconds * 1000))
    }
}
