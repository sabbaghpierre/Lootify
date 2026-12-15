package com.zachvlat.lootify.data

import android.content.Context
import android.content.SharedPreferences
import com.zachvlat.lootify.network.CheapSharkService
import com.zachvlat.lootify.network.EpicService
import com.zachvlat.lootify.network.GameSource
import com.zachvlat.lootify.network.GamerPowerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class GameRepository(context: Context) {

    private companion object {
        const val MIN_REFRESH_INTERVAL_MS = 60_000L
        const val DATA_SOURCE_VERSION = "multi-v1"
    }

    private val sources: List<GameSource> = listOf(
        EpicService(),
        GamerPowerService(),
        CheapSharkService()
    )
    private val prefs: SharedPreferences = context.getSharedPreferences("lootify_prefs", Context.MODE_PRIVATE)
    private val cacheFile = File(context.filesDir, "games.json")
    private var lastFetchAt: Long = prefs.getLong("last_fetch_at", 0L)

    init {
        if (prefs.getString("data_source_version", null) != DATA_SOURCE_VERSION) {
            prefs.edit()
                .remove("known_game_ids")
                .remove("last_fetch_at")
                .putString("data_source_version", DATA_SOURCE_VERSION)
                .apply()
            cacheFile.delete()
        }
    }

    private val _games = MutableStateFlow<List<FreeGame>>(emptyList())
    val games: StateFlow<List<FreeGame>> = _games.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    suspend fun fetchGames(): Boolean {
        val now = System.currentTimeMillis()
        if (_games.value.isNotEmpty() && now - lastFetchAt < MIN_REFRESH_INTERVAL_MS) return true

        _isLoading.value = true
        _error.value = null

        if (_games.value.isEmpty()) {
            _games.value = withContext(Dispatchers.IO) { loadCache() }
        }

        val results = coroutineScope {
            sources.map { source -> async(Dispatchers.IO) { source to source.fetch() } }.awaitAll()
        }
        val failures = results.filter { it.second.isFailure }

        if (failures.size == sources.size) {
            _error.value = results.firstNotNullOfOrNull { it.second.exceptionOrNull()?.message } ?: "Unknown error"
            _isLoading.value = false
            return false
        }

        val mergedGames = results
            .mapNotNull { it.second.getOrNull() }
            .flatten()
            .distinctBy { mergeKey(it) }

        lastFetchAt = System.currentTimeMillis()
        prefs.edit().putLong("last_fetch_at", lastFetchAt).apply()
        _games.value = mergedGames
        withContext(Dispatchers.IO) { saveCache(mergedGames) }
        _error.value = if (failures.isEmpty()) {
            null
        } else {
            failures.joinToString(", ") { (source, result) ->
                val reason = result.exceptionOrNull()?.message ?: "unavailable"
                if (reason.startsWith(source.name)) reason else "${source.name}: $reason"
            }
        }

        _isLoading.value = false
        return true
    }

    private fun mergeKey(game: FreeGame): String =
        game.title.lowercase().replace(Regex("[^a-z0-9]"), "") + "|" + game.source.name

    fun getKnownGameKeys(): Set<String> {
        val keysString = prefs.getString("known_game_ids", "") ?: ""
        return if (keysString.isEmpty()) {
            emptySet()
        } else {
            keysString.split(",").toSet()
        }
    }

    fun getNewGamesForNotification(currentGames: List<FreeGame>): List<FreeGame> {
        val knownKeys = getKnownGameKeys()
        return currentGames.filter { mergeKey(it) !in knownKeys }
    }

    fun markGamesAsKnown(games: List<FreeGame>) {
        if (games.isEmpty()) return
        val keys = getKnownGameKeys() + games.map { mergeKey(it) }
        prefs.edit().putString("known_game_ids", keys.joinToString(",")).apply()
    }

    private fun saveCache(games: List<FreeGame>) {
        runCatching {
            val array = JSONArray()
            games.forEach { game ->
                array.put(JSONObject().apply {
                    put("id", game.id)
                    put("title", game.title)
                    put("gameLink", game.gameLink)
                    put("postLink", game.postLink)
                    put("author", game.author)
                    put("publishedDate", game.publishedDate)
                    put("source", game.source.name)
                })
            }
            cacheFile.writeText(array.toString())
        }
    }

    private fun loadCache(): List<FreeGame> = runCatching {
        val array = JSONArray(cacheFile.readText())
        List(array.length()) { index ->
            val json = array.getJSONObject(index)
            FreeGame(
                id = json.getString("id"),
                title = json.getString("title"),
                gameLink = json.getString("gameLink"),
                postLink = json.getString("postLink"),
                author = json.getString("author"),
                publishedDate = json.getString("publishedDate"),
                source = Store.valueOf(json.getString("source"))
            )
        }
    }.getOrDefault(emptyList())
}
