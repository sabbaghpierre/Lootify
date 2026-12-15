package com.zachvlat.lootify.network

import com.zachvlat.lootify.data.FreeGame

class EpicService : GameSource {

    private companion object {
        const val URL =
            "https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions?locale=en-US&country=US&allowCountries=US"
    }

    override val name = "Epic Games"
    private val parser = EpicParser()

    override suspend fun fetch(): Result<List<FreeGame>> =
        JsonClient.get(URL, name).mapCatching { parser.parse(it) }
}
