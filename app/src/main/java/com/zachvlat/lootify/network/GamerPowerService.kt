package com.zachvlat.lootify.network

import com.zachvlat.lootify.data.FreeGame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class GamerPowerService {

    private companion object {
        const val URL = "https://www.gamerpower.com/api/giveaways?platform=pc&type=game&sort-by=date"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val parser = GamerPowerParser()

    suspend fun fetchFreeGames(): Result<List<FreeGame>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(URL)
                .header("User-Agent", "Lootify/1.3.0 (Android)")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val message = if (response.code == 429) {
                        "GamerPower is rate limiting requests, try again later."
                    } else {
                        "GamerPower HTTP error: ${response.code}"
                    }
                    Result.failure(Exception(message))
                } else {
                    val body = response.body?.string()
                    if (body.isNullOrBlank()) {
                        if (response.code == 201 || response.code == 204) {
                            Result.success(emptyList())
                        } else {
                            Result.failure(Exception("Empty response"))
                        }
                    } else {
                        Result.success(parser.parse(body))
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
