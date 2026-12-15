package com.zachvlat.lootify.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object JsonClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun get(url: String, sourceName: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Lootify/1.4.0 (Android; +https://github.com/sabbaghpierre/Lootify)")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val message = if (response.code == 429) {
                        "$sourceName is rate limiting requests, try again later."
                    } else {
                        "$sourceName HTTP error: ${response.code}"
                    }
                    Result.failure(Exception(message))
                } else {
                    val body = response.body?.string()
                    if (body.isNullOrBlank()) {
                        Result.failure(Exception("$sourceName returned an empty response"))
                    } else {
                        Result.success(body)
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
