package com.zachvlat.lootify.network

import com.zachvlat.lootify.data.FreeGame
import com.zachvlat.lootify.data.Store
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class GamerPowerParser {

    fun parse(json: String): List<FreeGame> {
        val games = mutableListOf<FreeGame>()
        val array = JSONArray(json)

        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optInt("id", -1)
            val title = item.optString("title")
            val gameLink = item.optString("open_giveaway_url")
                .ifBlank { item.optString("open_giveaway") }
                .ifBlank { item.optString("gamerpower_url") }
            val status = item.optString("status")
            val endDate = item.optString("end_date")

            if (id <= 0 || title.isBlank() || gameLink.isBlank()) continue
            if (status.isNotBlank() && !status.trim().equals("Active", ignoreCase = true)) continue
            if (isExpired(endDate)) continue

            games.add(
                FreeGame(
                    id = id.toString(),
                    title = cleanTitle(title),
                    gameLink = gameLink,
                    postLink = item.optString("gamerpower_url"),
                    author = "GamerPower",
                    publishedDate = formatDate(item.optString("published_date")),
                    source = detectSource(title, item.optString("platforms"))
                )
            )
        }

        return games.distinctBy { it.id }
    }

    internal fun detectSource(title: String, platforms: String): Store =
        Store.from("$title $platforms")

    internal fun cleanTitle(title: String): String {
        var cleaned = title
        val patterns = listOf(
            """\[.*?]""".toRegex(),
            """\(.*?\)""".toRegex()
        )
        for (pattern in patterns) {
            cleaned = pattern.replace(cleaned, "")
        }
        return cleaned
            .replace("\\s+Giveaway\\s*$".toRegex(RegexOption.IGNORE_CASE), "")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    internal fun formatDate(rawDate: String): String {
        return try {
            val input = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("America/New_York")
            }
            val output = SimpleDateFormat("dd/MM/yyyy", Locale.US)
            output.format(input.parse(rawDate)!!)
        } catch (e: Exception) {
            rawDate.take(10)
        }
    }

    private fun isExpired(rawDate: String): Boolean {
        if (rawDate.isBlank() || rawDate.equals("N/A", ignoreCase = true)) return false
        return try {
            val input = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("America/New_York")
            }
            input.parse(rawDate)?.before(Date()) == true
        } catch (e: Exception) {
            false
        }
    }
}
